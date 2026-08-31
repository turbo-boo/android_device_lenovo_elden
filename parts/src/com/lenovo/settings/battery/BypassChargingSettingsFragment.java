/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.battery;

import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import com.lenovo.settings.R;

public class BypassChargingSettingsFragment extends SettingsBasePreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String BYPASS_CHARGING_KEY = "bypass_charging_switch";

    private SwitchPreferenceCompat mBypassChargingPreference;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.bypass_charging_settings, rootKey);

        mBypassChargingPreference = findPreference(BYPASS_CHARGING_KEY);
        if (mBypassChargingPreference != null) {
            mBypassChargingPreference.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateState();
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference != mBypassChargingPreference || !(newValue instanceof Boolean)) {
            return false;
        }

        boolean success = BypassChargingManager.setBypassEnabled((Boolean) newValue);
        if (!success) {
            Toast.makeText(requireContext(), R.string.bypass_charging_error,
                    Toast.LENGTH_SHORT).show();
        }
        return success;
    }

    private void updateState() {
        if (mBypassChargingPreference != null) {
            mBypassChargingPreference.setChecked(BypassChargingManager.isBypassEnabled());
        }
    }
}
