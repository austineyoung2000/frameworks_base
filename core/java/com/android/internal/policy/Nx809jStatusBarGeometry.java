/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.policy;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.view.Display;
import android.view.Surface;

import com.android.internal.R;

/**
 * Stock NX809J portrait geometry in native panel coordinates.
 * @hide
 */
public final class Nx809jStatusBarGeometry {
    private static final int NATIVE_WIDTH = 1216;
    private static final int NATIVE_HEIGHT = 2688;
    private static final int HIGH_WIDTH = 1064;
    private static final int HIGH_HEIGHT = 2352;
    private static final int STOCK_HEIGHT_PX = 107;
    private static final float STOCK_EDGE_DP = 11f;
    private static final float STOCK_DENSITY = 520f / 160f;
    private static final float CAMERA_CENTER_Y_PX = 70f;
    private static final float CAMERA_MASK_RADIUS_PX = 42f;

    private Nx809jStatusBarGeometry() {}

    public static boolean isDevice(Context context) {
        return context.getDisplayId() == Display.DEFAULT_DISPLAY
                && context.getResources().getBoolean(R.bool.config_nx809jStockStatusBar);
    }

    public static float scale(Resources res) {
        if (!res.getBoolean(R.bool.config_nx809jStockStatusBar)) return 0f;
        final Rect bounds = res.getConfiguration().windowConfiguration.getMaxBounds();
        final int width = Math.min(bounds.width(), bounds.height());
        final int height = Math.max(bounds.width(), bounds.height());
        if (width == NATIVE_WIDTH && height == NATIVE_HEIGHT) return 1f;
        if (width == HIGH_WIDTH && height == HIGH_HEIGHT) return 0.875f;
        return 0f;
    }

    public static boolean isPortrait(Context context) {
        if (!isDevice(context) || scale(context.getResources()) == 0f
                || context.getResources().getConfiguration().orientation
                        != Configuration.ORIENTATION_PORTRAIT
                || context.getDisplay() == null) return false;
        final int rotation = context.getDisplay().getRotation();
        return rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180;
    }

    /** Returns zero for unknown configurations, leaving the legacy resource path in control. */
    public static int height(Resources res) {
        return Math.round(STOCK_HEIGHT_PX * scale(res));
    }

    public static int edgePadding(Resources res) {
        return Math.round(STOCK_EDGE_DP * STOCK_DENSITY * scale(res));
    }

    public static int offsetPixels(Resources res, int dp) {
        return Math.round(Math.max(-30, Math.min(30, dp)) * STOCK_DENSITY * scale(res));
    }

    /**
     * The UDC is not a display cutout. Use audited stock mask coordinates only for the default
     * upright NX809J panel, never fabricate a framework DisplayCutout.
     */
    public static boolean cameraBounds(Context context, android.graphics.RectF out) {
        if (!isPortrait(context) || context.getDisplay().getRotation() != Surface.ROTATION_0) {
            return false;
        }
        final float scale = scale(context.getResources());
        final float cx = NATIVE_WIDTH * scale / 2f;
        final float cy = CAMERA_CENTER_Y_PX * scale;
        final float radius = CAMERA_MASK_RADIUS_PX * scale;
        out.set(cx - radius, cy - radius, cx + radius, cy + radius);
        return true;
    }
}
