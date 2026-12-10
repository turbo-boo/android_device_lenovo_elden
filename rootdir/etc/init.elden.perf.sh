#!/vendor/bin/sh

cpufreq=/sys/devices/system/cpu/cpufreq
votes=/sys/kernel/msm_performance/parameters/cpu_min_freq

read -r gold_max < "$cpufreq/policy0/cpuinfo_max_freq" || exit 1
read -r prime_max < "$cpufreq/policy6/cpuinfo_max_freq" || exit 1

remaining=30
pinned=0
while [ "$remaining" -gt 0 ]; do
    read -r gold _ _ _ _ _ prime _ < "$votes" || exit 1
    if [ "${gold#0:}" -ge "$gold_max" ] && [ "${prime#6:}" -ge "$prime_max" ]; then
        pinned=$((pinned + 1))
        # Wait out the power HAL's longest launch boost (5 seconds).
        if [ "$pinned" -eq 8 ]; then
            setprop vendor.elden.perf.boot_lock 1
            exit $?
        fi
    else
        pinned=0
    fi
    remaining=$((remaining - 1))
    [ "$remaining" -eq 0 ] || /vendor/bin/sleep 1
done
