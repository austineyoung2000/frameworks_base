/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.server.vibrator;

import static android.os.VibrationEffect.EFFECT_CLICK;
import static android.os.VibrationEffect.EFFECT_HEAVY_CLICK;
import static android.os.VibrationEffect.EFFECT_TICK;

import android.content.res.Resources;
import android.os.Build;
import android.os.VibratorInfo;
import android.util.SparseBooleanArray;

import com.android.internal.R;

/**
 * NX809J 11.5.9 donor compatibility: the HAL reports predefined effects but its effect_id
 * sysfs endpoint is missing. Let Android use its existing fallback for the effects observed
 * failing, when the caller permits fallback. Do not alter primitives, amplitudes or other IDs.
 */
final class Nx809jHapticsCompat {
    private Nx809jHapticsCompat() {}

    private static boolean isTargetDevice(String device) {
        return "NX809J".equalsIgnoreCase(device) || "canoe".equalsIgnoreCase(device);
    }

    static boolean isEnabled(String device, boolean overlayEnabled) {
        return isTargetDevice(device) && overlayEnabled;
    }

    private static boolean isEnabled() {
        return isTargetDevice(Build.DEVICE)
                && Resources.getSystem().getBoolean(R.bool.config_nx809jTimedHaptics);
    }

    static boolean skipsPrebakedEffect(int effectId) {
        return skipsPrebakedEffect(isEnabled(), effectId);
    }

    static boolean skipsPrebakedEffect(boolean enabled, int effectId) {
        return enabled && (effectId == EFFECT_CLICK || effectId == EFFECT_TICK
                || effectId == EFFECT_HEAVY_CLICK);
    }

    static VibratorInfo filterInfo(VibratorInfo info) {
        return filterInfo(info, isEnabled());
    }

    static VibratorInfo filterInfo(VibratorInfo info, boolean enabled) {
        if (!enabled) {
            return info;
        }
        SparseBooleanArray effects = info.getSupportedEffects();
        if (effects == null) {
            // Preserve unknown support for unrelated effects.
            return info;
        }
        boolean changed = false;
        for (int i = effects.size() - 1; i >= 0; i--) {
            int effectId = effects.keyAt(i);
            if (effects.valueAt(i) && skipsPrebakedEffect(true, effectId)) {
                effects.delete(effectId);
                changed = true;
            }
        }
        if (!changed) {
            return info;
        }
        return new VibratorInfo(info.getId(), info.getCapabilities(), effects,
                info.getSupportedPrimitives(), info.getPrimitiveDelayMax(),
                info.getCompositionSizeMax(), info.getQFactor(),
                info.getFrequencyProfileLegacy(), info.getFrequencyProfile(),
                info.getMaxEnvelopeEffectSize(),
                info.getMinEnvelopeEffectControlPointDurationMillis(),
                info.getMaxEnvelopeEffectControlPointDurationMillis());
    }
}
