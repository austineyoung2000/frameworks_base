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
import static android.os.VibrationEffect.EFFECT_DOUBLE_CLICK;
import static android.os.VibrationEffect.Composition.PRIMITIVE_CLICK;
import static android.os.Vibrator.VIBRATION_EFFECT_SUPPORT_NO;
import static android.os.Vibrator.VIBRATION_EFFECT_SUPPORT_YES;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.hardware.vibrator.IVibrator;
import android.os.VibratorInfo;

import org.junit.Test;

public class Nx809jHapticsCompatTest {
    @Test
    public void gate_requiresDeviceAndOverlay() {
        assertTrue(Nx809jHapticsCompat.isEnabled("NX809J", true));
        assertTrue(Nx809jHapticsCompat.isEnabled("canoe", true));
        assertFalse(Nx809jHapticsCompat.isEnabled("NX809J", false));
        assertFalse(Nx809jHapticsCompat.isEnabled("mustang", true));
        assertFalse(Nx809jHapticsCompat.isEnabled(null, true));
    }

    @Test
    public void skipsOnlyObservedFailingEffectIds() {
        assertTrue(Nx809jHapticsCompat.skipsPrebakedEffect(true, EFFECT_CLICK));
        assertTrue(Nx809jHapticsCompat.skipsPrebakedEffect(true, EFFECT_TICK));
        assertTrue(Nx809jHapticsCompat.skipsPrebakedEffect(true, EFFECT_HEAVY_CLICK));
        assertFalse(Nx809jHapticsCompat.skipsPrebakedEffect(true, EFFECT_DOUBLE_CLICK));
        assertFalse(Nx809jHapticsCompat.skipsPrebakedEffect(false, EFFECT_CLICK));
    }

    @Test
    public void filter_preservesAllOtherVibratorInformation() {
        VibratorInfo original = new VibratorInfo.Builder(3)
                .setCapabilities(IVibrator.CAP_COMPOSE_EFFECTS | IVibrator.CAP_AMPLITUDE_CONTROL)
                .setSupportedEffects(EFFECT_CLICK, EFFECT_TICK, EFFECT_HEAVY_CLICK,
                        EFFECT_DOUBLE_CLICK)
                .setSupportedPrimitive(PRIMITIVE_CLICK, 18)
                .setPrimitiveDelayMax(50)
                .setCompositionSizeMax(10)
                .setQFactor(2f)
                .build();
        VibratorInfo filtered = Nx809jHapticsCompat.filterInfo(original, true);
        assertEquals(VIBRATION_EFFECT_SUPPORT_NO, filtered.isEffectSupported(EFFECT_CLICK));
        assertEquals(VIBRATION_EFFECT_SUPPORT_NO, filtered.isEffectSupported(EFFECT_TICK));
        assertEquals(VIBRATION_EFFECT_SUPPORT_NO, filtered.isEffectSupported(EFFECT_HEAVY_CLICK));
        assertEquals(VIBRATION_EFFECT_SUPPORT_YES, filtered.isEffectSupported(EFFECT_DOUBLE_CLICK));
        assertEquals(VIBRATION_EFFECT_SUPPORT_YES, original.isEffectSupported(EFFECT_CLICK));
        assertEquals(original.getId(), filtered.getId());
        assertEquals(original.getCapabilities(), filtered.getCapabilities());
        assertEquals(18, filtered.getPrimitiveDuration(PRIMITIVE_CLICK));
        assertEquals(original.getPrimitiveDelayMax(), filtered.getPrimitiveDelayMax());
        assertEquals(original.getCompositionSizeMax(), filtered.getCompositionSizeMax());
        assertEquals(original.getQFactor(), filtered.getQFactor(), 0f);
        assertEquals(original.getFrequencyProfileLegacy(), filtered.getFrequencyProfileLegacy());
        assertEquals(original.getFrequencyProfile(), filtered.getFrequencyProfile());
        assertEquals(original.getMaxEnvelopeEffectSize(), filtered.getMaxEnvelopeEffectSize());
        assertEquals(original.getMinEnvelopeEffectControlPointDurationMillis(),
                filtered.getMinEnvelopeEffectControlPointDurationMillis());
        assertEquals(original.getMaxEnvelopeEffectControlPointDurationMillis(),
                filtered.getMaxEnvelopeEffectControlPointDurationMillis());
        assertSame(original, Nx809jHapticsCompat.filterInfo(original, false));
    }

    @Test
    public void filter_unknownAndUnaffectedSupportRemainsUnchanged() {
        VibratorInfo unknown = new VibratorInfo.Builder(0).build();
        VibratorInfo other = new VibratorInfo.Builder(0)
                .setSupportedEffects(EFFECT_DOUBLE_CLICK).build();
        assertSame(unknown, Nx809jHapticsCompat.filterInfo(unknown, true));
        assertSame(other, Nx809jHapticsCompat.filterInfo(other, true));
    }
}
