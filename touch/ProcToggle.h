/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <aidl/vendor/lineage/touch/BnGloveMode.h>
#include <aidl/vendor/lineage/touch/BnHighTouchPollingRate.h>

namespace aidl::vendor::lineage::touch {

class GloveMode final : public BnGloveMode {
  public:
    ndk::ScopedAStatus getEnabled(bool* enabled) override;
    ndk::ScopedAStatus setEnabled(bool enabled) override;
};

class HighTouchPollingRate final : public BnHighTouchPollingRate {
  public:
    ndk::ScopedAStatus getEnabled(bool* enabled) override;
    ndk::ScopedAStatus setEnabled(bool enabled) override;
};

}  // namespace aidl::vendor::lineage::touch
