/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Pushes the pen eraser settings to the touch driver, which switches the reported tool to
 * BTN_TOOL_RUBBER from the pen's Bluetooth button usages.
 */
public final class PenEraserControl {

    private static final String TAG = "PenEraserControl";

    // Bit n selects the pen's Bluetooth usage 0x0c0600 + n as the pen/eraser switch.
    private static final String TOGGLE_NODE = "/proc/pen_eraser_toggle";
    private static final String HOLD_NODE = "/proc/pen_eraser_hold";

    // Gesture settings and the usage offset the pen reports for each.
    private static final String[] GESTURE_KEYS = {
        PenButtonActions.KEY_SINGLE,     // 0x0c0600
        PenButtonActions.KEY_DOUBLE,     // 0x0c0601
        null,                            // 0x0c0602, triple press
        PenButtonActions.KEY_LONG,       // 0x0c0603
        PenButtonActions.KEY_PRESS_TAP,  // 0x0c0604
    };

    private PenEraserControl() {
    }

    public static void apply(Context context, int userId) {
        ContentResolver resolver = context.getContentResolver();
        boolean hold = Settings.Secure.getIntForUser(
                resolver, PenButtonActions.KEY_ERASER_HOLD, 0, userId) != 0;

        int toggleMask = 0;
        for (int i = 0; i < GESTURE_KEYS.length; i++) {
            if (GESTURE_KEYS[i] == null
                    || (hold && PenButtonActions.KEY_PRESS_TAP.equals(GESTURE_KEYS[i]))) {
                continue;
            }
            String action = Settings.Secure.getStringForUser(resolver, GESTURE_KEYS[i], userId);
            if (PenButtonActions.ACTION_ERASER_TOGGLE.equals(action)) {
                toggleMask |= 1 << i;
            }
        }

        write(TOGGLE_NODE, Integer.toString(toggleMask));
        write(HOLD_NODE, hold ? "1" : "0");
    }

    private static void write(String path, String value) {
        try (FileOutputStream out = new FileOutputStream(path)) {
            out.write(value.getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) {
            Log.e(TAG, "Failed to write " + value + " to " + path, e);
        }
    }
}
