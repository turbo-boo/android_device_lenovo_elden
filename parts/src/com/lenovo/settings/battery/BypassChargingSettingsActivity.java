/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.battery;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

import com.lenovo.settings.R;

public class BypassChargingSettingsActivity extends CollapsingToolbarBaseActivity {

    private static final String TAG_BYPASS_CHARGING = "bypass_charging";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setTitle(R.string.bypass_qs_tile);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                            new BypassChargingSettingsFragment(), TAG_BYPASS_CHARGING)
                    .commit();
        }
    }
}
