/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.lenovo.settings.sound.dolby;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.lenovo.settings.R;

/**
 * Stock-style 20-band graphic equalizer for the Music profile.
 *
 * <p>Band gains are written straight to the DAP engine (±6 dB, matching the stock
 * {@code GeqView} limits) and daxService persists them via the
 * {@code profile_setting_change} broadcast. The screen is disabled while a
 * headset is connected, mirroring stock behavior and its tip text.
 */
public class DolbyGeqFragment extends Fragment {

    private static final String TAG = "DolbyGeq";

    private static final int[] FREQS = {
        47, 141, 234, 328, 469, 656, 844, 1031, 1313, 1688,
        2250, 3000, 3750, 4688, 5813, 7125, 9000, 11250, 13875, 19688,
    };

    private final SeekBar[] mBars = new SeekBar[DolbyEffectControl.GEQ_BANDS];
    private final TextView[] mLabels = new TextView[DolbyEffectControl.GEQ_BANDS];
    private LinearLayout mRows;
    private boolean mHeadset;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        final Context context = requireContext();
        final NestedScrollView scroll = new NestedScrollView(context);
        scroll.setFillViewport(true);
        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pad = (int) (16 * context.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mHeadset = DolbySettingsFragment.isHeadsetConnected(context);

        final TextView tips = new TextView(context);
        tips.setText(R.string.dolby_geq_headset_tips);
        tips.setVisibility(mHeadset ? View.VISIBLE : View.GONE);
        root.addView(tips);

        mRows = new LinearLayout(context);
        mRows.setOrientation(LinearLayout.VERTICAL);
        mRows.setEnabled(!mHeadset);
        mRows.setAlpha(mHeadset ? 0.4f : 1.0f);
        root.addView(mRows);

        for (int i = 0; i < DolbyEffectControl.GEQ_BANDS; i++) {
            mRows.addView(makeRow(context, i));
        }

        final Button reset = new Button(context);
        reset.setText(R.string.dolby_geq_reset);
        reset.setEnabled(!mHeadset);
        reset.setOnClickListener(v -> resetGains());
        root.addView(reset);

        refreshGains();
        return scroll;
    }

    private View makeRow(Context context, int index) {
        final LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final float density = context.getResources().getDisplayMetrics().density;
        row.setPadding(0, (int) (4 * density), 0, (int) (4 * density));

        final TextView freq = new TextView(context);
        freq.setText(formatFreq(FREQS[index]));
        freq.setLayoutParams(new LinearLayout.LayoutParams(
                (int) (72 * density), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(freq);

        final SeekBar bar = new SeekBar(context);
        bar.setMin(DolbyEffectControl.GEQ_GAIN_MIN);
        bar.setMax(DolbyEffectControl.GEQ_GAIN_MAX);
        bar.setEnabled(!mHeadset);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final int idx = index;
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                mLabels[idx].setText(String.valueOf(progress));
                if (fromUser) {
                    pushGains();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        row.addView(bar);
        mBars[index] = bar;

        final TextView label = new TextView(context);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                (int) (48 * density), ViewGroup.LayoutParams.WRAP_CONTENT));
        label.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        row.addView(label);
        mLabels[index] = label;
        return row;
    }

    private static String formatFreq(int hz) {
        return hz >= 1000 ? (hz / 1000) + "K" : String.valueOf(hz);
    }

    private void refreshGains() {
        final int[] gains = DolbyEffectControl.getProfileParam(
                DolbySettingsFragment.PROFILE_MUSIC,
                DolbyEffectControl.PARAM_GEBG, DolbyEffectControl.GEQ_BANDS);
        if (gains == null) {
            Log.w(TAG, "Failed to read GEQ gains");
            return;
        }
        for (int i = 0; i < DolbyEffectControl.GEQ_BANDS; i++) {
            final int g = Math.max(DolbyEffectControl.GEQ_GAIN_MIN,
                    Math.min(DolbyEffectControl.GEQ_GAIN_MAX, gains[i]));
            mBars[i].setProgress(g);
            mLabels[i].setText(String.valueOf(g));
        }
    }

    private void pushGains() {
        final int[] gains = new int[DolbyEffectControl.GEQ_BANDS];
        for (int i = 0; i < gains.length; i++) {
            gains[i] = mBars[i].getProgress();
        }
        final boolean ok = DolbyEffectControl.setProfileParam(
                DolbySettingsFragment.PROFILE_MUSIC,
                DolbyEffectControl.PARAM_GEBG, gains);
        if (!ok) {
            Log.w(TAG, "Failed to write GEQ gains");
        }
    }

    private void resetGains() {
        final int[] zeros = new int[DolbyEffectControl.GEQ_BANDS];
        final boolean ok = DolbyEffectControl.setProfileParam(
                DolbySettingsFragment.PROFILE_MUSIC,
                DolbyEffectControl.PARAM_GEBG, zeros);
        if (ok) {
            refreshGains();
        }
    }
}
