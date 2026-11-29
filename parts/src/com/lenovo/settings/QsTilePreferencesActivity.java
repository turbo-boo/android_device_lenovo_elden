/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;

import com.lenovo.settings.battery.BypassChargingTileService;
import com.lenovo.settings.peripheral.StylusRefreshRateTileService;

/**
 * Single handler for {@link android.service.quicksettings.TileService#ACTION_QS_TILE_PREFERENCES}
 * within com.lenovo.settings.
 *
 * <p>SystemUI resolves the long-press target with
 * {@code resolveActivity(Intent(ACTION_QS_TILE_PREFERENCES).setPackage(tilePackage))} which
 * requires a unique match per package. Declaring the filter on several activities (Dolby, Bypass)
 * made the resolution ambiguous for the tiles. This router is the only activity with the filter;
 * it dispatches on {@link Intent#EXTRA_COMPONENT_NAME} (the ComponentName of the tile's
 * TileService, set by SystemUI).
 */
public class QsTilePreferencesActivity extends Activity {

    private static final String DOLBY_SETTINGS_CLS =
            "com.lenovo.settings.sound.dolby.DolbySettingsActivity";
    private static final String BYPASS_SETTINGS_CLS =
            "com.lenovo.settings.battery.BypassChargingSettingsActivity";
    private static final String STYLUS_SETTINGS_CLS =
            "com.lenovo.settings.peripheral.StylusSettingsActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ComponentName tile = getIntent().getParcelableExtra(
                Intent.EXTRA_COMPONENT_NAME, ComponentName.class);
        String tileClass = tile != null ? tile.getClassName() : null;
        String target;
        if (BypassChargingTileService.class.getName().equals(tileClass)) {
            target = BYPASS_SETTINGS_CLS;
        } else if (StylusRefreshRateTileService.class.getName().equals(tileClass)) {
            target = STYLUS_SETTINGS_CLS;
        } else {
            target = DOLBY_SETTINGS_CLS;
        }

        Intent i = new Intent();
        i.setClassName(getPackageName(), target);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }
}
