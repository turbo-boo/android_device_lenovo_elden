#!/usr/bin/env -S PYTHONPATH=../../../tools/extract-utils python3
#
# SPDX-FileCopyrightText: 2024 The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

import extract_utils.tools
from extract_utils.fixups_blob import (
    blob_fixup,
    blob_fixups_user_type,
)
from extract_utils.fixups_lib import (
    lib_fixup_remove,
    lib_fixups,
    lib_fixups_user_type,
)
from extract_utils.main import (
    ExtractUtils,
    ExtractUtilsModule,
)

namespace_imports = [
    'hardware/qcom-caf/wlan',
    'hardware/qcom-caf/wlan/qcwcn',
    'hardware/qcom-caf/sm8750',
    "vendor/qcom/opensource/commonsys/display",
    "vendor/qcom/opensource/commonsys-intf/display",
    "vendor/qcom/opensource/dataservices",
]

lib_fixups: lib_fixups_user_type = {
    **lib_fixups,
    'android.hardware.security.sharedsecret-V2-ndk': lib_fixup_remove,
}

blob_fixups: blob_fixups_user_type = {
    (
        'vendor/etc/init/hw/init.qcom.rc',
    ): blob_fixup()
        .regex_replace(
            r'\nservice qti-testscripts /system/bin/sh /product/etc/init\.qcom\.testscripts\.sh\n'
            r'    class late_start\n'
            r'    user root\n'
            r'    disabled\n'
            r'    oneshot\n'
            r'    seclabel u:r:qti-testscripts:s0\n',
            '\n'
        )
        .regex_replace(
            r'    start qti-testscripts\n',
            ''
        ),
    (
        'vendor/lib64/libaudioserviceexampleimpl.so',
    ): blob_fixup()
        .replace_needed(
            'libaudioutils.so',
            'libaudioutils_stock.so'
        )
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/hw/android.hardware.bluetooth.audio_sw.so',
        'vendor/lib64/hw/libaudiocorehal.default.so',
        'vendor/lib64/hw/libaudiocorehal.qti.so',
        'vendor/lib64/libaudioplatformconverter.qti.so',
        'vendor/lib64/libqtigefar.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/android.hardware.audio.common-V2-ndk.so',
        'vendor/lib64/android.hardware.audio.core.sounddose-V1-ndk.so',
        'vendor/lib64/android.media.soundtrigger.types-V1-ndk.so',
        'vendor/lib64/hw/libsoundtriggerhal.qti.so',
    ): blob_fixup()
        .replace_needed(
            'android.media.audio.common.types-V2-ndk.so',
            'android.media.audio.common.types-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/libwfdmmsrc_proprietary.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        )
        .replace_needed(
            'android.media.audio.common.types-V2-ndk.so',
            'android.media.audio.common.types-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/libqvrservice.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        )
        .replace_needed(
            'android.hardware.graphics.allocator-V1-ndk.so',
            'android.hardware.graphics.allocator-V1-ndk_stock.so'
        ),
    (
        'vendor/lib64/libsxrservice.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        )
        .replace_needed(
            'android.hardware.common-V2-ndk_platform.so',
            'android.hardware.common-V2-ndk_platform_stock.so'
        ),
    (
        'vendor/lib64/camera/components/com.qti.node.dewarp.so',
        'vendor/lib64/hw/com.qti.chi.override.so',
        'vendor/lib64/libcamximageformatutils.so',
        'vendor/lib64/libchifeature2.so',
        'vendor/lib64/vendor.qti.hardware.camera.offlinecamera-service-impl.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.allocator-V1-ndk.so',
            'android.hardware.graphics.allocator-V1-ndk_stock.so'
        ),
    (
        'vendor/lib64/vendor.qti.hardware.display.composer3-V1-ndk.so',
        'vendor/lib64/vendor.qti.hardware.display.composer3-V3-ndk.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.composer3-V3-ndk.so',
            'android.hardware.graphics.composer3-V3-ndk_stock.so'
        ),
    (
        'vendor/lib64/android.hardware.camera.device-V2-ndk.so',
        'vendor/lib64/android.hardware.graphics.allocator-V2-ndk.so',
        'vendor/lib64/android.hardware.graphics.composer3-V2-ndk.so',
        'vendor/lib64/libgralloctypes.so',
        'vendor/lib64/libui.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.common-V5-ndk.so',
            'android.hardware.graphics.common-V5-ndk_stock.so'
        ),
    (
        'vendor/lib64/android.hardware.graphics.composer3-V3-ndk_stock.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.common-V5-ndk.so',
            'android.hardware.graphics.common-V5-ndk_stock.so'
        ),
    (
        'vendor/lib64/libqcodec2_core.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.common-V5-ndk.so',
            'android.hardware.graphics.common-V5-ndk_stock.so'
        ),
    (
        'vendor/bin/hw/android.hardware.identity-service-qti',
        'vendor/lib64/libqtiidentitycredential.so',
        'vendor/lib64/libspukeymintprovision.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.security.keymint-V2-ndk.so',
            'android.hardware.security.keymint-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/libVoiceSdk.so',
        'vendor/lib64/libcapiv2uvvendor.so',
        'vendor/lib64/liblistensoundmodel2vendor.so',
    ): blob_fixup()
        .replace_needed(
            'libtensorflowlite_c.so',
            'libtensorflowlite_c_stock.so'
        ),
    (
        'vendor/bin/hw/audiohalservice.qti',
        'vendor/bin/poweropt-service',
        'vendor/lib64/hw/libaudioeffecthal.qti.so',
        'vendor/lib64/libaodoptfeature.so',
        'vendor/lib64/libapengine.so',
        'vendor/lib64/libcamerapoweroptfeature.so',
        'vendor/lib64/libcamxcoreutils.so',
        'vendor/lib64/libcamxods.so',
        'vendor/lib64/libgamepoweroptfeature.so',
        'vendor/lib64/liblearningmodule.so',
        'vendor/lib64/liboffscreenpoweroptfeature.so',
        'vendor/lib64/libpowercallback.so',
        'vendor/lib64/libpowercore.so',
        'vendor/lib64/libpsmoptfeature.so',
        'vendor/lib64/libsdmclient.so',
        'vendor/lib64/libstandbyfeature.so',
        'vendor/lib64/libvideooptfeature.so',
        'vendor/lib64/soundfx/libquasar.so',
    ): blob_fixup()
        .replace_needed(
            'libtinyxml2.so',
            'libtinyxml2_stock.so'
        ),
    (
        'vendor/bin/hw/vendor.qti.hardware.display.composer-service',
    ): blob_fixup()
        .replace_needed(
            'libtinyxml2.so',
            'libtinyxml2_stock.so'
        )
        .replace_needed(
            'android.hardware.graphics.composer3-V3-ndk.so',
            'android.hardware.graphics.composer3-V3-ndk_stock.so'
        ),
    (
        'vendor/lib64/libarcsoft_video_superportrait.so',
    ): blob_fixup()
        .clear_symbol_version('AHardwareBuffer_allocate')
        .clear_symbol_version('AHardwareBuffer_describe')
        .clear_symbol_version('AHardwareBuffer_lockPlanes')
        .clear_symbol_version('AHardwareBuffer_release')
        .clear_symbol_version('AHardwareBuffer_unlock'),
    (
        'vendor/lib64/c2.dolby.hevc.sec.dec.so',
        'vendor/lib64/c2.dolby.hevc.dec.so',
    ): blob_fixup()
        .add_needed('libcodec2_shim.so'),
    (
        'vendor/lib64/vendor.qti.hardware.vibratorOL.impl.so',
    ): blob_fixup()
        # Lenovo's compose() sleeps for the total primitive duration before it
        # submits the effect. Skip only that pre-delay while retaining the
        # vendor dual-motor and calibration implementation.
        .sig_replace(
            '97 07 00 71 E6 00 00 54 FC 00 00 34 00 7D 80 52',
            '09 00 00 14'
        )
        # Both motor paths report a hard-coded 100 ms through the same output.
        # Keep playing the backup motor, but normalize the result only once
        # after both effect streams have been submitted.
        .sig_replace(
            '61 02 11 32 E0 03 15 AA 02 00 80 12 E3 03 14 AA',
            '61 02 11 32 E0 03 15 AA 02 00 80 12 E3 03 1F AA'
        )
        # play() reports 100 ms for every uploaded FF_PERIODIC primitive even
        # though getPrimitiveDuration() advertises primitive + 50 ms. Return
        # that same advertised duration so composition pacing matches the
        # waveform duration instead of stretching every primitive to 100 ms.
        .sig_replace(
            '40 01 00 34 C1 FF FF B0 21 D8 2C 91 C2 FF FF B0 42 84 32 91',
            '1F 20 03 D5 68 CA 00 11 14 01 00 B4 88 02 00 F9 06 00 00 14'
        ),
}  # fmt: skip

module = ExtractUtilsModule(
    'elden',
    'lenovo',
    blob_fixups=blob_fixups,
    lib_fixups=lib_fixups,
    namespace_imports=namespace_imports,
    check_elf=True,
)

if __name__ == '__main__':
    utils = ExtractUtils.device(module)
    utils.run()
