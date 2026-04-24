/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/*
 * Ported from lolipuru's Asphalt bypass charging QS tile
 * (device/lenovo/asphalt, commit 2107936).
 */

package com.lenovo.settings.battery;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

public class BypassChargingTileService extends TileService {

    private static final String TAG = "BypassTileService";

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileUI();
    }

    @Override
    public void onClick() {
        super.onClick();

        boolean currentState = BypassChargingManager.isBypassEnabled();
        boolean newState = !currentState;

        boolean success = BypassChargingManager.setBypassEnabled(newState);

        if (success) {
            Log.d(TAG, "Successfully set bypass charging to: " + newState);
        } else {
            Log.e(TAG, "Failed to set bypass charging");
        }

        updateTileUI();
    }

    private void updateTileUI() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        tile.setState(BypassChargingManager.isBypassEnabled()
                ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
