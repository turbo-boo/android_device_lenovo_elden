/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.lenovo.settings.sound.dolby;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;
import com.lenovo.settings.R;

/** The tile's icon toggles Dolby; SystemUI presents the profile dialog on its body. */
public class DolbyTileService extends TileService {
    private DolbyRouteController mRouteController;
    private final Runnable mStateListener = this::updateTileUi;

    @Override
    public void onCreate() {
        super.onCreate();
        mRouteController = DolbyRouteController.get(this);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        mRouteController.addListener(mStateListener);
        updateTileUi();
    }

    @Override
    public void onStopListening() {
        mRouteController.removeListener(mStateListener);
        super.onStopListening();
    }

    @Override
    public void onDestroy() {
        mRouteController.removeListener(mStateListener);
        super.onDestroy();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (mRouteController.isBlocked()) {
            Toast.makeText(this, R.string.dolby_speaker_only_blocked, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!DolbySettingsFragment.writeEnabled(this, !DolbySettingsFragment.readEnabled(this))) {
            Toast.makeText(this, R.string.dolby_unavailable, Toast.LENGTH_SHORT).show();
        }
        updateTileUi();
    }

    private void updateTileUi() {
        final Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        tile.setLabel(getString(R.string.dolby_title));
        tile.setState(DolbySettingsFragment.readEnabled(this)
                ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(mRouteController.isBlocked()
                ? getString(R.string.dolby_speaker_only_blocked)
                : getResources().getStringArray(R.array.dolby_profile_entries)[
                        DolbySettingsFragment.readProfile(this)]);
        tile.updateTile();
    }
}
