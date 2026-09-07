/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.sound.dolby;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** QS tile for the master state observed and applied by daxService. */
public class DolbyTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileUi();
    }

    @Override
    public void onClick() {
        super.onClick();
        final boolean newState = !DolbySettingsFragment.readEnabled(this);
        DolbySettingsFragment.writeEnabled(this, newState);
        updateTileUi();
    }

    private void updateTileUi() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        tile.setState(DolbySettingsFragment.readEnabled(this)
                ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
