/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.policy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNotSame;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.view.animation.Animation;
import android.view.animation.Transformation;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RrAnimationStyleTest {
    @Test
    public void windowDirectionUsesIndependentKeys() {
        assertEquals("rr_animation_window", RrAnimationStyle.windowKey(true));
        assertEquals("rr_animation_window_exit", RrAnimationStyle.windowKey(false));
    }

    @Test
    public void destructiveWindowEffectsUseOutgoingPage() {
        for (int style = RrAnimationStyle.DEFAULT; style <= RrAnimationStyle.MAX_STYLE; style++) {
            assertEquals(style == RrAnimationStyle.FRACTURE
                            || style == RrAnimationStyle.PIXEL_DISSOLVE,
                    RrAnimationStyle.destroysOutgoingWindow(style));
        }
    }

    @Test
    public void durationIsBounded() {
        assertEquals(800L, RrAnimationStyle.duration(RrAnimationStyle.WINDOW_DURATION_MS, 0));
        assertEquals(400L, RrAnimationStyle.duration(RrAnimationStyle.WINDOW_DURATION_MS, 100));
        assertEquals(267L, RrAnimationStyle.duration(RrAnimationStyle.WINDOW_DURATION_MS, 999));
        assertTrue(RrAnimationStyle.duration(160, 50) <= 333);
        assertTrue(RrAnimationStyle.duration(120, 50) <= 250);
    }

    @Test
    public void surfaceEffectsAreAvailableInBothDirectionsButNotForPowerButtons() {
        String[] keys = {RrAnimationStyle.WINDOW, RrAnimationStyle.WINDOW_EXIT,
                RrAnimationStyle.TOAST_IN,
                RrAnimationStyle.TOAST_OUT, RrAnimationStyle.POWER_IN, RrAnimationStyle.POWER_OUT};
        for (int style = RrAnimationStyle.PIXEL_DISSOLVE;
                style <= RrAnimationStyle.MAX_STYLE; style++) {
            for (String key : keys) {
                assertEquals(style, RrAnimationStyle.validatedStyle(key, style));
            }
            assertEquals(RrAnimationStyle.DEFAULT,
                    RrAnimationStyle.validatedStyle(RrAnimationStyle.POWER_ACTION, style));
        }
        assertEquals(RrAnimationStyle.DEFAULT,
                RrAnimationStyle.validatedStyle(RrAnimationStyle.TOAST_IN, RrAnimationStyle.FLIP));
        assertEquals(RrAnimationStyle.DEFAULT,
                RrAnimationStyle.validatedStyle(RrAnimationStyle.POWER_OUT, Integer.MAX_VALUE));
    }

    @Test
    public void signatureMasksBindAndRecycleThroughUpstreamCache() {
        Bitmap src = Bitmap.createBitmap(8, 16, Bitmap.Config.ARGB_8888);
        Shader page = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        for (int style = RrAnimationStyle.PULSE_COLLAPSE;
                style <= RrAnimationStyle.MAX_STYLE; style++) {
            assertTrue(RrAnimationStyle.isSignatureStyle(style));
            assertTrue(RrAnimationStyle.usesAccent(style));
            RuntimeShader first = RrAnimationStyle.obtainMask(style, 0xff336699);
            RuntimeShader concurrent = RrAnimationStyle.obtainMask(style, 0xff339966);
            assertNotSame(first, concurrent);
            first.setInputShader("page", page);
            first.setFloatUniform("size", 8f, 16f);
            first.setFloatUniform("visibility", .5f);
            RrAnimationStyle.recycleMask(style, concurrent);
            RrAnimationStyle.recycleMask(style, first);
            RuntimeShader reused = RrAnimationStyle.obtainMask(style, 0xff993366);
            assertSame(first, reused);
            RrAnimationStyle.recycleMask(style, reused);
        }
        assertFalse(RrAnimationStyle.isSurfaceStyle(RrAnimationStyle.MAX_STYLE + 1));
        assertFalse(RrAnimationStyle.isSignatureStyle(RrAnimationStyle.TIME_ECHO));
    }

    @Test
    public void allWindowStylesFinishAtExpectedAlpha() {
        for (int style = RrAnimationStyle.ROTATION; style <= RrAnimationStyle.BOUNCE; style++) {
            for (boolean enter : new boolean[] {true, false}) {
                Animation animation = RrAnimationStyle.windowAnimation(style, enter, 100);
                animation.initialize(1080, 1920, 1080, 1920);
                animation.setStartTime(1000);
                Transformation transformation = new Transformation();
                animation.getTransformation(1000, transformation);
                assertEquals(enter ? 0f : 1f, transformation.getAlpha(), 0.001f);
                animation.getTransformation(1400, transformation);
                assertEquals(enter ? 1f : 0f, transformation.getAlpha(), 0.001f);
                assertEquals(400L, animation.computeDurationHint());
            }
        }
    }
}
