/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.soundtrigger_middleware;

/** Conservative fallback policy for the explicitly opted-in NX809J Qualcomm DSP. */
final class Nx809jMusicPolicy {
    private static final int MIN_SOFTWARE_INTERVAL_MILLIS = 60_000;

    private Nx809jMusicPolicy() {}

    static boolean isEnabled(String device, boolean qcAcdOverlay) {
        return qcAcdOverlay && ("NX809J".equalsIgnoreCase(device)
                || "canoe".equalsIgnoreCase(device));
    }

    static boolean allowsTrigger(boolean enabled, boolean dsp, boolean interactive) {
        return !enabled || dsp || interactive;
    }

    static int pollInterval(boolean enabled, boolean dsp, int baseMillis) {
        return enabled && !dsp ? Math.max(baseMillis, MIN_SOFTWARE_INTERVAL_MILLIS)
                : baseMillis;
    }

    static int maxHalDeaths(boolean enabled) {
        // Avoid disturbing stock call/capture routing through repeated DSP HAL crashes.
        return enabled ? 1 : 3;
    }
}
