package com.pos.bluetoothprinter;

import android.content.Context;
import android.content.SharedPreferences;

public class PrinterPreferences {

    private static final String PREFS_NAME = "printer_prefs";
    private static final String KEY_ADDRESS = "saved_printer_address";
    private static final String KEY_NAME    = "saved_printer_name";

    public static void saveDevice(Context ctx, String address, String name) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ADDRESS, address)
                .putString(KEY_NAME, name)
                .apply();
    }

    public static String getSavedAddress(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ADDRESS, null);
    }

    public static String getSavedName(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_NAME, "Printer");
    }

    public static boolean hasSavedDevice(Context ctx) {
        return getSavedAddress(ctx) != null;
    }
}