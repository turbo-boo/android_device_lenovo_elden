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
    'device/lenovo/elden',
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
        # Enable the firmware fallback before the async vendor module load, so
        # early remoteproc firmware requests wait for the partition mounts.
        'vendor/etc/init/hw/init.qti.kernel.rc',
    ): blob_fixup()
        .regex_replace(
            r'\n    write /proc/sys/kernel/firmware_config/force_sysfs_fallback 1\n',
            ''
        )
        .regex_replace(
            r'\n    exec_start gki.modprobe\n',
            '\n    write /proc/sys/kernel/firmware_config/force_sysfs_fallback 1\n'
            '\n    exec_start gki.modprobe\n'
        ),
    (
        # zram (zstd + writeback device) is set up by swapon_all from
        # init.target.rc; the stock script would race it at boot_completed.
        'vendor/bin/init.kernel.post_boot-memory.sh',
    ): blob_fixup()
        .regex_replace(
            r'\n\tconfigure_zram_parameters\n',
            '\n'
        ),
    (
        # libbinder on Android 17 reads its boot tokens through stdio, which
        # these services do after they enter their seccomp sandbox.
        'vendor/etc/seccomp_policy/qesdksec.policy',
        'vendor/etc/seccomp_policy/qsap_qapeservice.policy',
        'vendor/etc/seccomp_policy/qsap_voiceui.policy',
        'vendor/etc/seccomp_policy/syshealthmon.policy',
    ): blob_fixup()
        .add_line_if_missing('lseek: 1'),
    (
        # The tablet has no FM radio, but the stock HAL configuration exposes
        # an attached FM tuner input. Apps that list input devices (Google
        # Recorder) offer it as an external microphone, pick it by default
        # and record silence because the FM capture path never starts.
        'vendor/etc/audio/audio_module_config_primary.xml',
    ): blob_fixup()
        .regex_replace(
            r'        <devicePort tagName="fm_tuner_mic" [^\n]*\n'
            r'[^\n]*\n'
            r'        </devicePort>\n',
            ''
        )
        .regex_replace(r',fm_tuner_mic\b', ''),
    (
        # Lightning App Launch expects the QTI framework (BoostFramework) to
        # report launches with a package name. AOSP has no such framework, so
        # with it on the perf HAL drops the power HAL's nameless launch hint
        # and no launch boost is applied at all. Fall back to the plain launch
        # boost (perfboostsconfig 0x1081 type 1).
        'vendor/etc/perf/perfconfigstore.xml',
    ): blob_fixup()
        .regex_replace(
            r'(<Prop Name="ro\.vendor\.perf\.lal" Value=")true(" Target="sun" />)',
            r'\1false\2'
        ),
    (
        # The perf HAL maps every scroll hint to type 3 (light scroll) on sun
        # because the workload classifier is disabled there, and it looks the
        # config up by the frame rate SurfaceFlinger reports. AOSP
        # SurfaceFlinger never reports one, so the Fps-qualified sun entry
        # never matches and scrolls go unboosted. Add the same resources
        # without an Fps qualifier.
        'vendor/etc/perf/perfboostsconfig.xml',
    ): blob_fixup()
        .regex_replace(
            r'(        <Config\n'
            r'            Id="0x00001080" Type="3" Enable="true" Target=")sun,tuna" Fps="60, 120, 144, 180, 240"'
            r'(\n[^/]*/>\n)',
            r'\g<0>\1sun"\2'
        ),
    (
        # The stock HAL binaries link against the vendor's own libtinyxml2,
        # whose ABI differs from the platform one Soong installs at the same
        # SONAME: libaudioeffecthal.qti.so segfaults inside
        # Factory::loadEffectLibs when that symbol resolves to the platform
        # build. These two are prebuilts, so retarget them explicitly.
        'vendor/bin/hw/audiohalservice.qti',
        'vendor/lib64/hw/libaudioeffecthal.qti.so',
    ): blob_fixup()
        .replace_needed(
            'libtinyxml2.so',
            'libtinyxml2_stock.so'
        ),
    (
        'vendor/lib64/hw/android.hardware.bluetooth.audio_sw.so',
        'vendor/lib64/libqtigefar.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        ),
    (
        'vendor/lib64/btaudio_offload_if.so',
        'vendor/lib64/hw/android.hardware.bluetooth.audio-impl-qti.so',
        'vendor/lib64/hw/android.hardware.bluetooth.audio_sw.so',
        'vendor/lib64/hw/audio.bluetooth_qti.default.so',
        'vendor/lib64/libbluetooth_audio_session_aidl_qti.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.bluetooth.audio-V4-ndk.so',
            'android.hardware.bluetooth.audio-V4-ndk_stock.so'
        )
        .replace_needed(
            'android.hardware.audio.core.sounddose-V2-ndk.so',
            'android.hardware.audio.core.sounddose-V2-ndk_stock.so'
    ),
    (
        'vendor/lib64/libaudioserviceexampleimpl.so',
        'vendor/lib64/libbluetooth_audio_session_qti.so',
        'vendor/lib64/libbluetooth_audio_session_qti_2_1.so',
        'vendor/lib64/hw/android.hardware.bluetooth.audio_sw.so',
        'vendor/lib64/hw/audio.bluetooth_qti.default.so',
    ): blob_fixup()
        .replace_needed(
            'libaudioutils.so',
            'libaudioutils_stock.so'
        ),
    (
        # The genuine stock audio-core/libaudio libs are shipped under a _stock
        # SONAME because Soong also provides same-named modules; every consumer
        # must be retargeted so it loads the genuine frozen ABI it was built for.
        'vendor/lib64/hw/libaudiocorehal.default.so',
        'vendor/lib64/hw/libaudiocorehal.qti.so',
        'vendor/lib64/libaudioplatformconverter.qti.so',
        'vendor/lib64/libaudioserviceexampleimpl.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.audio.core-V2-ndk.so',
            'android.hardware.audio.core-V2-ndk_stock.so'
        ),
    (
        # libaudioserviceexampleimpl.so is the consumer that binds the Bluetooth
        # audio provider. The provider is now built from hardware/lenovo under a
        # SONAME of its own, so point this prebuilt at it instead of at the name
        # Qualcomm's blob used. It also still needs the frozen V4 AIDL library,
        # which is shipped under a _stock SONAME because Soong provides a
        # same-named module.
        #
        # This prebuilt was built against the V4 session library, whose types
        # it passes by value. The platform library now uses V6, which changes
        # their layout, so it uses hardware/lenovo's V5 copy of the session
        # library instead.
        'vendor/lib64/libaudioserviceexampleimpl.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.bluetooth.audio-V4-ndk.so',
            'android.hardware.bluetooth.audio-V4-ndk_stock.so'
        )
        .replace_needed(
            'android.hardware.bluetooth.audio-impl.so',
            'android.hardware.lenovo.bluetooth.audio-impl.so'
        )
        .add_needed(
            'libbluetooth_audio_session_aidl_lenovo.so'
        )
        .remove_needed(
            'libbluetooth_audio_session_aidl.so'
        ),
    (
        'vendor/lib64/hw/libaudiocorehal.default.so',
        'vendor/lib64/hw/libaudiocorehal.qti.so',
    ): blob_fixup()
        .replace_needed(
            'android.media.audio.common.types-V3-ndk.so',
            'android.media.audio.common.types-V3-ndk_stock.so'
        )
        .replace_needed(
            'libaudioutils.so',
            'libaudioutils_stock.so'
        ),
    (
        'vendor/lib64/hw/libaudioeffecthal.qti.so',
    ): blob_fixup()
        .replace_needed(
            'android.media.audio.common.types-V3-ndk.so',
            'android.media.audio.common.types-V3-ndk_stock.so'
        ),
    (
        'vendor/lib64/libqtigefar.so',
        'vendor/lib64/hw/android.hardware.bluetooth.audio_sw.so',
        'vendor/lib64/soundfx/libswgamedapaidl.so',
        'vendor/lib64/libsxrservice.so',
        'vendor/lib64/libqvrservice.so',
        'vendor/lib64/soundfx/libswdapaidl.so',
        'vendor/lib64/soundfx/libquasar.so',
    ): blob_fixup()
        .replace_needed(
            'android.media.audio.common.types-V3-ndk.so',
            'android.media.audio.common.types-V3-ndk_stock.so'
        ),
    (
        'vendor/lib64/libqtigefar.so',
    ): blob_fixup()
        # Vestigial DT_NEEDEDs: this blob imports no symbol from either library,
        # so dropping the edges only keeps both versions of the audio AIDL
        # interfaces out of one module's graph, which Soong rejects.
        .remove_needed(
            'android.hardware.audio.core-V2-ndk_stock.so'
        )
        .remove_needed(
            'android.media.audio.common.types-V3-ndk_stock.so'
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
        )
        # Vestigial DT_NEEDED: the blob imports no symbol from this library
        # (`nm -D --defined-only` ∩ `nm -D --undefined-only` is empty). Dropping
        # it keeps types-V2 out of this module's dependency graph, which is
        # required because the genuine audio-core-V2 shim legitimately pulls in
        # types-V3 (same as stock), and Soong rejects two versions of one
        # aidl_interface per module.
        .remove_needed(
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
        'vendor/bin/poweropt-service',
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
