package com.pos.bluetoothprinter;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

/**
 * BluetoothPrinterManager
 *
 * Manages the Bluetooth connection to the thermal printer.
 * Uses the standard SPP (Serial Port Profile) UUID.
 */
public class BluetoothPrinterManager {

    // Standard UUID for Bluetooth Serial Port Profile (SPP)
    // All ESC/POS printers use this UUID
    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    // ── Singleton ────────────────────────────────────────────────
    private static BluetoothPrinterManager instance;
    public static BluetoothPrinterManager getInstance() {
        if (instance == null) instance = new BluetoothPrinterManager();
        return instance;
    }

    // ── State ────────────────────────────────────────────────────
    private BluetoothSocket  socket;
    private OutputStream     outputStream;
    private BluetoothDevice  connectedDevice;

    private BluetoothPrinterManager() {}

    // ── Check connection ─────────────────────────────────────────
    public boolean isConnected() {
        return socket != null && socket.isConnected();
    }

    public BluetoothDevice getConnectedDevice() {
        return connectedDevice;
    }

    // ── Get paired devices ───────────────────────────────────────
    public Set<BluetoothDevice> getPairedDevices() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) return null;
        return adapter.getBondedDevices();
    }

    // ── Connect ──────────────────────────────────────────────────
    // Must be called from a background thread
    public void connect(BluetoothDevice device) throws IOException {
        disconnect(); // Close any existing connection

        // Create a socket to the printer using SPP UUID
        BluetoothSocket tmp = device.createRfcommSocketToServiceRecord(SPP_UUID);

        // Cancel discovery to avoid slowing down the connection
        BluetoothAdapter.getDefaultAdapter().cancelDiscovery();

        tmp.connect(); // This is blocking — must run on background thread

        socket       = tmp;
        outputStream = socket.getOutputStream();
        connectedDevice = device;
    }

    // ── Disconnect ───────────────────────────────────────────────
    public void disconnect() {
        try {
            if (outputStream != null) outputStream.close();
            if (socket != null)       socket.close();
        } catch (IOException ignored) {
        } finally {
            socket          = null;
            outputStream    = null;
            connectedDevice = null;
        }
    }

    // ── Send bytes ───────────────────────────────────────────────
    // Must be called from a background thread
    public void sendBytes(byte[] data) throws IOException {
        if (!isConnected()) throw new IOException("Printer not connected");
        outputStream.write(data);
        outputStream.flush();
    }
}
