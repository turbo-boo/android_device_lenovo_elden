/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.lenovo.settings.sound.dolby;

import android.content.Context;
import android.database.ContentObserver;
import android.media.AudioAttributes;
import android.media.AudioDeviceAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/** Applies the optional speaker-only policy without losing the user's speaker state. */
public final class DolbyRouteController {
    private static final String TAG = "DolbyRouteController";
    static final String SETTING_SPEAKER_ONLY = "dolby_speaker_only";
    private static final String SETTING_SPEAKER_ENABLED = "dolby_speaker_enabled";
    private static final AudioAttributes MEDIA = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    private static DolbyRouteController sInstance;
    private final Context mContext;
    private final List<Runnable> mListeners = new ArrayList<>();
    private boolean mSpeakerRoute;

    public static DolbyRouteController get(Context context) {
        if (sInstance == null) {
            sInstance = new DolbyRouteController(context.getApplicationContext());
        }
        return sInstance;
    }

    private DolbyRouteController(Context context) {
        mContext = context;
        final AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio != null) {
            audio.addOnDevicesForAttributesChangedListener(MEDIA, context.getMainExecutor(),
                    (attributes, devices) -> {
                        mSpeakerRoute = isSpeakerRoute(devices);
                        applyPolicy();
                    });
            mSpeakerRoute = isSpeakerRoute(audio.getDevicesForAttributes(MEDIA));
        }
        final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                applyPolicy();
            }
        };
        for (String key : new String[]{SETTING_SPEAKER_ONLY, SETTING_SPEAKER_ENABLED,
                DolbySettingsFragment.SETTING_DAP_STATE, DolbySettingsFragment.SETTING_PROFILE}) {
            context.getContentResolver().registerContentObserver(
                    Settings.Global.getUriFor(key), false, observer);
        }
        applyPolicy();
    }

    private static boolean isSpeakerRoute(List<AudioDeviceAttributes> devices) {
        if (devices.isEmpty()) {
            return false;
        }
        for (AudioDeviceAttributes device : devices) {
            if (device.getType() != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    && device.getType() != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE) {
                return false;
            }
        }
        return true;
    }

    public boolean isSpeakerOnly() {
        return Settings.Global.getInt(mContext.getContentResolver(), SETTING_SPEAKER_ONLY, 0) == 1;
    }

    public boolean isBlocked() {
        return isSpeakerOnly() && !mSpeakerRoute;
    }

    public boolean setSpeakerOnly(boolean enabled) {
        if (enabled == isSpeakerOnly()) {
            return true;
        }
        if (enabled) {
            // Save before enforcing the policy, including when an external route is active.
            if (!putInt(SETTING_SPEAKER_ENABLED,
                    DolbySettingsFragment.readEnabled(mContext) ? 1 : 0)) {
                return false;
            }
        }
        if (!putInt(SETTING_SPEAKER_ONLY, enabled ? 1 : 0)) {
            return false;
        }
        if (!enabled) {
            return putInt(DolbySettingsFragment.SETTING_DAP_STATE, speakerEnabled() ? 1 : 0);
        }
        applyPolicy();
        return true;
    }

    public boolean setEnabled(boolean enabled) {
        if (isBlocked()) {
            return false;
        }
        if (isSpeakerOnly() && !putInt(SETTING_SPEAKER_ENABLED, enabled ? 1 : 0)) {
            return false;
        }
        return putInt(DolbySettingsFragment.SETTING_DAP_STATE, enabled ? 1 : 0);
    }

    private boolean speakerEnabled() {
        return Settings.Global.getInt(mContext.getContentResolver(), SETTING_SPEAKER_ENABLED,
                DolbySettingsFragment.readEnabled(mContext) ? 1 : 0) == 1;
    }

    private void applyPolicy() {
        if (isSpeakerOnly()) {
            final boolean enabled = mSpeakerRoute && speakerEnabled();
            if (DolbySettingsFragment.readEnabled(mContext) != enabled) {
                putInt(DolbySettingsFragment.SETTING_DAP_STATE, enabled ? 1 : 0);
            }
        }
        for (Runnable listener : new ArrayList<>(mListeners)) {
            listener.run();
        }
    }

    public void addListener(Runnable listener) {
        mListeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        mListeners.remove(listener);
    }

    private boolean putInt(String key, int value) {
        try {
            return Settings.Global.putInt(mContext.getContentResolver(), key, value);
        } catch (SecurityException e) {
            Log.w(TAG, "Failed to write " + key, e);
            return false;
        }
    }
}
