#
# Copyright (C) 2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# The elden board overlay is a complete board description: it already carries
# Lenovo's audio, camera, display, eSE, NFC, Bluetooth and WLAN board nodes.
# merge_dtbs.py would fold the Qualcomm QRD SKU2 techpack overlays, which share
# its board-id, into it and override those nodes, so package the overlay as
# built instead of the merged copy.

MKDTBOIMG := $(HOST_OUT_EXECUTABLES)/mkdtboimg$(HOST_EXECUTABLE_SUFFIX)

$(BOARD_PREBUILT_DTBOIMAGE): $(INSTALLED_DTBIMAGE_TARGET) $(MKDTBOIMG)
	@echo "Building dtbo.img"
	$(hide) mkdir -p $(dir $@)
	$(MKDTBOIMG) create $@ --page_size=$(BOARD_KERNEL_PAGESIZE) $(DTBS_BASE)/sun-elden-overlay.dtbo
