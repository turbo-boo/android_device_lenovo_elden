/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.peripheral;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.preference.PreferenceManager;

import com.lenovo.settings.R;

/**
 * Toggles the refresh rate limit applied while a stylus is connected. Turning it off stores
 * the current limit so turning it back on restores 120 Hz or 60 Hz as chosen in the stylus
 * settings. PenUtilsService applies the change through its preference listener.
 */
public class StylusRefreshRateTileService extends TileService {

    private static final String STYLUS_REFRESH_RATE_KEY = "stylus_refresh_rate_key";
    private static final String LAST_LIMIT_KEY = "stylus_refresh_rate_last_limit";
    private static final String LIMIT_DEFAULT = "120";
    private static final String LIMIT_OFF = "off";

    private SharedPreferences mPrefs;

    private final SharedPreferences.OnSharedPreferenceChangeListener mPrefsListener =
            (prefs, key) -> {
                if (STYLUS_REFRESH_RATE_KEY.equals(key)) {
                    updateTile();
                }
            };

    @Override
    public void onCreate() {
        super.onCreate();
        mPrefs = PreferenceManager.getDefaultSharedPreferences(this);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        mPrefs.registerOnSharedPreferenceChangeListener(mPrefsListener);
        updateTile();
    }

    @Override
    public void onStopListening() {
        mPrefs.unregisterOnSharedPreferenceChangeListener(mPrefsListener);
        super.onStopListening();
    }

    @Override
    public void onClick() {
        super.onClick();
        String limit = getLimit();
        if (LIMIT_OFF.equals(limit)) {
            mPrefs.edit().putString(STYLUS_REFRESH_RATE_KEY,
                    mPrefs.getString(LAST_LIMIT_KEY, LIMIT_DEFAULT)).apply();
        } else {
            mPrefs.edit()
                    .putString(LAST_LIMIT_KEY, limit)
                    .putString(STYLUS_REFRESH_RATE_KEY, LIMIT_OFF)
                    .apply();
        }
        updateTile();
    }

    private String getLimit() {
        return mPrefs.getString(STYLUS_REFRESH_RATE_KEY, LIMIT_DEFAULT);
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        String limit = getLimit();
        boolean active = !LIMIT_OFF.equals(limit);
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(active
                ? getString(R.string.stylus_refresh_rate_tile_limit, limit)
                : getString(R.string.stylus_refresh_rate_tile_off));
        tile.updateTile();
    }
}
