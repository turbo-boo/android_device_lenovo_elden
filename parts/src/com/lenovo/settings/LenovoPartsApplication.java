/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.lenovo.settings;

import android.app.Application;
import com.lenovo.settings.sound.dolby.DolbyRouteController;

public class LenovoPartsApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DolbyRouteController.get(this);
    }
}
