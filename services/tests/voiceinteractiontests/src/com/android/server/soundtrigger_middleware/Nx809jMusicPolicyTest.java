/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.soundtrigger_middleware;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class Nx809jMusicPolicyTest {
    @Test
    public void enableOnlyOnNx809jWithOverlay() {
        assertTrue(Nx809jMusicPolicy.isEnabled("NX809J", true));
        assertTrue(Nx809jMusicPolicy.isEnabled("canoe", true));
        assertFalse(Nx809jMusicPolicy.isEnabled("NX809J", false));
        assertFalse(Nx809jMusicPolicy.isEnabled("mustang", true));
        assertFalse(Nx809jMusicPolicy.isEnabled(null, true));
    }

    @Test
    public void noBlindPollingWhileNoninteractive() {
        assertFalse(Nx809jMusicPolicy.allowsTrigger(true, false, false));
        assertTrue(Nx809jMusicPolicy.allowsTrigger(true, false, true));
        assertTrue(Nx809jMusicPolicy.allowsTrigger(true, true, false));
        assertTrue(Nx809jMusicPolicy.allowsTrigger(false, false, false));
    }

    @Test
    public void boundSoftwareFallbackButPreserveDspCadenceAndLongerIntervals() {
        assertEquals(60_000, Nx809jMusicPolicy.pollInterval(true, false, 30_000));
        assertEquals(90_000, Nx809jMusicPolicy.pollInterval(true, false, 90_000));
        assertEquals(30_000, Nx809jMusicPolicy.pollInterval(true, true, 30_000));
        assertEquals(30_000, Nx809jMusicPolicy.pollInterval(false, false, 30_000));
    }

    @Test
    public void avoidRepeatedDspHalDeathOnNx809j() {
        assertEquals(1, Nx809jMusicPolicy.maxHalDeaths(true));
        assertEquals(3, Nx809jMusicPolicy.maxHalDeaths(false));
    }
}
