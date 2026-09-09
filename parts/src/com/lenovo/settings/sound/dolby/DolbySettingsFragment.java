/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.sound.dolby;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import com.lenovo.settings.R;

/**
 * Dolby Atmos controls backed by the settings contract observed by {@code daxService}.
 *
 * <p>The stock service is the sole owner of the global DAP effect and observes both settings,
 * applying changes through DMS and the full vendor tuning configuration.
 */
public class DolbySettingsFragment extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {

    private static final String LOG_TAG = "DolbySettings";

    private static final String KEY_MASTER = "dolby_master";
    private static final String KEY_PROFILE = "dolby_profile";
    private static final String KEY_ENHANCER = "dolby_enhancer";
    private static final String KEY_EFFECT = "dolby_effect";
    private static final String KEY_GEQ = "dolby_geq";

    /** Settings.Global 1/0, observed and applied by daxService. */
    static final String SETTING_DAP_STATE = "dlb_dap_state";
    /** Settings.Global profile index, observed and applied by daxService. */
    static final String SETTING_PROFILE = "dolby_dap_profile";

    static final int PROFILE_DYNAMIC = 0;
    static final int PROFILE_MOVIE = 1;
    static final int PROFILE_MUSIC = 2;

    /** Broadcast observed by daxService to persist engine values into its prefs. */
    private static final String ACTION_DAP_PARAMS_UPDATE =
            "com.dolby.intent.action.DAP_PARAMS_UPDATE";
    private static final String EXTRA_EVENT_NAME = "event name";
    private static final String EXTRA_INT_VALUE = "Integer Value";
    private static final String EVENT_PROFILE_SETTING_CHANGE = "profile_setting_change";

    /** Settings.System key stock uses to mirror the selected mode. */
    private static final String SETTING_COMMON_EFFECT = "dolby_effect_common";

    /** Per-headset master mirror, matching stock recordDolbySwitchStatusWidthHeadSet. */
    private static final String SETTING_HEADSET_MIRROR = "recordDolbySwitchStatusWidthHeadSet";


    private SwitchPreferenceCompat mMaster;
    private SwitchPreferenceCompat mSpeakerOnly;
    private DolbyRouteController mRouteController;
    private final Runnable mStateListener = () -> {
        refreshFromSettings();
        updateEnabledStates();
    };
    private ListPreference mProfile;
    private SeekBarPreference mEnhancer;
    private ListPreference mEffect;
    private Preference mGeq;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.dolby_settings, rootKey);

        mMaster = findPreference(KEY_MASTER);
        mSpeakerOnly = findPreference(DolbyRouteController.SETTING_SPEAKER_ONLY);
        mRouteController = DolbyRouteController.get(requireContext());
        mProfile = findPreference(KEY_PROFILE);
        mEnhancer = findPreference(KEY_ENHANCER);
        mEffect = findPreference(KEY_EFFECT);
        mGeq = findPreference(KEY_GEQ);

        mMaster.setOnPreferenceChangeListener(this);
        mSpeakerOnly.setOnPreferenceChangeListener(this);
        mProfile.setOnPreferenceChangeListener(this);
        mProfile.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        mEnhancer.setOnPreferenceChangeListener(this);
        mEnhancer.setMin(DolbyEffectControl.DE_MIN);
        mEnhancer.setMax(DolbyEffectControl.DE_MAX);
        mEnhancer.setShowSeekBarValue(true);
        mEffect.setOnPreferenceChangeListener(this);
        mEffect.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());

        refreshFromSettings();
        updateEnabledStates();
    }

    @Override
    public void onResume() {
        super.onResume();
        mRouteController.addListener(mStateListener);
        refreshFromSettings();
        updateEnabledStates();
    }

    @Override
    public void onPause() {
        mRouteController.removeListener(mStateListener);
        super.onPause();
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final Context context = requireContext();
        final String key = preference.getKey();
        final boolean written;

        if (DolbyRouteController.SETTING_SPEAKER_ONLY.equals(key)) {
            written = mRouteController.setSpeakerOnly((Boolean) newValue);
        } else if (KEY_MASTER.equals(key)) {
            final boolean enabled = (Boolean) newValue;
            written = writeEnabled(context, enabled);
            if (written) {
                updateEnabledStates(enabled);
            }
        } else if (KEY_PROFILE.equals(key)) {
            final int profile = Integer.parseInt((String) newValue);
            written = profile >= PROFILE_DYNAMIC
                    && profile <= PROFILE_MUSIC
                    && writeProfile(context, profile);
            if (written) {
                mirrorCommonEffect(context, profile);
                mProfile.setValue(String.valueOf(profile));
                refreshProfileParameters(profile);
                updateEnabledStates(mMaster.isChecked());
            }
        } else if (KEY_ENHANCER.equals(key)) {
            final int amount = (Integer) newValue;
            written = writeEnhancer(context, amount);
        } else if (KEY_EFFECT.equals(key)) {
            final int preset = Integer.parseInt((String) newValue);
            written = writeIeqPreset(preset);
        } else {
            return false;
        }

        if (!written) {
            Toast.makeText(context, R.string.dolby_unavailable, Toast.LENGTH_SHORT).show();
        }
        return written;
    }

    private void refreshFromSettings() {
        final Context context = requireContext();
        mMaster.setChecked(readEnabled(context));
        mSpeakerOnly.setChecked(mRouteController.isSpeakerOnly());
        final int profile = readProfile(context);
        mProfile.setValue(String.valueOf(profile));
        refreshProfileParameters(profile);
    }

    private void refreshProfileParameters(int profile) {
        mEnhancer.setValue(readEnhancer(profile));
        final int[] ieq = DolbyEffectControl.getProfileParam(
                PROFILE_MUSIC, DolbyEffectControl.PARAM_IEID, 1);
        mEffect.setValue(String.valueOf(ieq != null ? ieq[0] : 0));
    }

    private void updateEnabledStates() {
        updateEnabledStates(mMaster.isChecked());
    }

    private void updateEnabledStates(boolean enabled) {
        mMaster.setEnabled(!mRouteController.isBlocked());
        mMaster.setSummary(mRouteController.isBlocked()
                ? getString(R.string.dolby_speaker_only_blocked)
                : getString(R.string.dolby_master_summary));
        final int profile = Integer.parseInt(mProfile.getValue());
        mProfile.setEnabled(enabled);
        final boolean headset = isHeadsetConnected(requireContext());
        mEnhancer.setVisible(enabled && profile == PROFILE_MOVIE);
        mEnhancer.setEnabled(enabled && profile == PROFILE_MOVIE);
        mEffect.setVisible(enabled && profile == PROFILE_MUSIC);
        mEffect.setEnabled(enabled && profile == PROFILE_MUSIC);
        mGeq.setVisible(false);
        mGeq.setEnabled(enabled && profile == PROFILE_MUSIC && !headset);
        mGeq.setSummary(headset ? getString(R.string.dolby_geq_headset_tips) : null);
    }

    static boolean readEnabled(Context context) {
        return Settings.Global.getInt(
                context.getContentResolver(), SETTING_DAP_STATE, 1) == 1;
    }

    static int readProfile(Context context) {
        int profile = Settings.Global.getInt(
                context.getContentResolver(), SETTING_PROFILE, PROFILE_DYNAMIC);
        if (profile < PROFILE_DYNAMIC || profile > PROFILE_MUSIC) {
            return PROFILE_DYNAMIC;
        }
        return profile;
    }

    static boolean writeEnabled(Context context, boolean enabled) {
        return DolbyRouteController.get(context).setEnabled(enabled);
    }

    private static boolean writeProfile(Context context, int profile) {
        return putGlobalInt(context, SETTING_PROFILE, profile);
    }

    private static boolean putGlobalInt(Context context, String key, int value) {
        try {
            return Settings.Global.putInt(context.getContentResolver(), key, value);
        } catch (SecurityException e) {
            Log.w(LOG_TAG, "Failed to write " + key, e);
            return false;
        }
    }

    /** Represents a disabled Dialogue Enhancer as zero without losing its saved amount. */
    private static int readEnhancer(int profile) {
        final int[] enabled = DolbyEffectControl.getProfileParam(
                profile, DolbyEffectControl.PARAM_DEON, 1);
        if (enabled == null || enabled[0] == 0) {
            return 0;
        }
        final int[] vals = DolbyEffectControl.getProfileParam(
                profile, DolbyEffectControl.PARAM_DEA, 1);
        return vals != null ? vals[0] : 0;
    }

    /**
     * Writes Movie Dialogue Enhancer amount, mirroring stock: 0 disables the
     * enhancer, otherwise the amount is applied directly.
     */
    private boolean writeEnhancer(Context context, int amount) {
        if (amount < DolbyEffectControl.DE_MIN || amount > DolbyEffectControl.DE_MAX) {
            return false;
        }
        final boolean ok;
        if (amount == 0) {
            ok = DolbyEffectControl.setProfileParam(PROFILE_MOVIE,
                    DolbyEffectControl.PARAM_DEON, new int[]{0});
        } else {
            final boolean on = DolbyEffectControl.setProfileParam(PROFILE_MOVIE,
                    DolbyEffectControl.PARAM_DEON, new int[]{1});
            ok = on && DolbyEffectControl.setProfileParam(PROFILE_MOVIE,
                    DolbyEffectControl.PARAM_DEA, new int[]{amount});
        }
        if (ok) {
            notifyProfileSettingChanged(context, PROFILE_MOVIE);
        }
        return ok;
    }

    /** Writes Music IEQ preset for the current tuning. */
    private boolean writeIeqPreset(int preset) {
        final boolean ok = DolbyEffectControl.setProfileParam(PROFILE_MUSIC,
                DolbyEffectControl.PARAM_IEID, new int[]{preset});
        if (ok) {
            notifyProfileSettingChanged(requireContext(), PROFILE_MUSIC);
        }
        return ok;
    }

    /** Stock mirrors the selected mode into Settings.System dolby_effect_common. */
    private static void mirrorCommonEffect(Context context, int profile) {
        try {
            Settings.System.putInt(context.getContentResolver(), SETTING_COMMON_EFFECT, profile);
        } catch (SecurityException e) {
            Log.w(LOG_TAG, "Failed to mirror common effect", e);
        }
    }

    /**
     * Asks daxService to persist current engine values into its prefs,
     * matching the stock {@code profile_setting_change} contract.
     */
    private void notifyProfileSettingChanged(Context context, int profile) {
        final Intent intent = new Intent(ACTION_DAP_PARAMS_UPDATE);
        intent.putExtra(EXTRA_EVENT_NAME, EVENT_PROFILE_SETTING_CHANGE);
        intent.putExtra(EXTRA_INT_VALUE, profile);
        context.sendBroadcastAsUser(intent, UserHandle.CURRENT);
    }

    /** Stock headset check: wired or HSP/HFP/A2DP connection. */
    static boolean isHeadsetConnected(Context context) {
        final AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio != null && audio.isWiredHeadsetOn()) {
            return true;
        }
        final BluetoothManager bt = context.getSystemService(BluetoothManager.class);
        if (bt == null) {
            return false;
        }
        final BluetoothAdapter adapter = bt.getAdapter();
        return adapter != null && adapter.isEnabled()
                && (adapter.getProfileConnectionState(1) == 2
                        || adapter.getProfileConnectionState(2) == 2);
    }
}
