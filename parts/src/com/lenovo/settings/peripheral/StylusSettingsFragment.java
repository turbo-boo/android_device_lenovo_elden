/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.ListPreference;
import androidx.preference.PreferenceManager;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import com.lenovo.settings.R;

public class StylusSettingsFragment extends SettingsBasePreferenceFragment implements
        SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String TAG = "LenovoPeripheralManagerPenUtils";
    private static final String STYLUS_KEY = "stylus_switch_key";
    private static final String STYLUS_REFRESH_RATE_KEY = "stylus_refresh_rate_key";

    private SharedPreferences mStylusPreference;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.stylus_settings, rootKey);

        mStylusPreference = PreferenceManager.getDefaultSharedPreferences(getContext());
        SwitchPreferenceCompat switchPreference = findPreference(STYLUS_KEY);
        ListPreference refreshRatePreference = findPreference(STYLUS_REFRESH_RATE_KEY);

        switchPreference.setChecked(mStylusPreference.getBoolean(STYLUS_KEY, false));
        switchPreference.setEnabled(true);
        refreshRatePreference.setValue(
                mStylusPreference.getString(STYLUS_REFRESH_RATE_KEY, "120"));
        refreshRatePreference.setSummaryProvider(
                ListPreference.SimpleSummaryProvider.getInstance());
    }

    @Override
    public void onResume() {
        super.onResume();
        mStylusPreference.registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        mStylusPreference.unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreference, String key) {
        // The quick settings tile can change the limit while this screen is open.
        if (STYLUS_REFRESH_RATE_KEY.equals(key)) {
            ListPreference refreshRatePreference = findPreference(STYLUS_REFRESH_RATE_KEY);
            refreshRatePreference.setValue(
                    sharedPreference.getString(STYLUS_REFRESH_RATE_KEY, "120"));
        }
    }
}
