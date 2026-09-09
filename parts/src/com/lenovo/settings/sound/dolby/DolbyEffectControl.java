/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.sound.dolby;

import android.media.audiofx.AudioEffect;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

/**
 * Direct AudioEffect client for Dolby DAP parameters.
 *
 * <p>Mirrors the stock ZuiSettings {@code DolbyEffectController} behavior: creates a
 * temporary effect on the global output mix (session 0), sends the parameter, and
 * releases it. daxService remains the owner of the persistent effect; values written
 * here are picked up into its prefs via the {@code profile_setting_change} broadcast.
 */
public final class DolbyEffectControl {

    private static final String TAG = "DolbyEffectControl";

    private static final UUID EFFECT_TYPE_DOLBY_AUDIO_PROCESSING =
            UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa");
    /** DsParams.DialogEnhancementEnable. */
    public static final int PARAM_DEON = 105;
    /** CPDP command id for setParameter. */
    private static final int EFFECT_PARAM_CPDP_VALUES = 5;

    /** setDapParameter(profile, param, values) magic. */
    private static final int MAGIC_SET_PROFILE_PARAM = 0x1000000;
    /** getDapParameter(profile, param) base. */
    private static final int MAGIC_GET_PROFILE_PARAM = 0x1000005;

    /** DsParams.DialogEnhancementAmount. */
    public static final int PARAM_DEA = 108;
    /** DsParams.IntelligentEqualizerPreset. */
    public static final int PARAM_IEID = 104;
    /** DsParams.GraphicEqualizerBandGains. */
    public static final int PARAM_GEBG = 110;

    /** Stock Dialogue Enhancer range. */
    public static final int DE_MIN = 0;
    public static final int DE_MAX = 16;

    /** Stock GEQ band count and gain range. */
    public static final int GEQ_BANDS = 20;
    public static final int GEQ_GAIN_MIN = -6;
    public static final int GEQ_GAIN_MAX = 6;

    private DolbyEffectControl() {
    }

    private static AudioEffect open() {
        AudioEffect effect = null;
        try {
            effect = new AudioEffect(
                    AudioEffect.EFFECT_TYPE_NULL, EFFECT_TYPE_DOLBY_AUDIO_PROCESSING, 0, 0);
            if (effect.hasControl()) {
                return effect;
            }
            Log.e(TAG, "Dolby audio effect is out of control");
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to open Dolby audio effect", e);
        }
        if (effect != null) {
            effect.release();
        }
        return null;
    }

    /** Sends setDapParameter(profile, paramId, values) and releases the effect. */
    public static boolean setProfileParam(int profile, int paramId, int[] values) {
        AudioEffect effect = open();
        if (effect == null) {
            return false;
        }
        try {
            ByteBuffer buf = ByteBuffer.allocate((values.length + 4) * 4)
                    .order(ByteOrder.LITTLE_ENDIAN);
            buf.putInt(MAGIC_SET_PROFILE_PARAM);
            buf.putInt(values.length + 1);
            buf.putInt(profile);
            buf.putInt(paramId);
            for (int v : values) {
                buf.putInt(v);
            }
            int rc = effect.setParameter(EFFECT_PARAM_CPDP_VALUES, buf.array());
            return rc >= 0;
        } catch (Exception e) {
            Log.e(TAG, "setProfileParam failed", e);
            return false;
        } finally {
            effect.release();
        }
    }

    /** Reads getDapParameter(profile, paramId), or null on failure. */
    public static int[] getProfileParam(int profile, int paramId, int length) {
        AudioEffect effect = open();
        if (effect == null) {
            return null;
        }
        try {
            byte[] reply = new byte[(length + 2) * 4];
            int rc = effect.getParameter(
                    (paramId << 16) + MAGIC_GET_PROFILE_PARAM + (profile << 8), reply);
            if (rc < 0) {
                return null;
            }
            ByteBuffer buf = ByteBuffer.wrap(reply).order(ByteOrder.LITTLE_ENDIAN);
            int[] out = new int[length];
            for (int i = 0; i < length; i++) {
                out[i] = buf.getInt();
            }
            return out;
        } catch (Exception e) {
            Log.e(TAG, "getProfileParam failed", e);
            return null;
        } finally {
            effect.release();
        }
    }
}
