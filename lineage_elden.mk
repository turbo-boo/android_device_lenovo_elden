#
# Copyright (C) 2024 The Android Open Source Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit from products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base.mk)

# The device ships Lenovo's Dolby audio processing, which the settings app
# already exposes (see parts/), so Lineage's AudioFX would be a second sound
# enhancement UI. Its per-session effects are also the one bundled thing that
# can take A2DP off offload: enabling a non-offloadable effect on an offloaded
# track invalidates it and drops playback to the software path. Must be set
# before the Lineage config is inherited, which is where the app is added.
TARGET_EXCLUDES_AUDIOFX := true

# Ship adb_root and su in non-user builds so Developer options offers
# "Rooted debugging". The Lineage config checks this when it is inherited.
WITH_SU := true

# Inherit some common Lineage stuff.
$(call inherit-product, vendor/lineage/config/common_full_tablet_wifionly.mk)

# Inherit from elden device.
$(call inherit-product, device/lenovo/elden/device.mk)

## Device identifier
PRODUCT_DEVICE := elden
PRODUCT_NAME := lineage_elden
PRODUCT_BRAND := Lenovo
PRODUCT_MODEL := TB322FC
PRODUCT_MANUFACTURER := LENOVO

PRODUCT_PACKAGES += \
    CarrierConfig \
    EmergencyInfo \
    EldenFrameworkOverlay \
    EldenLineageSDKOverlay \
    EldenSettingsOverlay \
    EldenSystemUIOverlay

PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc=$(call normalize-path-list, "Lenovo TB322FC_PRC TB322FC 16 BQ2A.250610.001-BP2A.250605.031.A3 ZUXOS_1.5.10.259_260611_PRC user $(BUILD_VERSION_TAGS)")

BUILD_FINGERPRINT = Lenovo/TB322FC_PRC/TB322FC:16/BQ2A.250610.001-BP2A.250605.031.A3/ZUXOS_1.5.10.259_260611_PRC:user/$(BUILD_VERSION_TAGS)

# GMS
PRODUCT_GMS_CLIENTID_BASE := android-lenovo
