/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.sound.dolby;

import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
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

    private static final String TAG = "DolbySettings";

    private static final String KEY_MASTER = "dolby_master";
    private static final String KEY_PROFILE = "dolby_profile";

    /** Settings.Global 1/0, observed and applied by daxService. */
    static final String SETTING_DAP_STATE = "dlb_dap_state";
    /** Settings.Global profile index, observed and applied by daxService. */
    static final String SETTING_PROFILE = "dolby_dap_profile";

    static final int PROFILE_DYNAMIC = 0;
    static final int PROFILE_MOVIE = 1;
    static final int PROFILE_MUSIC = 2;

    private SwitchPreferenceCompat mMaster;
    private ListPreference mProfile;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.dolby_settings, rootKey);

        mMaster = findPreference(KEY_MASTER);
        mProfile = findPreference(KEY_PROFILE);

        mMaster.setOnPreferenceChangeListener(this);
        mProfile.setOnPreferenceChangeListener(this);
        mProfile.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());

        refreshFromSettings();
        updateEnabledStates();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshFromSettings();
        updateEnabledStates();
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final Context context = requireContext();
        final String key = preference.getKey();
        final boolean written;

        if (KEY_MASTER.equals(key)) {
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
        mProfile.setValue(String.valueOf(readProfile(context)));
    }

    private void updateEnabledStates() {
        updateEnabledStates(mMaster.isChecked());
    }

    private void updateEnabledStates(boolean enabled) {
        mProfile.setEnabled(enabled);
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
        return putGlobalInt(context, SETTING_DAP_STATE, enabled ? 1 : 0);
    }

    private static boolean writeProfile(Context context, int profile) {
        return putGlobalInt(context, SETTING_PROFILE, profile);
    }

    private static boolean putGlobalInt(Context context, String key, int value) {
        try {
            return Settings.Global.putInt(context.getContentResolver(), key, value);
        } catch (SecurityException e) {
            Log.w(TAG, "Failed to write " + key, e);
            return false;
        }
    }
}
