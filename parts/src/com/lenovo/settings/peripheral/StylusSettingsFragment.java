/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;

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

        // The pen key handler runs in system_server, so these live in Settings.Secure.
        ContentResolver resolver = getContext().getContentResolver();
        int userId = ActivityManager.getCurrentUser();
        for (String key : new String[] {PenButtonActions.KEY_SINGLE, PenButtonActions.KEY_DOUBLE,
                PenButtonActions.KEY_LONG, PenButtonActions.KEY_PRESS_TAP}) {
            ListPreference actionPreference = findPreference(key);
            String action = Settings.Secure.getStringForUser(resolver, key, userId);
            actionPreference.setValue(action != null ? action : PenButtonActions.ACTION_NONE);
            actionPreference.setSummaryProvider(
                    ListPreference.SimpleSummaryProvider.getInstance());
            actionPreference.setOnPreferenceChangeListener((preference, newValue) -> {
                Settings.Secure.putStringForUser(
                        resolver, key, (String) newValue, ActivityManager.getCurrentUser());
                return true;
            });
        }

        // Hold-to-erase takes over the hold-and-tap gesture.
        SwitchPreferenceCompat holdPreference = findPreference(PenButtonActions.KEY_ERASER_HOLD);
        ListPreference pressTapPreference = findPreference(PenButtonActions.KEY_PRESS_TAP);
        boolean hold = Settings.Secure.getIntForUser(
                resolver, PenButtonActions.KEY_ERASER_HOLD, 0, userId) != 0;
        holdPreference.setChecked(hold);
        pressTapPreference.setEnabled(!hold);
        holdPreference.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean enabled = (Boolean) newValue;
            Settings.Secure.putIntForUser(resolver, PenButtonActions.KEY_ERASER_HOLD,
                    enabled ? 1 : 0, ActivityManager.getCurrentUser());
            pressTapPreference.setEnabled(!enabled);
            return true;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        mStylusPreference.registerOnSharedPreferenceChangeListener(this);
        ListPreference refreshRatePreference = findPreference(STYLUS_REFRESH_RATE_KEY);
        refreshRatePreference.setValue(
                mStylusPreference.getString(STYLUS_REFRESH_RATE_KEY, "120"));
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
