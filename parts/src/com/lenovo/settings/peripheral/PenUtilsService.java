/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.app.ActivityManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.database.ContentObserver;
import android.graphics.PixelFormat;
import android.hardware.input.InputManager;
import android.hardware.input.InputManager.InputDeviceListener;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.View;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import androidx.preference.PreferenceManager;

import lineageos.providers.LineageSettings;
import vendor.lineage.touch.IHighTouchPollingRate;

public class PenUtilsService extends Service {

    private static final String TAG = "LenovoPartsPenUtilsService";
    private static final boolean DEBUG = false;

    private static final String STYLUS_KEY = "stylus_switch_key";
    private static final String STYLUS_REFRESH_RATE_KEY = "stylus_refresh_rate_key";
    // Set once a Lenovo pen has connected over Bluetooth. Like stock (which keys this on
    // persist.sys.lenovo.pen.sn), the touch controller then stays in pen mode so the pen
    // keeps working while Bluetooth is off or the pen has dropped its BLE link.
    private static final String PEN_SEEN_KEY = "stylus_pen_seen";
    private static final String PEN_MODE_NODE = "/proc/support_pen";
    private static final String PEN_REFRESH_RATE_DEFAULT = "120";
    private static final String PEN_REFRESH_RATE_OFF = "off";
    private static final String PEN_OVERRIDE_ACTIVE_KEY = "stylus_refresh_override_active";
    private static final String SAVED_PEAK_RATE_PRESENT_KEY = "stylus_saved_peak_rate_present";
    private static final String SAVED_PEAK_RATE_KEY = "stylus_saved_peak_rate";
    private static final String LEGACY_SAVED_HIGH_TOUCH_POLLING_KEY =
            "stylus_saved_high_touch_polling";
    private static final String HIGH_TOUCH_POLLING_RATE_SERVICE =
            "vendor.lineage.touch.IHighTouchPollingRate/default";
    private static final String PEN_HIGH_TOUCH_POLLING_CONSTRAINT_PROPERTY =
            "sys.lenovo.pen_high_touch_polling_constraint";
    private static final String[] PEN_ERASER_KEYS = {
        PenButtonActions.KEY_SINGLE,
        PenButtonActions.KEY_DOUBLE,
        PenButtonActions.KEY_LONG,
        PenButtonActions.KEY_PRESS_TAP,
        PenButtonActions.KEY_ERASER_HOLD,
    };
    private static final int REFRESH_RATE_RETRY_DELAY_MS = 1000;
    private static final int REFRESH_RATE_MAX_RETRIES = 5;

    private static boolean mIsPenModeEnabled;
    private static boolean mIsPenModeForced;
    private static boolean mIsPenConnected;

    private static InputManager mInputManager;
    private static SharedPreferences mSharedPrefs;

    private boolean mPenConstraintsActive;
    private int mCurrentUserId;
    private Handler mHandler;
    private WindowManager mWindowManager;
    private View mRefreshRateWindow;
    private int mRefreshRateRetryCount;

    private final ContentObserver mHighTouchPollingRateObserver = new ContentObserver(
            new Handler()) {
        @Override
        public void onChange(boolean selfChange) {
            if (mPenConstraintsActive) {
                // Keep the user's setting intact while applying the pen constraint at the HAL.
                mHandler.post(() -> {
                    if (mPenConstraintsActive) {
                        setHighTouchPollingRate(false);
                    }
                });
            }
        }
    };

    private final ContentObserver mPenEraserObserver = new ContentObserver(new Handler()) {
        @Override
        public void onChange(boolean selfChange) {
            PenEraserControl.apply(PenUtilsService.this, mCurrentUserId);
        }
    };

    private final BroadcastReceiver mUserSwitchReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_USER_SWITCHED.equals(intent.getAction())) {
                switchUser(intent.getIntExtra(
                        Intent.EXTRA_USER_HANDLE, ActivityManager.getCurrentUser()));
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (DEBUG) Log.d(TAG, "Creating service");
        mCurrentUserId = ActivityManager.getCurrentUser();
        mHandler = new Handler(getMainLooper());
        mInputManager = (InputManager) getSystemService(Context.INPUT_SERVICE);
        mInputManager.registerInputDeviceListener(mInputDeviceListener, null);
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(this);
        mSharedPrefs.registerOnSharedPreferenceChangeListener(mSharedPrefsListener);
        mIsPenModeForced = mSharedPrefs.getBoolean(STYLUS_KEY, false);
        mWindowManager = getSystemService(WindowManager.class);
        migrateLegacyRefreshRateOverride();
        migrateLegacyHighTouchPolling();
        registerUserObservers(mCurrentUserId);
        registerReceiverAsUser(mUserSwitchReceiver, UserHandle.ALL,
                new IntentFilter(Intent.ACTION_USER_SWITCHED), null, mHandler);
        // The touch driver starts with eraser modes off after every boot.
        PenEraserControl.apply(this, mCurrentUserId);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (DEBUG) Log.d(TAG, "onStartCommand");
        updateForegroundUser();
        refreshPenMode();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (DEBUG) Log.d(TAG, "onDestroy");
        restorePenConstraints();
        mInputManager.unregisterInputDeviceListener(mInputDeviceListener);
        mSharedPrefs.unregisterOnSharedPreferenceChangeListener(mSharedPrefsListener);
        unregisterUserObservers();
        unregisterReceiver(mUserSwitchReceiver);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void registerUserObservers(int userId) {
        for (String key : PEN_ERASER_KEYS) {
            getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(key), false, mPenEraserObserver, userId);
        }
        getContentResolver().registerContentObserver(
                LineageSettings.System.getUriFor(
                        LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE), false,
                mHighTouchPollingRateObserver, userId);
    }

    private void unregisterUserObservers() {
        getContentResolver().unregisterContentObserver(mPenEraserObserver);
        getContentResolver().unregisterContentObserver(mHighTouchPollingRateObserver);
    }

    private void switchUser(int userId) {
        if (userId == mCurrentUserId) {
            return;
        }
        unregisterUserObservers();
        mCurrentUserId = userId;
        registerUserObservers(mCurrentUserId);
        PenEraserControl.apply(this, mCurrentUserId);
        applyPenConstraints();
    }

    private void updateForegroundUser() {
        int userId = ActivityManager.getCurrentUser();
        if (userId != mCurrentUserId) {
            switchUser(userId);
        }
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
        if (penConnected && !mSharedPrefs.getBoolean(PEN_SEEN_KEY, false)) {
            mSharedPrefs.edit().putBoolean(PEN_SEEN_KEY, true).apply();
        }
        boolean penModeEnabled = mIsPenModeForced || mIsPenConnected
                || mSharedPrefs.getBoolean(PEN_SEEN_KEY, false);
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

    private boolean isHighTouchPollingRateSettingEnabled() {
        return LineageSettings.System.getIntForUser(getContentResolver(),
                LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE, 0, mCurrentUserId) != 0;
    }

    private void setHighTouchPollingRate(boolean enabled) {
        try {
            SystemProperties.set(PEN_HIGH_TOUCH_POLLING_CONSTRAINT_PROPERTY,
                    mPenConstraintsActive ? "1" : "0");
        } catch (RuntimeException e) {
            Log.e(TAG, "Unable to set pen high touch polling constraint", e);
        }

        try {
            IBinder binder = ServiceManager.getService(HIGH_TOUCH_POLLING_RATE_SERVICE);
            if (binder == null) {
                Log.w(TAG, "High touch polling HAL is unavailable");
                return;
            }
            IHighTouchPollingRate service = IHighTouchPollingRate.Stub.asInterface(binder);
            service.setEnabled(enabled);
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Unable to set high touch polling rate at the HAL", e);
        }
    }

    private void applyPenConstraints() {
        int refreshRateLimit = getPenRefreshRateLimit();
        if (!mIsPenConnected || refreshRateLimit == 0) {
            restorePenConstraints();
            return;
        }

        mPenConstraintsActive = true;
        applyRefreshRateLimit(refreshRateLimit);
        setHighTouchPollingRate(false);
    }

    private void restorePenConstraints() {
        mPenConstraintsActive = false;
        mHandler.removeCallbacks(mRefreshRateRetry);
        mRefreshRateRetryCount = 0;
        removeRefreshRateLimit();
        setHighTouchPollingRate(isHighTouchPollingRateSettingEnabled());
    }

    private void migrateLegacyRefreshRateOverride() {
        if (mSharedPrefs.getBoolean(PEN_OVERRIDE_ACTIVE_KEY, false)) {
            boolean peakRateWasPresent = mSharedPrefs.getBoolean(
                    SAVED_PEAK_RATE_PRESENT_KEY, false);
            String savedPeakRate = peakRateWasPresent
                    ? mSharedPrefs.getString(SAVED_PEAK_RATE_KEY, null) : null;
            Settings.System.putString(getContentResolver(),
                    Settings.System.PEAK_REFRESH_RATE, savedPeakRate);
        }

        mSharedPrefs.edit()
                .remove(PEN_OVERRIDE_ACTIVE_KEY)
                .remove(SAVED_PEAK_RATE_PRESENT_KEY)
                .remove(SAVED_PEAK_RATE_KEY)
                .apply();
    }

    private void migrateLegacyHighTouchPolling() {
        if (!mSharedPrefs.contains(LEGACY_SAVED_HIGH_TOUCH_POLLING_KEY)) {
            return;
        }

        boolean enabled = mSharedPrefs.getBoolean(LEGACY_SAVED_HIGH_TOUCH_POLLING_KEY, false);
        LineageSettings.System.putIntForUser(getContentResolver(),
                LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE, enabled ? 1 : 0,
                mCurrentUserId);
        mSharedPrefs.edit().remove(LEGACY_SAVED_HIGH_TOUCH_POLLING_KEY).commit();
    }

    private void applyRefreshRateLimit(int refreshRateLimit) {
        if (mRefreshRateWindow == null) {
            mRefreshRateWindow = new View(this);
            mRefreshRateWindow.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }

        WindowManager.LayoutParams params = createRefreshRateWindowParams(refreshRateLimit);
        try {
            if (mRefreshRateWindow.isAttachedToWindow()) {
                mWindowManager.updateViewLayout(mRefreshRateWindow, params);
            } else {
                mWindowManager.addView(mRefreshRateWindow, params);
            }
            mRefreshRateRetryCount = 0;
            mHandler.removeCallbacks(mRefreshRateRetry);
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to apply temporary pen refresh rate limit", e);
            scheduleRefreshRateRetry();
        }
    }

    private WindowManager.LayoutParams createRefreshRateWindowParams(int refreshRateLimit) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSPARENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = -1;
        params.y = -1;
        params.preferredMaxDisplayRefreshRate = refreshRateLimit;
        params.setTitle("LenovoParts pen refresh rate limit");
        return params;
    }

    private void removeRefreshRateLimit() {
        if (mRefreshRateWindow != null && mRefreshRateWindow.isAttachedToWindow()) {
            try {
                mWindowManager.removeViewImmediate(mRefreshRateWindow);
            } catch (RuntimeException e) {
                Log.w(TAG, "Unable to remove temporary pen refresh rate limit", e);
            }
        }
        mRefreshRateWindow = null;
    }

    private void scheduleRefreshRateRetry() {
        if (!mPenConstraintsActive || mRefreshRateRetryCount >= REFRESH_RATE_MAX_RETRIES) {
            return;
        }
        mRefreshRateRetryCount++;
        mHandler.removeCallbacks(mRefreshRateRetry);
        mHandler.postDelayed(mRefreshRateRetry, REFRESH_RATE_RETRY_DELAY_MS);
    }

    private final Runnable mRefreshRateRetry = () -> {
        if (mPenConstraintsActive) {
            applyRefreshRateLimit(getPenRefreshRateLimit());
        }
    };

    private InputDeviceListener mInputDeviceListener = new InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int id) {
            refreshPenMode();
            PenEraserControl.apply(PenUtilsService.this, mCurrentUserId);
        }
        @Override
        public void onInputDeviceRemoved(int id) {
            refreshPenMode();
        }
        @Override
        public void onInputDeviceChanged(int id) {
            refreshPenMode();
            PenEraserControl.apply(PenUtilsService.this, mCurrentUserId);
        }
    };

    private OnSharedPreferenceChangeListener mSharedPrefsListener =
            new OnSharedPreferenceChangeListener() {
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
