package com.pos.bluetoothprinter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

public class EscPosHelper {

    private static final byte ESC = 0x1B;
    private static final byte GS  = 0x1D;
    private static final byte LF  = 0x0A;

    public static final byte[] INIT              = {ESC, '@'};
    public static final byte[] ALIGN_LEFT        = {ESC, 'a', 0x00};
    public static final byte[] ALIGN_CENTER      = {ESC, 'a', 0x01};
    public static final byte[] BOLD_ON           = {ESC, 'E', 0x01};
    public static final byte[] BOLD_OFF          = {ESC, 'E', 0x00};
    public static final byte[] SIZE_NORMAL       = {GS, '!', 0x00};
    public static final byte[] SIZE_DOUBLE       = {GS, '!', 0x11};
    public static final byte[] SIZE_DOUBLE_WIDTH = {GS, '!', 0x10};
    public static final byte[] CUT_PAPER         = {GS, 'V', 0x42, 0x00};

    public static byte[] feedLines(int n) {
        return new byte[]{ESC, 'd', (byte) n};
    }

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final int lineWidth;

    public EscPosHelper(boolean is80mm) {
        this.lineWidth = is80mm ? 48 : 32;
    }

    public EscPosHelper append(byte[] data) {
        try { buffer.write(data); } catch (IOException ignored) {}
        return this;
    }

    public EscPosHelper text(String text) {
        try {
            buffer.write(text.getBytes(Charset.forName("UTF-8")));
        } catch (IOException ignored) {}
        return this;
    }

    public EscPosHelper newLine() {
        buffer.write(LF);
        return this;
    }

    public EscPosHelper println(String text) {
        return text(text).newLine();
    }

    public EscPosHelper hr(char ch) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lineWidth; i++) sb.append(ch);
        return println(sb.toString());
    }

    public EscPosHelper hr() { return hr('-'); }

    public EscPosHelper printRow(String left, String right) {
        int space = lineWidth - left.length() - right.length();
        StringBuilder sb = new StringBuilder(left);
        for (int i = 0; i < Math.max(1, space); i++) sb.append(' ');
        sb.append(right);
        return println(sb.toString());
    }

    // ─────────────── TEXT HELPERS ───────────────

    private String fit(String text, int width) {
        if (text == null) text = "";
        if (text.length() > width) {
            return text.substring(0, width - 1) + ".";
        }
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() < width) sb.append(" ");
        return sb.toString();
    }

    private String center(String text, int width) {
        if (text == null) text = "";
        if (text.length() >= width) {
            return text.substring(0, width);
        }
        int totalPadding  = width - text.length();
        int leftPadding   = totalPadding / 2;
        int rightPadding  = totalPadding - leftPadding;
        StringBuilder sb  = new StringBuilder();
        for (int i = 0; i < leftPadding;  i++) sb.append(" ");
        sb.append(text);
        for (int i = 0; i < rightPadding; i++) sb.append(" ");
        return sb.toString();
    }

    // ─────────────── WORD WRAP (SMART) ───────────────

    private String[] wrapText(String text, int width) {
        if (text == null || text.trim().isEmpty()) {
            return new String[]{""};
        }

        List<String> lines   = new ArrayList<>();
        String[]     words   = text.split(" ");
        StringBuilder currentLine = new StringBuilder();

        for (String word : words) {
            if (currentLine.length() + word.length() + 1 > width) {
                lines.add(currentLine.toString());
                currentLine = new StringBuilder(word);
            } else {
                if (currentLine.length() > 0) currentLine.append(" ");
                currentLine.append(word);
            }
        }

        if (currentLine.length() > 0) lines.add(currentLine.toString());

        return lines.toArray(new String[0]);
    }

    // ─────────────── AVISO / RESTRICCION BAJO EL ITEM ───────────────

    /**
     * Imprime una linea de aviso en negrita debajo del item (ej. "SIN AZUCAR").
     * Si el valor viene vacio, null o "-", no imprime nada y devuelve this,
     * asi que se puede encadenar sin necesidad de un if externo.
     */
    public EscPosHelper printAviso(String aviso) {
        if (aviso == null) return this;

        String a = aviso.trim();
        if (a.isEmpty() || a.equals("-")) return this;

        return append(BOLD_ON)
                .println("   >> " + a.toUpperCase())
                .append(BOLD_OFF);
    }

    // ─────────────── 4 COLUMN ROW (KITCHEN) ───────────────

    public EscPosHelper printItemRow4(String prod, String hel, String cant, String top) {

        int colProd = (lineWidth == 48) ? 20 : 12;
        int colHel  = (lineWidth == 48) ? 5  : 4;
        int colCant = (lineWidth == 48) ? 5  : 4;
        int colTop  = lineWidth - colProd - colHel - colCant;

        // Clean toppings spacing
        if (top != null) {
            top = top.replace("-", " - ");
            top = top.replaceAll("\\s+", " ").trim();
        }

        String[] topLines = wrapText(top, colTop);

        // FIRST LINE
        String line =
                fit(prod,        colProd) +
                        center(hel,      colHel)  +
                        center(cant,     colCant) +
                        fit(topLines[0], colTop);

        println(line);

        // EXTRA LINES (only toppings overflow)
        for (int i = 1; i < topLines.length; i++) {
            String emptyCols =
                    fit("", colProd) +
                            fit("", colHel)  +
                            fit("", colCant);
            println(emptyCols + fit(topLines[i], colTop));
        }

        return this;
    }

    // ─────────────── 4 COLUMN ROW (CUSTOMER RECEIPT) ───────────────

    public EscPosHelper printItemRow4Business(String prod, String cant, String precio, String subtotal) {

        int colProd     = (lineWidth == 48) ? 20 : 12;
        int colCant     = (lineWidth == 48) ? 5  : 4;
        int colPrecio   = (lineWidth == 48) ? 10 : 7;
        int colSubtotal = lineWidth - colProd - colCant - colPrecio;

        String[] prodLines = wrapText(prod, colProd);

        // FIRST LINE
        String line =
                fit(prodLines[0], colProd)   +
                        center(cant,      colCant)   +
                        fit(precio,       colPrecio) +
                        fit(subtotal,     colSubtotal);

        println(line);

        // EXTRA LINES (only product name overflow)
        for (int i = 1; i < prodLines.length; i++) {
            println(
                    fit(prodLines[i], colProd)   +
                            fit("",           colCant)   +
                            fit("",           colPrecio) +
                            fit("",           colSubtotal)
            );
        }

        return this;
    }

    // ── TEST PAGE ───────────────────────────────────────────────────

    public static byte[] buildTestPage(boolean is80mm) {
        EscPosHelper p = new EscPosHelper(is80mm);

        p.append(INIT)
                .append(ALIGN_CENTER)
                .append(BOLD_ON)
                .append(SIZE_DOUBLE)
                .println("TEST PAGE")
                .append(SIZE_NORMAL)
                .append(BOLD_OFF)
                .hr()
                .println("Connection: OK!")
                .println("Printer is ready.")
                .hr()
                .append(ALIGN_LEFT)
                .println("Normal text")
                .append(BOLD_ON).println("Bold text").append(BOLD_OFF)
                .append(SIZE_DOUBLE_WIDTH).println("Wide text").append(SIZE_NORMAL)
                .hr()
                .append(feedLines(4))
                .append(CUT_PAPER);

        return p.buffer.toByteArray();
    }

    // ── CRUNCHY KITCHEN TICKET ──────────────────────────────────────

    public static byte[] buildCrunchyReceipt(
            String   cliente,
            String   fecha,
            String   ventaId,
            String   comentario,
            String[] productos,
            String[] cantidades,
            String[] toppings,
            String[] helados,
            String[] azucares,
            boolean  is80mm
    ) {
        EscPosHelper p = new EscPosHelper(is80mm);

        p.append(INIT)
                .append(ALIGN_CENTER)
                .append(BOLD_ON)
                .append(SIZE_DOUBLE)
                .println("CRUNCHY ORDER")
                .append(SIZE_NORMAL)
                .append(BOLD_OFF)
                .hr('=')
                .append(ALIGN_LEFT)
                .append(BOLD_ON)
                .printItemRow4("Producto", "Hel", "Cant", "Toppings")
                .append(BOLD_OFF)
                .hr('-');

        for (int i = 0; i < productos.length; i++) {
            String prod = productos[i] != null ? productos[i].trim() : "";
            if (prod.isEmpty()) continue;

            String cant = i < cantidades.length ? cantidades[i].trim() : "1";
            String topp = i < toppings.length   ? toppings[i].trim()  : "-";
            String hel  = i < helados.length    ? helados[i].trim()   : "-";
            String az   = (azucares != null && i < azucares.length && azucares[i] != null)
                    ? azucares[i].trim() : "";

            p.printItemRow4(prod, hel, cant, topp);
            p.printAviso(az);
            p.newLine();
        }

        p.hr('=')
                .printRow("Comentario:", comentario != null ? comentario : "")
                .printRow("Cliente:",    cliente    != null ? cliente    : "")
                .printRow("Fecha:",      fecha      != null ? fecha      : "")
                .hr()
                .append(ALIGN_CENTER)
                .append(BOLD_ON)
                .append(SIZE_DOUBLE)
                .println("Venta #: " + (ventaId != null ? ventaId : ""))
                .append(SIZE_NORMAL)
                .append(BOLD_OFF)
                .append(feedLines(4))
                .append(CUT_PAPER);

        return p.buffer.toByteArray();
    }

    // ── CRUNCHY CUSTOMER RECEIPT ────────────────────────────────────

    public static byte[] buildBusinessReceipt(
            String   negocio,
            String   direccion,
            String   telefono,
            String   nit,
            String   cliente,
            String   fecha,
            String   ventaId,
            String   comentario,
            String[] productos,
            String[] cantidades,
            String[] precios,
            String   subtotal,
            String   impuesto,
            String   total,
            boolean  is80mm
    ) {
        EscPosHelper p = new EscPosHelper(is80mm);

        // ── BUSINESS HEADER ──
        p.append(INIT)
                .append(ALIGN_CENTER)
                .append(BOLD_ON)
                .append(SIZE_DOUBLE)
                .println(negocio   != null ? negocio   : "")
                .append(SIZE_NORMAL)
                .append(BOLD_OFF)
                .println(direccion != null ? direccion : "")
                .println("Tel: " + (telefono != null ? telefono : ""))
                .println("NIT: " + (nit      != null ? nit      : ""))
                .hr('=')

                // ── SALE INFO ──
                .append(ALIGN_LEFT)
                .printRow("Cliente:", cliente != null ? cliente : "")
                .printRow("Fecha:",   fecha   != null ? fecha   : "")
                .printRow("Venta #:", ventaId != null ? ventaId : "")
                .hr('-')

                // ── COLUMN HEADERS ──
                .append(BOLD_ON)
                .printItemRow4Business("Producto", "Cant", "Precio", "Subtotal")
                .append(BOLD_OFF)
                .hr('-');

        // ── LINE ITEMS ──
        for (int i = 0; i < productos.length; i++) {
            String prod = productos[i] != null ? productos[i].trim() : "";
            if (prod.isEmpty()) continue;

            String cant   = i < cantidades.length ? cantidades[i].trim() : "1";
            String precio = i < precios.length    ? precios[i].trim()    : "0";

            // Calcular subtotal de línea (cantidad × precio)
            String subtotalLinea;
            try {
                // Limpiar símbolos de moneda y separadores antes de parsear
                double q  = Double.parseDouble(cant.replaceAll("[^\\d.]", ""));
                double pr = Double.parseDouble(precio.replaceAll("[^\\d.]", ""));
                long   sub = Math.round(q * pr);
                subtotalLinea = String.valueOf(sub);
            } catch (NumberFormatException e) {
                subtotalLinea = "";
            }

            p.printItemRow4Business(prod, cant, precio, subtotalLinea);
        }

        // ── TOTALS ──
        p.hr('=')

                .printRow("Impuesto:", impuesto != null ? impuesto : "")
                .append(BOLD_ON)
                .printRow("TOTAL:", total != null ? total : "")
                .append(BOLD_OFF);

        // ── OPTIONAL COMMENT ──
        if (comentario != null && !comentario.trim().isEmpty()) {
            p.hr('-')
                    .println("Nota: " + comentario);
        }

        // ── FOOTER ──
        p.hr('=')
                .append(ALIGN_CENTER)
                .println("Gracias por su compra!")
                .println("Sonrie que la Vida es Churrisima")
                .append(feedLines(4))
                .append(CUT_PAPER);

        return p.buffer.toByteArray();
    }
}