/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.rr.statusbar;

import android.content.Context;
import android.graphics.Insets;
import android.graphics.Point;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;

import com.android.internal.policy.Nx809jStatusBarGeometry;
import com.android.systemui.res.R;

/** NX809J-only status bar layout calculations, shared by shade and keyguard. */
public final class Nx809jStatusBarLayout {
    private Nx809jStatusBarLayout() {}

    public static boolean enabled(Context context) {
        return Nx809jStatusBarGeometry.isPortrait(context);
    }

    public static int extra(Context context, int dp) {
        return Nx809jStatusBarGeometry.offsetPixels(context.getResources(), dp);
    }

    /** The signed adjustment is relative to the stock target or the active mandatory inset. */
    public static int innerPadding(Context context, int safeInset, int offsetPx) {
        final int stock = Nx809jStatusBarGeometry.edgePadding(context.getResources());
        return Math.max(0, Math.max(stock, safeInset) + offsetPx - safeInset);
    }

    /** Padding above centered rows can be signed, but neither end may leave the bar. */
    public static int topPadding(int requestedPx, int barHeight, int safeTop, int rowHeight) {
        final int room = Math.max(0, barHeight - safeTop - rowHeight);
        return Math.max(-room, Math.min(room, requestedPx));
    }

    public static int rowHeight(Context context, boolean twoRows) {
        final int single = context.getResources().getDimensionPixelSize(
                R.dimen.status_bar_icon_container_height);
        return twoRows ? Math.max(single, 2 * context.getResources().getDimensionPixelSize(
                com.android.internal.R.dimen.status_bar_system_icon_size)) : single;
    }

    /**
     * The provider still protects actual cutouts and active privacy indicators. Respect any
     * rounded display corner that intersects the top of the drawable icon row as well.
     */
    public static Insets safeInsets(View view, Insets base, int height, int rowHeight,
            int requestedTop) {
        final WindowInsets window = view.getRootWindowInsets();
        final int fallback = view.getResources().getDimensionPixelSize(
                R.dimen.rounded_corner_content_padding);
        if (window == null) {
            return Insets.of(Math.max(base.left, fallback), base.top,
                    Math.max(base.right, fallback), base.bottom);
        }
        final int topPadding = topPadding(requestedTop, height, base.top, rowHeight);
        final int y = Math.max(0, base.top + (height - base.top - rowHeight + topPadding) / 2);
        final int width = view.getResources().getConfiguration().windowConfiguration
                .getMaxBounds().width();
        final RoundedCorner leftCorner = window.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT);
        final RoundedCorner rightCorner = window.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT);
        final int left = leftCorner == null ? fallback : cornerInset(leftCorner, y, width, false);
        final int right = rightCorner == null ? fallback : cornerInset(rightCorner, y, width, true);
        final DisplayCutout cutout = window.getDisplayCutout();
        final Insets waterfall = cutout == null ? Insets.NONE : cutout.getWaterfallInsets();
        return Insets.of(Math.max(base.left, Math.max(left, waterfall.left)), base.top,
                Math.max(base.right, Math.max(right, waterfall.right)), base.bottom);
    }

    private static int cornerInset(RoundedCorner corner, int y, int width, boolean right) {
        if (corner == null || width <= 0) return 0;
        final Point center = corner.getCenter();
        final int radius = corner.getRadius();
        final int dy = center.y - y;
        if (dy <= 0) return 0;
        final double dx = dy >= radius ? 0
                : Math.sqrt((double) radius * radius - (double) dy * dy);
        final double inset = right ? width - (center.x + dx) : center.x - dx;
        return Math.max(0, (int) Math.ceil(inset));
    }
}
