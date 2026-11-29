/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.WindowManager;

import com.android.internal.os.BackgroundThread;
import com.android.internal.os.DeviceKeyHandler;
import com.android.internal.util.ScreenshotHelper;

/**
 * Handles the Lenovo Tab Pen Plus barrel button inside system_server.
 *
 * <p>Loaded by PhoneWindowManager through config_deviceKeyHandlerLibs. The pen reports each
 * press pattern as a single key once the button is released, so the action runs on key down
 * and both key down and key up are consumed.
 */
public class PenKeyHandler implements DeviceKeyHandler {

    private static final String TAG = "PenKeyHandler";

    private final Context mContext;
    private final Handler mHandler;
    private final ScreenshotHelper mScreenshotHelper;

    public PenKeyHandler(Context context) {
        mContext = context;
        mHandler = BackgroundThread.getHandler();
        mScreenshotHelper = new ScreenshotHelper(context);
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (!PenButtonActions.isPenKeyCode(keyCode) || !isLenovoPen(event.getDevice())) {
            return event;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            mHandler.post(() -> {
                try {
                    runAction(keyCode);
                } catch (RuntimeException e) {
                    Log.e(TAG, "Failed to handle pen key action", e);
                }
            });
        }
        return null;
    }

    private static boolean isLenovoPen(InputDevice device) {
        return device != null && device.getVendorId() == PenButtonActions.PEN_VENDOR_ID
                && device.getProductId() == PenButtonActions.PEN_PRODUCT_ID;
    }

    private void runAction(int keyCode) {
        ContentResolver resolver = mContext.getContentResolver();
        int userId = ActivityManager.getCurrentUser();
        String setting = PenButtonActions.settingForKeyCode(keyCode);
        String action = setting == null ? null
                : Settings.Secure.getStringForUser(resolver, setting, userId);
        if (action == null || (PenButtonActions.KEY_PRESS_TAP.equals(setting)
                && Settings.Secure.getIntForUser(resolver, PenButtonActions.KEY_ERASER_HOLD, 0,
                        userId) != 0)) {
            // Hold-to-erase gives the hold-and-tap gesture to the touch driver.
            action = PenButtonActions.ACTION_NONE;
        }
        Log.i(TAG, "Pen button " + KeyEvent.keyCodeToString(keyCode) + " -> " + action);

        switch (action) {
            case PenButtonActions.ACTION_SCREENSHOT:
                mScreenshotHelper.takeScreenshot(
                        WindowManager.ScreenshotSource.SCREENSHOT_KEY_OTHER, mHandler, null);
                break;
            case PenButtonActions.ACTION_PLAY_PAUSE:
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                break;
            case PenButtonActions.ACTION_NEXT_TRACK:
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
                break;
            case PenButtonActions.ACTION_PREVIOUS_TRACK:
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                break;
            case PenButtonActions.ACTION_PAGE_DOWN:
                injectKey(KeyEvent.KEYCODE_PAGE_DOWN);
                break;
            case PenButtonActions.ACTION_PAGE_UP:
                injectKey(KeyEvent.KEYCODE_PAGE_UP);
                break;
            default:
                // ACTION_ERASER_TOGGLE is handled by the touch driver.
                break;
        }
    }

    // Media keys go to the active media session, so they also work with the screen off.
    private void dispatchMediaKey(int keyCode) {
        AudioManager audioManager = mContext.getSystemService(AudioManager.class);
        long now = SystemClock.uptimeMillis();
        audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN,
                keyCode, 0));
        audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP,
                keyCode, 0));
    }

    // Page keys go to the focused window, which is what slide and reader apps listen to.
    private void injectKey(int keyCode) {
        InputManager inputManager = mContext.getSystemService(InputManager.class);
        long now = SystemClock.uptimeMillis();
        for (int action : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
            KeyEvent event = new KeyEvent(now, now, action, keyCode, 0, 0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
            inputManager.injectInputEvent(event, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
        }
    }
}
