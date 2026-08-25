/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.database.ContentObserver;
import android.hardware.input.InputManager;
import android.hardware.input.InputManager.InputDeviceListener;
import android.os.Handler;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.view.InputDevice;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import androidx.preference.PreferenceManager;

import lineageos.hardware.LineageHardwareManager;
import lineageos.providers.LineageSettings;

public class PenUtilsService extends Service {

    private static final String TAG = "LenovoPartsPenUtilsService";
    private static final boolean DEBUG = false;

    private static final String STYLUS_KEY = "stylus_switch_key";
    private static final String STYLUS_REFRESH_RATE_KEY = "stylus_refresh_rate_key";
    private static final String PEN_MODE_NODE = "/proc/support_pen";
    private static final String PEN_REFRESH_RATE_DEFAULT = "120";
    private static final String PEN_REFRESH_RATE_OFF = "off";
    private static final String PEN_OVERRIDE_ACTIVE_KEY = "stylus_refresh_override_active";
    private static final String SAVED_PEAK_RATE_PRESENT_KEY = "stylus_saved_peak_rate_present";
    private static final String SAVED_PEAK_RATE_KEY = "stylus_saved_peak_rate";

    private static boolean mIsPenModeEnabled;
    private static boolean mIsPenModeForced;
    private static boolean mIsPenConnected;

    private static InputManager mInputManager;
    private static SharedPreferences mSharedPrefs;

    private LineageHardwareManager mHardwareManager;
    private boolean mPenConstraintsActive;
    private float mAppliedPeakRefreshRate = Float.NaN;

    private final ContentObserver mPeakRefreshRateObserver = new ContentObserver(
            new Handler()) {
        @Override
        public void onChange(boolean selfChange) {
            if (!mPenConstraintsActive) {
                return;
            }

            float currentRate = getCurrentPeakRefreshRate();
            if (Float.compare(currentRate, mAppliedPeakRefreshRate) == 0) {
                return;
            }

            saveUserPeakRefreshRate();
            applyPenConstraints();
        }
    };

    private final ContentObserver mHighTouchPollingRateObserver = new ContentObserver(
            new Handler()) {
        @Override
        public void onChange(boolean selfChange) {
            if (mPenConstraintsActive) {
                setHighTouchPollingRate(false);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (DEBUG) Log.d(TAG, "Creating service");
        mInputManager = (InputManager) getSystemService(Context.INPUT_SERVICE);
        mInputManager.registerInputDeviceListener(mInputDeviceListener, null);
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(this);
        mSharedPrefs.registerOnSharedPreferenceChangeListener(mSharedPrefsListener);
        mIsPenModeForced = mSharedPrefs.getBoolean(STYLUS_KEY, false);
        mHardwareManager = LineageHardwareManager.getInstance(this);
        getContentResolver().registerContentObserver(
                Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE), false,
                mPeakRefreshRateObserver);
        getContentResolver().registerContentObserver(
                LineageSettings.System.getUriFor(
                        LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE), false,
                mHighTouchPollingRateObserver);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (DEBUG) Log.d(TAG, "onStartCommand");
        refreshPenMode();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (DEBUG) Log.d(TAG, "onDestroy");
        restorePenConstraints();
        mInputManager.unregisterInputDeviceListener(mInputDeviceListener);
        mSharedPrefs.unregisterOnSharedPreferenceChangeListener(mSharedPrefsListener);
        getContentResolver().unregisterContentObserver(mPeakRefreshRateObserver);
        getContentResolver().unregisterContentObserver(mHighTouchPollingRateObserver);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void setValue(String path, String value) {
        if (path == null)
            return;

        File file = new File(path);
        if (file.exists() && file.canWrite()) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(value.getBytes());
                fos.flush();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void updatePenMode() {
        Log.d(TAG, "refreshPenMode: " + mIsPenModeEnabled);
        setValue(PEN_MODE_NODE, mIsPenModeEnabled ? "1" : "0");
    }

    private void refreshPenMode() {
        boolean penConnected = false;
        for (int id : mInputManager.getInputDeviceIds()) {
            if (isDeviceLenovoPen(id)) {
                if (DEBUG) Log.d(TAG, "refreshPenMode: Found Lenovo Pen");
                penConnected = true;
                break;
            }
        }

        mIsPenConnected = penConnected;
        boolean penModeEnabled = mIsPenModeForced || mIsPenConnected;
        if (mIsPenModeEnabled != penModeEnabled) {
            mIsPenModeEnabled = penModeEnabled;
            updatePenMode();
        }

        applyPenConstraints();
    }

    private boolean isDeviceLenovoPen(int id) {
        InputDevice inputDevice = mInputManager.getInputDevice(id);
        return inputDevice != null && inputDevice.getVendorId() == 6127
                && inputDevice.getProductId() == 24959;
    }

    private int getPenRefreshRateLimit() {
        String value = mSharedPrefs.getString(
                STYLUS_REFRESH_RATE_KEY, PEN_REFRESH_RATE_DEFAULT);
        if (PEN_REFRESH_RATE_OFF.equals(value)) {
            return 0;
        }

        try {
            int refreshRate = Integer.parseInt(value);
            return refreshRate == 60 || refreshRate == 120 ? refreshRate : 120;
        } catch (NumberFormatException e) {
            return 120;
        }
    }

    private float getCurrentPeakRefreshRate() {
        return Settings.System.getFloat(getContentResolver(),
                Settings.System.PEAK_REFRESH_RATE, Float.POSITIVE_INFINITY);
    }

    private void saveUserPeakRefreshRate() {
        String peakRate = Settings.System.getString(getContentResolver(),
                Settings.System.PEAK_REFRESH_RATE);
        SharedPreferences.Editor editor = mSharedPrefs.edit()
                .putBoolean(SAVED_PEAK_RATE_PRESENT_KEY, peakRate != null);
        if (peakRate == null) {
            editor.remove(SAVED_PEAK_RATE_KEY);
        } else {
            editor.putString(SAVED_PEAK_RATE_KEY, peakRate);
        }
        editor.apply();
    }

    private float getSavedUserPeakRefreshRate() {
        if (!mSharedPrefs.getBoolean(SAVED_PEAK_RATE_PRESENT_KEY, false)) {
            return Float.POSITIVE_INFINITY;
        }

        String value = mSharedPrefs.getString(SAVED_PEAK_RATE_KEY, "Infinity");
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return Float.POSITIVE_INFINITY;
        }
    }

    private void setHighTouchPollingRate(boolean enabled) {
        if (mHardwareManager.isSupported(
                LineageHardwareManager.FEATURE_HIGH_TOUCH_POLLING_RATE)) {
            mHardwareManager.set(
                    LineageHardwareManager.FEATURE_HIGH_TOUCH_POLLING_RATE, enabled);
        }
    }

    private void applyPenConstraints() {
        int refreshRateLimit = getPenRefreshRateLimit();
        if (!mIsPenConnected || refreshRateLimit == 0) {
            restorePenConstraints();
            return;
        }

        if (!mSharedPrefs.getBoolean(PEN_OVERRIDE_ACTIVE_KEY, false)) {
            saveUserPeakRefreshRate();
            mSharedPrefs.edit().putBoolean(PEN_OVERRIDE_ACTIVE_KEY, true).apply();
        }

        mPenConstraintsActive = true;
        float userPeakRefreshRate = getSavedUserPeakRefreshRate();
        mAppliedPeakRefreshRate = Math.min(userPeakRefreshRate, refreshRateLimit);
        if (Float.compare(getCurrentPeakRefreshRate(), mAppliedPeakRefreshRate) != 0) {
            Settings.System.putFloat(getContentResolver(),
                    Settings.System.PEAK_REFRESH_RATE, mAppliedPeakRefreshRate);
        }
        setHighTouchPollingRate(false);
    }

    private void restorePenConstraints() {
        if (!mSharedPrefs.getBoolean(PEN_OVERRIDE_ACTIVE_KEY, false)) {
            mPenConstraintsActive = false;
            mAppliedPeakRefreshRate = Float.NaN;
            return;
        }

        mPenConstraintsActive = false;
        mAppliedPeakRefreshRate = Float.NaN;
        boolean peakRateWasPresent = mSharedPrefs.getBoolean(
                SAVED_PEAK_RATE_PRESENT_KEY, false);
        String savedPeakRate = peakRateWasPresent
                ? mSharedPrefs.getString(SAVED_PEAK_RATE_KEY, null) : null;
        Settings.System.putString(getContentResolver(),
                Settings.System.PEAK_REFRESH_RATE, savedPeakRate);

        boolean highTouchPollingRateEnabled = LineageSettings.System.getInt(
                getContentResolver(),
                LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE, 0) != 0;
        setHighTouchPollingRate(highTouchPollingRateEnabled);

        mSharedPrefs.edit()
                .remove(PEN_OVERRIDE_ACTIVE_KEY)
                .remove(SAVED_PEAK_RATE_PRESENT_KEY)
                .remove(SAVED_PEAK_RATE_KEY)
                .apply();
    }

    private InputDeviceListener mInputDeviceListener = new InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int id) {
            refreshPenMode();
        }
        @Override
        public void onInputDeviceRemoved(int id) {
            refreshPenMode();
        }
        @Override
        public void onInputDeviceChanged(int id) {
            refreshPenMode();
        }
    };
    
    private OnSharedPreferenceChangeListener mSharedPrefsListener = new OnSharedPreferenceChangeListener() {
        public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
            if (key.equals(STYLUS_KEY)) {
                mIsPenModeForced = prefs.getBoolean(STYLUS_KEY, false);
                refreshPenMode();
            } else if (key.equals(STYLUS_REFRESH_RATE_KEY)) {
                applyPenConstraints();
            }
        }
    };

}
