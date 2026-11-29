/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.view.KeyEvent;

/**
 * Lenovo Tab Pen Plus barrel button gestures and their configurable actions.
 *
 * <p>Shared by the stylus settings screen and {@link PenKeyHandler}, which runs inside
 * system_server, so this class must only depend on the framework.
 */
public final class PenButtonActions {

    // Vendor and product id of the pen's Bluetooth HID device.
    public static final int PEN_VENDOR_ID = 0x17ef;
    public static final int PEN_PRODUCT_ID = 0x617f;

    // Settings.Secure keys, one per gesture. Gestures map to the keycodes assigned in
    // keylayout/Vendor_17ef_Product_617f.kl.
    public static final String KEY_SINGLE = "lenovo_pen_button_single_action";
    public static final String KEY_DOUBLE = "lenovo_pen_button_double_action";
    public static final String KEY_LONG = "lenovo_pen_button_long_action";
    public static final String KEY_PRESS_TAP = "lenovo_pen_button_press_tap_action";
    // Whether a stroke started while holding the button erases. Handled by the touch driver,
    // which then owns the hold-and-tap gesture.
    public static final String KEY_ERASER_HOLD = "lenovo_pen_eraser_hold";

    public static final String ACTION_NONE = "none";
    public static final String ACTION_SCREENSHOT = "screenshot";
    public static final String ACTION_PLAY_PAUSE = "play_pause";
    public static final String ACTION_NEXT_TRACK = "next_track";
    public static final String ACTION_PREVIOUS_TRACK = "previous_track";
    public static final String ACTION_PAGE_DOWN = "page_down";
    public static final String ACTION_PAGE_UP = "page_up";
    // Switches the pen between drawing and erasing. Handled by the touch driver.
    public static final String ACTION_ERASER_TOGGLE = "eraser_toggle";

    private PenButtonActions() {
    }

    /** Whether the keycode is one the pen keylayout produces. */
    public static boolean isPenKeyCode(int keyCode) {
        return keyCode >= KeyEvent.KEYCODE_F13 && keyCode <= KeyEvent.KEYCODE_F18;
    }

    /**
     * Returns the settings key holding the action for the gesture, or null for pen keys
     * without a configurable action (triple press and the disconnect notice).
     */
    public static String settingForKeyCode(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_F13:
                return KEY_SINGLE;
            case KeyEvent.KEYCODE_F14:
                return KEY_DOUBLE;
            case KeyEvent.KEYCODE_F16:
                return KEY_LONG;
            case KeyEvent.KEYCODE_F17:
                return KEY_PRESS_TAP;
            default:
                return null;
        }
    }
}
