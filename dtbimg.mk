#
# Copyright (C) 2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# The kernel platform dist ships the sun base DTBs, the SoC techpack DTBOs and
# the elden board overlay side by side, and its dtb.img only concatenates the
# bare bases. Merge the techpacks into the bases (and the board overlay) with
# merge_dtbs.py, as the stock dtb.img does. dtbo.img keeps the board overlay as
# built, so it is taken from the dist unchanged.

ELDEN_BOARD_DTBO := sun-elden-overlay.dtbo
ELDEN_DTBS_BASE := $(DTB_OUT)/base
ELDEN_DTBS_TECHPACK := $(DTB_OUT)/techpack
ELDEN_DTBS_OUT := $(DTB_OUT)/out

ELDEN_MERGE_DTBS_TOOLS := \
    $(HOST_OUT_EXECUTABLES)/fdtget \
    $(HOST_OUT_EXECUTABLES)/fdtput \
    $(HOST_OUT_EXECUTABLES)/fdtoverlay \
    $(HOST_OUT_EXECUTABLES)/fdtoverlaymerge \
    $(HOST_OUT_EXECUTABLES)/ufdt_apply_overlay

$(INSTALLED_DTBIMAGE_TARGET): $(TARGET_PREBUILT_INT_KERNEL) $(ELDEN_MERGE_DTBS_TOOLS)
	@echo "Building dtb.img"
	$(hide) rm -rf $(ELDEN_DTBS_BASE) $(ELDEN_DTBS_TECHPACK) $(ELDEN_DTBS_OUT)
	$(hide) mkdir -p $(ELDEN_DTBS_BASE) $(ELDEN_DTBS_TECHPACK) $(ELDEN_DTBS_OUT)
	$(hide) cp $(KERNEL_OUT)/*.dtb $(KERNEL_OUT)/$(ELDEN_BOARD_DTBO) $(ELDEN_DTBS_BASE)/
	$(hide) find $(KERNEL_OUT) -maxdepth 1 -type f -name "*.dtbo" ! -name "$(ELDEN_BOARD_DTBO)" -exec cp -t $(ELDEN_DTBS_TECHPACK) {} +
	PATH=$(abspath $(HOST_OUT_EXECUTABLES)):$${PATH} python3 $(BUILD_TOP)/vendor/lineage/build/tools/merge_dtbs.py --base $(ELDEN_DTBS_BASE) --techpack $(ELDEN_DTBS_TECHPACK) --out $(ELDEN_DTBS_OUT)
	$(hide) cat `find $(ELDEN_DTBS_OUT) -type f -name "*.dtb" | sort` > $@
