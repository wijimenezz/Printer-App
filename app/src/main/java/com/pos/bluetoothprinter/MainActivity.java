package com.pos.bluetoothprinter;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;

    private TextView tvStatus;
    private Button btnConnect, btnTestPage, btnPrintReceipt;
    private ProgressBar progressBar;
    private RecyclerView rvDevices;
    private View tvNoDevices;

    private final BluetoothPrinterManager printer = BluetoothPrinterManager.getInstance();
    private BluetoothDevice selectedDevice = null;
    private final List<BluetoothDevice> deviceList = new ArrayList<>();
    private DeviceAdapter adapter;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Uri pendingPrintUri = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindViews();
        setupRecyclerView();
        setupButtons();

        Intent intent = getIntent();
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
            pendingPrintUri = intent.getData();
        }

        requestPermissions();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
            pendingPrintUri = intent.getData();
            handlePrintRequest();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    private void bindViews() {
        tvStatus        = findViewById(R.id.tvStatus);
        btnConnect      = findViewById(R.id.btnConnect);
        btnTestPage     = findViewById(R.id.btnTestPage);
        btnPrintReceipt = findViewById(R.id.btnPrintReceipt);
        progressBar     = findViewById(R.id.progressBar);
        rvDevices       = findViewById(R.id.rvDevices);
        tvNoDevices     = findViewById(R.id.tvNoDevices);
    }

    private void setupRecyclerView() {
        adapter = new DeviceAdapter(deviceList, device -> {
            selectedDevice = device;
            PrinterPreferences.saveDevice(this,
                    device.getAddress(), device.getName());
            setStatus("Selected: " + device.getName() + " (saved)");
            updateButtons();
        });
        rvDevices.setLayoutManager(new LinearLayoutManager(this));
        rvDevices.addItemDecoration(
                new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        rvDevices.setAdapter(adapter);
    }

    private void setupButtons() {
        btnConnect.setOnClickListener(v -> {
            if (printer.isConnected()) {
                disconnectPrinter();
            } else {
                connectPrinter();
            }
        });
        btnTestPage.setOnClickListener(v -> printTestPage());
        btnPrintReceipt.setOnClickListener(v -> {
            if (pendingPrintUri != null) {
                printFromUri(pendingPrintUri);
            } else {
                printSampleReceipt();
            }
        });
        updateButtons();
    }

    private void requestPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN);
            perms.add(Manifest.permission.BLUETOOTH_CONNECT);
        } else {
            perms.add(Manifest.permission.BLUETOOTH);
            perms.add(Manifest.permission.BLUETOOTH_ADMIN);
        }
        List<String> toRequest = new ArrayList<>();
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p)
                    != PackageManager.PERMISSION_GRANTED) {
                toRequest.add(p);
            }
        }
        if (!toRequest.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    toRequest.toArray(new String[0]), PERMISSION_REQUEST_CODE);
        } else {
            loadPairedDevices();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int r : grantResults) {
                if (r != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                loadPairedDevices();
            } else {
                setStatus("Bluetooth permissions denied.");
            }
        }
    }

    @SuppressWarnings("MissingPermission")
    private void loadPairedDevices() {
        BluetoothAdapter btAdapter = BluetoothAdapter.getDefaultAdapter();
        if (btAdapter == null) {
            setStatus("Bluetooth not supported.");
            return;
        }
        if (!btAdapter.isEnabled()) {
            setStatus("Please turn on Bluetooth.");
            return;
        }

        Set<BluetoothDevice> paired = printer.getPairedDevices();
        deviceList.clear();
        if (paired != null) deviceList.addAll(paired);
        adapter.notifyDataSetChanged();

        if (deviceList.isEmpty()) {
            rvDevices.setVisibility(View.GONE);
            tvNoDevices.setVisibility(View.VISIBLE);
            setStatus("No paired devices found.");
        } else {
            rvDevices.setVisibility(View.VISIBLE);
            tvNoDevices.setVisibility(View.GONE);
        }

        handlePrintRequest();
    }

    // ── Smart print handler ───────────────────────────────────────
    private void handlePrintRequest() {
        if (pendingPrintUri == null) {
            if (PrinterPreferences.hasSavedDevice(this)) {
                setStatus("Saved printer: "
                        + PrinterPreferences.getSavedName(this)
                        + ". Ready to print.");
            } else {
                setStatus("Select your printer from the list.");
            }
            return;
        }

        if (printer.isConnected()) {
            printFromUri(pendingPrintUri);
        } else {
            autoConnectAndPrint();
        }
    }

    // ── Auto connect to saved printer then print ──────────────────
    @SuppressWarnings("MissingPermission")
    private void autoConnectAndPrint() {
        String savedAddress = PrinterPreferences.getSavedAddress(this);
        String savedName    = PrinterPreferences.getSavedName(this);

        if (savedAddress == null) {
            setStatus("Please select your printer and connect first.");
            return;
        }

        BluetoothDevice targetDevice = null;
        for (BluetoothDevice d : deviceList) {
            if (d.getAddress().equals(savedAddress)) {
                targetDevice = d;
                break;
            }
        }

        if (targetDevice == null) {
            setStatus("Saved printer not found. Please select it manually.");
            return;
        }

        final BluetoothDevice deviceToConnect = targetDevice;
        setLoading(true);
        setStatus("Connecting to " + savedName + "...");

        executor.execute(() -> {
            try {
                printer.connect(deviceToConnect);
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Connected! Printing...");
                    updateButtons();
                    printFromUri(pendingPrintUri);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Auto-connect failed. Please connect manually.");
                    updateButtons();
                });
            }
        });
    }

    private void connectPrinter() {
        if (selectedDevice == null) {
            if (PrinterPreferences.hasSavedDevice(this)) {
                autoConnectAndPrint();
            } else {
                toast("Please select a printer first.");
            }
            return;
        }
        setLoading(true);
        setStatus("Connecting to " + selectedDevice.getName() + "...");
        executor.execute(() -> {
            try {
                printer.connect(selectedDevice);
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Connected to " + selectedDevice.getName());
                    updateButtons();
                    if (pendingPrintUri != null) {
                        printFromUri(pendingPrintUri);
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Connection failed: " + e.getMessage());
                    updateButtons();
                });
            }
        });
    }

    private void disconnectPrinter() {
        executor.execute(() -> {
            printer.disconnect();
            mainHandler.post(() -> {
                setStatus("Disconnected.");
                updateButtons();
            });
        });
    }

    // ── Print router: decides which receipt to build ──────────────
    private void printFromUri(Uri uri) {
        if (uri == null) return;

        String host = uri.getHost(); // "print" or "printreceipt"

        if ("printreceipt".equals(host)) {
            printBusinessReceiptFromUri(uri);
        } else {
            printKitchenTicketFromUri(uri);
        }
    }

    // ── URI list param helper ─────────────────────────────────────
    /**
     * Lee un parametro de lista separado por "|" y lo convierte en array.
     * El -1 en split conserva los elementos vacios finales; sin el, si los
     * ultimos items no traen valor (ej. azucar), el array llega mas corto
     * y las columnas se desalinean contra "producto".
     */
    private static String[] splitParam(Uri uri, String key) {
        String raw = uri.getQueryParameter(key); // ya viene decodificado
        if (raw == null || raw.trim().isEmpty()) return new String[0];
        return raw.split("\\|", -1);
    }

    // ── KITCHEN TICKET ────────────────────────────────────────────
    private void printKitchenTicketFromUri(Uri uri) {
        String fecha      = uri.getQueryParameter("fechaImpresion");
        String cliente    = uri.getQueryParameter("cliente");
        String ventaId    = uri.getQueryParameter("ventaId");
        String comentario = uri.getQueryParameter("comentario");

        String[] prodArr = splitParam(uri, "producto");
        String[] cantArr = splitParam(uri, "cantidad");
        String[] toppArr = splitParam(uri, "toppings");
        String[] helArr  = splitParam(uri, "helado");
        String[] azuArr  = splitParam(uri, "azucar");

        final String fFecha      = fecha      != null ? fecha      : "";
        final String fCliente    = cliente    != null ? cliente    : "";
        final String fVentaId    = ventaId    != null ? ventaId    : "";
        final String fComentario = comentario != null ? comentario : "";

        setLoading(true);
        setStatus("Printing order #" + fVentaId + "...");

        byte[] data = EscPosHelper.buildCrunchyReceipt(
                fCliente, fFecha, fVentaId, fComentario,
                prodArr, cantArr, toppArr, helArr, azuArr, true);

        sendToPrinter(data, "Order #" + fVentaId);
    }

    // ── CUSTOMER RECEIPT ──────────────────────────────────────────
    private void printBusinessReceiptFromUri(Uri uri) {
        String negocio    = uri.getQueryParameter("negocio");
        String direccion  = uri.getQueryParameter("direccion");
        String telefono   = uri.getQueryParameter("telefono");
        String nit        = uri.getQueryParameter("nit");
        String fecha      = uri.getQueryParameter("fechaImpresion");
        String cliente    = uri.getQueryParameter("cliente");
        String ventaId    = uri.getQueryParameter("ventaId");
        String comentario = uri.getQueryParameter("comentario");
        String subtotal   = uri.getQueryParameter("subtotal");
        String impuesto   = uri.getQueryParameter("impuesto");
        String total      = uri.getQueryParameter("total");

        String[] prodArr   = splitParam(uri, "producto");
        String[] cantArr   = splitParam(uri, "cantidad");
        String[] precioArr = splitParam(uri, "precio");

        final String fVentaId = ventaId != null ? ventaId : "";

        setLoading(true);
        setStatus("Printing receipt #" + fVentaId + "...");

        byte[] data = EscPosHelper.buildBusinessReceipt(
                negocio, direccion, telefono, nit,
                cliente, fecha, ventaId, comentario,
                prodArr, cantArr, precioArr,
                subtotal, impuesto, total,
                true);

        sendToPrinter(data, "Receipt #" + fVentaId);
    }

    // ── Shared print executor ─────────────────────────────────────
    private void sendToPrinter(byte[] data, String label) {
        executor.execute(() -> {
            try {
                printer.sendBytes(data);
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("✅ " + label + " printed!");
                    pendingPrintUri = null;
                    finish();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Print error: " + e.getMessage());
                });
            }
        });
    }

    // ── Test page ─────────────────────────────────────────────────
    private void printTestPage() {
        setLoading(true);
        byte[] data = EscPosHelper.buildTestPage(true);
        executor.execute(() -> {
            try {
                printer.sendBytes(data);
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Test page printed!");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Print error: " + e.getMessage());
                });
            }
        });
    }

    // ── Sample receipt (manual button, no URI) ────────────────────
    private void printSampleReceipt() {
        setLoading(true);
        String[] prods = {"Waffle Crunchy", "Crepe Fresa"};
        String[] cants = {"2", "1"};
        String[] topps = {"Choco+Fresa", "Arequipe"};
        String[] hels  = {"Vainilla", "Fresa"};
        String[] azus  = {"Sin Azucar", "-"};
        String fecha   = new SimpleDateFormat("dd/MM/yyyy HH:mm",
                Locale.getDefault()).format(new Date());

        byte[] data = EscPosHelper.buildCrunchyReceipt(
                "Cliente Demo", fecha, "0001",
                "Sin comentarios", prods, cants, topps, hels, azus, true);

        executor.execute(() -> {
            try {
                printer.sendBytes(data);
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Sample receipt printed!");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    setStatus("Print error: " + e.getMessage());
                });
            }
        });
    }

    // ── UI helpers ────────────────────────────────────────────────
    private void setStatus(String msg) { tvStatus.setText(msg); }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnConnect.setEnabled(!loading);
        btnTestPage.setEnabled(!loading && printer.isConnected());
        btnPrintReceipt.setEnabled(!loading && printer.isConnected());
    }

    private void updateButtons() {
        boolean connected = printer.isConnected();
        btnConnect.setText(connected ? "Disconnect" : "Connect Printer");
        btnTestPage.setEnabled(connected);
        btnPrintReceipt.setEnabled(connected);
        btnPrintReceipt.setText(
                pendingPrintUri != null ? "Print Order" : "Print Sample");
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}