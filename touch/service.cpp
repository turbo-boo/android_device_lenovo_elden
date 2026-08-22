/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "vendor.lineage.touch-service.elden"

#include "ProcToggle.h"

#include <android-base/logging.h>
#include <android/binder_manager.h>
#include <android/binder_process.h>

using aidl::vendor::lineage::touch::GloveMode;
using aidl::vendor::lineage::touch::HighTouchPollingRate;

template <typename Service>
void registerService(const std::shared_ptr<Service>& service) {
    const std::string instance = std::string(Service::descriptor) + "/default";
    const binder_status_t status =
            AServiceManager_addService(service->asBinder().get(), instance.c_str());
    CHECK_EQ(status, STATUS_OK) << "Failed to add service " << instance << " " << status;
}

int main() {
    ABinderProcess_setThreadPoolMaxThreadCount(0);

    registerService(ndk::SharedRefBase::make<GloveMode>());
    registerService(ndk::SharedRefBase::make<HighTouchPollingRate>());

    ABinderProcess_joinThreadPool();
    return EXIT_FAILURE;
}
