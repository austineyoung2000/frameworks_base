/*
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.server;

/** NX809J-only, read-only interpretation of existing battery telemetry. */
final class Nx809jBatteryTelemetry {
    static final int UNKNOWN = -1;
    final long usbUw;
    final int usbUv;
    final int usbUa;
    final long batteryProxyUw;
    final int oemType;
    final int sohRaw;

    private Nx809jBatteryTelemetry(int usbUv, int usbUa, long usbUw,
            long batteryProxyUw, int oemType, int sohRaw) {
        this.usbUv = usbUv;
        this.usbUa = usbUa;
        this.usbUw = usbUw;
        this.batteryProxyUw = batteryProxyUw;
        this.oemType = oemType;
        this.sohRaw = sohRaw;
    }

    static Nx809jBatteryTelemetry unknown() {
        return new Nx809jBatteryTelemetry(UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN);
    }

    // The stock POWER_SUPPLY_POWER_NOW overflows on observed samples. Never use it.
    // mV * µA / 1,000 yields µW; µV * µA / 1,000,000 yields µW.
    // Use long before multiplying. Do not assume cell/pack or current scaling.
    static Nx809jBatteryTelemetry sample(boolean wired, int usbUv, int usbUa,
            int batteryMv, int batteryUa, int oemType, int soh) {
        long batteryProxy = batteryMv > 0 && batteryUa > 0
                ? (long) batteryMv * batteryUa / 1_000L : UNKNOWN;
        long usbPower = UNKNOWN;
        // Conservative sanity bounds for this device's observed USB-PD profiles.
        if (wired && usbUv >= 3_000_000 && usbUv <= 30_000_000
                && usbUa > 0 && usbUa <= 10_000_000) {
            long candidate = (long) usbUv * usbUa / 1_000_000L;
            // Observed 0 / 3mA input while battery charged at ~17W. Reject implausible
            // estimates, allowing generous headroom for unsynchronized samples.
            if (batteryProxy < 1_000_000 || candidate >= batteryProxy / 2) {
                usbPower = candidate > 0 ? candidate : UNKNOWN;
            }
        }
        return new Nx809jBatteryTelemetry(usbPower > 0 ? usbUv : UNKNOWN,
                usbPower > 0 ? usbUa : UNKNOWN, usbPower, batteryProxy,
                wired && oemType >= 0 ? oemType : UNKNOWN,
                soh > 0 && soh <= 10_000 ? soh : UNKNOWN);
    }

    long packedUsbSample() {
        return usbUw > 0 ? ((long) usbUv << 32) | (usbUa & 0xffffffffL) : -1;
    }

    static boolean validHealthPercent(long value) {
        return value >= 1 && value <= 100;
    }

    @Override
    public String toString() {
        return "usbUv=" + usbUv + " usbUa=" + usbUa + " usbUw=" + usbUw
                + " batteryProxyUw=" + batteryProxyUw + " oemTypeRaw=" + oemType
                + " sohRaw=" + sohRaw;
    }
}
