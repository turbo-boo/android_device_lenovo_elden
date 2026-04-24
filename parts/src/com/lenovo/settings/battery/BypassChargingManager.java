/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.battery;

import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

/**
 * Bypass charging control for Elden.
 *
 * Ported from lolipuru's Asphalt bypass charging implementation
 * (device/lenovo/asphalt, commit 2107936), retargeted to the node the stock
 * Lenovo battery HAL drives for "Battery Maintenance V2" on this device,
 * verified on hardware: writing 1 stops charging and the tablet runs from the
 * AC adapter until 0 is written.
 */
public class BypassChargingManager {
    private static final String TAG = "BypassChargingManager";

    private static final String BATT_MAINTENANCE_NODE =
            "/sys/class/power_supply/battery/battery_maintenance20";

    public static boolean isBypassEnabled() {
        try {
            File node = new File(BATT_MAINTENANCE_NODE);
            return node.exists() && node.canRead()
                    && "1".equals(readText(node));
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Failed to read bypass charging state", e);
            return false;
        }
    }

    public static boolean setBypassEnabled(boolean enable) {
        try {
            File node = new File(BATT_MAINTENANCE_NODE);
            if (!node.exists()) {
                Log.e(TAG, "Bypass charging node is missing");
                return false;
            }

            String expected = enable ? "1" : "0";
            writeText(node, expected);
            String actual = readText(node);
            if (!expected.equals(actual)) {
                Log.e(TAG, "Bypass charging state did not change: " + actual);
                return false;
            }
            return true;
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Failed to set bypass charging", e);
            return false;
        }
    }

    private static String readText(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
    }

    private static void writeText(File file, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        try (SeekableByteChannel channel = Files.newByteChannel(
                file.toPath(), StandardOpenOption.WRITE)) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
        }
    }
}
