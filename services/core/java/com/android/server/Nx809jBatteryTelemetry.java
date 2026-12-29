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
    // Signed battery-side arithmetic, not adapter power or a calibrated pack reading.
    static final long UNKNOWN_SIGNED_POWER = Long.MIN_VALUE;
    private final long liveBatteryUw;
    private final int liveBatteryUv;
    private final int liveBatteryUa;
    private final int capacityRetentionBasisPoints;

    // For dumpsys only. Keep the inputs with their sample, even on a live cache hit.
    private final int rawUsbUv;
    private final int rawUsbUa;
    private final UsbReason usbReason;
    private final int cachedBatteryMv;
    private final int cachedBatteryUa;
    private final long halAtMs;
    private final long sampleAtMs;

    private enum UsbReason {
        NOT_SAMPLED, READ_ERROR, INVALID_VOLTAGE, HIGH_VOLTAGE_LOW_CURRENT,
        INVALID_CURRENT, BELOW_BATTERY_PROXY, OK
    }

    private Nx809jBatteryTelemetry(boolean wired, int usbUv, int usbUa,
            int batteryMv, int batteryUa, int oemType, int soh, long halAtMs, long sampleAtMs,
            int liveBatteryUv, int liveBatteryUa, int fullUah, int designUah,
            boolean liveRead) {
        this.halAtMs = halAtMs;
        this.sampleAtMs = sampleAtMs;
        cachedBatteryMv = batteryMv;
        cachedBatteryUa = batteryUa;
        rawUsbUv = wired && usbUv != Integer.MIN_VALUE ? usbUv : UNKNOWN;
        rawUsbUa = wired && usbUa != Integer.MIN_VALUE ? usbUa : UNKNOWN;
        this.oemType = wired && oemType >= 0 ? oemType : UNKNOWN;
        sohRaw = soh > 0 && soh <= 10_000 ? soh : UNKNOWN;

        // Do not trust the prebuilt kernel's power_now or assume a 2S multiplier.
        // The live reads are independent (not atomic); keep the HAL callback for diagnosis only.
        this.liveBatteryUv = liveBatteryUv == Integer.MIN_VALUE ? UNKNOWN : liveBatteryUv;
        this.liveBatteryUa = liveBatteryUa;
        liveBatteryUw = signedBatteryPowerUw(liveBatteryUv, liveBatteryUa);
        capacityRetentionBasisPoints = retentionBasisPoints(fullUah, designUah);
        // For live USB validation, only compare against a freshly read, valid
        // battery pair. A stale HAL current must never reject a new adapter sample.
        // Broadcasts keep the existing cached proxy when fresh.
        final long age = ageMs(sampleAtMs, halAtMs);
        final long cachedProxyUw = batteryMv > 0 && batteryUa > 0
                && (sampleAtMs == UNKNOWN || (age >= 0 && age <= 5000))
                ? (long) batteryMv * batteryUa / 1_000L : UNKNOWN;
        batteryProxyUw = liveRead && liveBatteryUw != UNKNOWN_SIGNED_POWER
                ? (liveBatteryUw > 0 ? liveBatteryUw : UNKNOWN) : cachedProxyUw;
        long candidate = (long) usbUv * usbUa / 1_000_000L;
        if (!wired) {
            usbReason = UsbReason.NOT_SAMPLED;
        } else if (usbUv == Integer.MIN_VALUE || usbUa == Integer.MIN_VALUE) {
            usbReason = UsbReason.READ_ERROR;
        } else if (usbUv < 3_000_000 || usbUv > 30_000_000) {
            usbReason = UsbReason.INVALID_VOLTAGE;
        } else if (usbUv >= 16_000_000 && usbUa >= 0 && usbUa <= 3_000) {
            // Observed 0–3 mA at 16–18 V during fast charging. Reject this pattern
            // even when the asynchronous HAL sample provides no useful cross-check.
            usbReason = UsbReason.HIGH_VOLTAGE_LOW_CURRENT;
        } else if (usbUa <= 0 || usbUa > 10_000_000) {
            usbReason = UsbReason.INVALID_CURRENT;
        } else if (batteryProxyUw >= 1_000_000 && candidate < batteryProxyUw / 2) {
            usbReason = UsbReason.BELOW_BATTERY_PROXY;
        } else {
            usbReason = UsbReason.OK;
        }
        boolean valid = usbReason == UsbReason.OK;
        this.usbUv = valid ? usbUv : UNKNOWN;
        this.usbUa = valid ? usbUa : UNKNOWN;
        usbUw = valid ? candidate : UNKNOWN;
    }

    static Nx809jBatteryTelemetry unknown() {
        return sample(false, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN);
    }

    static Nx809jBatteryTelemetry sample(boolean wired, int usbUv, int usbUa,
            int batteryMv, int batteryUa, int oemType, int soh) {
        return sample(wired, usbUv, usbUa, batteryMv, batteryUa, oemType, soh, UNKNOWN, UNKNOWN);
    }

    static Nx809jBatteryTelemetry sample(boolean wired, int usbUv, int usbUa,
            int batteryMv, int batteryUa, int oemType, int soh, long halAtMs, long sampleAtMs) {
        return new Nx809jBatteryTelemetry(wired, usbUv, usbUa, batteryMv, batteryUa,
                oemType, soh, halAtMs, sampleAtMs,
                Integer.MIN_VALUE, Integer.MIN_VALUE, UNKNOWN, UNKNOWN, false);
    }

    static Nx809jBatteryTelemetry live(boolean wired, int usbUv, int usbUa,
            int cachedBatteryMv, int cachedBatteryUa, int oemType, int soh,
            long halAtMs, long sampleAtMs, int batteryUv, int batteryUa,
            int fullUah, int designUah) {
        return new Nx809jBatteryTelemetry(wired, usbUv, usbUa, cachedBatteryMv,
                cachedBatteryUa, oemType, soh, halAtMs, sampleAtMs,
                batteryUv, batteryUa, fullUah, designUah, true);
    }

    static long signedBatteryPowerUw(int uv, int ua) {
        // Reject absent sentinels and implausible inputs, not valid negative current.
        if (uv < 2_000_000 || uv > 10_000_000 || ua < -30_000_000 || ua > 30_000_000) {
            return UNKNOWN_SIGNED_POWER;
        }
        return (long) uv * ua / 1_000_000L;
    }

    static int retentionBasisPoints(int fullUah, int designUah) {
        // Capacity retention is a distinct estimate, never an OEM SOH replacement.
        if (fullUah <= 0 || designUah <= 0) return UNKNOWN;
        long result = (long) fullUah * 10_000L / designUah;
        return result <= Integer.MAX_VALUE ? (int) result : UNKNOWN;
    }

    long packedUsbSample() {
        return usbUw > 0 ? ((long) usbUv << 32) | (usbUa & 0xffffffffL) : -1;
    }

    static boolean validHealthPercent(long value) {
        return value >= 1 && value <= 100;
    }

    private static long ageMs(long nowMs, long atMs) {
        return atMs >= 0 && nowMs >= atMs ? nowMs - atMs : UNKNOWN;
    }

    // Both ages are relative to dump time. HAL callback receipt and USB reads are
    // asynchronous; neither timestamp describes a synchronized hardware measurement.
    String describe(long nowMs) {
        return toString() + " halAgeMs=" + ageMs(nowMs, halAtMs)
                + " sampleAgeMs=" + ageMs(nowMs, sampleAtMs);
    }

    @Override
    public String toString() {
        return "usbUv=" + usbUv + " usbUa=" + usbUa + " usbUw=" + usbUw
                + " batteryProxyUw=" + batteryProxyUw + " oemTypeRaw=" + oemType
                + " sohRaw=" + sohRaw + " rawUsbUv=" + rawUsbUv + " rawUsbUa=" + rawUsbUa
                + " usbReason=" + usbReason + " cachedBatteryMv=" + cachedBatteryMv
                + " cachedBatteryUa=" + cachedBatteryUa
                + " liveBatteryUv=" + liveBatteryUv
                + " liveBatteryUa=" + (liveBatteryUa == Integer.MIN_VALUE ? "unknown" : liveBatteryUa)
                + " liveBatterySignedUw=" + (liveBatteryUw == UNKNOWN_SIGNED_POWER ? "unknown" : liveBatteryUw)
                + " capacityRetentionBp=" + capacityRetentionBasisPoints;
    }
}
