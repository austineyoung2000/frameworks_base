// SPDX-License-Identifier: Apache-2.0
package com.android.internal.policy;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.Base64;
import android.widget.ImageView;

import com.android.internal.os.BackgroundThread;

/** Optional artwork over the existing button's image plane. @hide */
public class RrNavButton extends ImageView {
    private static final String[] KEYS = {
            "rr_nav_art_back", "rr_nav_art_home", "rr_nav_art_recents"};
    private int mSlot = -1;
    private boolean mSystemUi;
    private boolean mUseStock;
    private int mGeneration;
    private ContentObserver mObserver;
    private BroadcastReceiver mSwitch;
    private Art mArt;
    private int mFallbackTint = 0xffffffff;

    public RrNavButton(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public final void setArtworkSlot(int slot, boolean systemUi) {
        if (slot == mSlot && systemUi == mSystemUi) return;
        stopWatching();
        mSlot = slot;
        mSystemUi = systemUi;
        if (isAttachedToWindow()) watch();
    }

    public final void useOriginalArtwork(boolean original) {
        if (mUseStock == original) return;
        mUseStock = original;
        invalidate();
    }

    protected final void setArtworkTint(int color) {
        if (mFallbackTint == color) return;
        mFallbackTint = color;
        if (mArt != null) invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        watch();
    }

    @Override protected void onDetachedFromWindow() {
        stopWatching();
        super.onDetachedFromWindow();
    }

    private void watch() {
        if (mSlot < 0 || mSlot >= KEYS.length || mObserver != null) return;
        Context context = getContext();
        Handler main = new Handler(Looper.getMainLooper());
        ContentObserver observer = new ContentObserver(main) {
            @Override public void onChange(boolean self) {
                if (mObserver == this) reload();
            }
        };
        try {
            context.getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(KEYS[mSlot]), false, observer,
                    mSystemUi ? UserHandle.USER_ALL : context.getUserId());
            mObserver = observer;
            if (mSystemUi) {
                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override public void onReceive(Context c, Intent i) {
                        if (mSwitch != this) return;
                        mArt = null;
                        invalidate();
                        reload();
                    }
                };
                context.registerReceiverAsUser(receiver, UserHandle.ALL,
                        new IntentFilter(Intent.ACTION_USER_SWITCHED), null, main);
                mSwitch = receiver;
            }
            reload();
        } catch (SecurityException e) {
            stopWatching();
        }
    }

    private void stopWatching() {
        mGeneration++;
        if (mObserver != null) getContext().getContentResolver().unregisterContentObserver(mObserver);
        if (mSwitch != null) getContext().unregisterReceiver(mSwitch);
        mObserver = null;
        mSwitch = null;
        if (mArt != null) {
            mArt = null;
            invalidate();
        }
    }

    private void reload() {
        int generation = ++mGeneration;
        String key = KEYS[mSlot];
        boolean systemUi = mSystemUi;
        Context context = getContext();
        BackgroundThread.getHandler().post(() -> {
            Art art = null;
            try {
                int user = systemUi ? ActivityManager.getCurrentUser() : context.getUserId();
                art = Art.decode(Settings.Secure.getStringForUser(context.getContentResolver(),
                        key, user));
            } catch (RuntimeException ignored) {
                // Invalid data or an inaccessible profile keeps the original drawable.
            }
            Art result = art;
            context.getMainExecutor().execute(() -> {
                if (mGeneration != generation || mObserver == null) return;
                mArt = result;
                invalidate();
            });
        });
    }

    @Override protected void onDraw(Canvas canvas) {
        if (mArt == null || mUseStock || getDrawable() == null) {
            super.onDraw(canvas);
            return;
        }
        ColorStateList colors = getImageTintList();
        int tint = colors == null ? mFallbackTint
                : colors.getColorForState(getDrawableState(), colors.getDefaultColor());
        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        int h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) {
            super.onDraw(canvas);
            return;
        }
        mArt.draw(canvas, getPaddingLeft() + w * .5f, getPaddingTop() + h * .5f, w, h, tint);
    }

    /** Bounded per-user thumbnail. No file access or bitmap decoding during drawing. */
    public static final class Art {
        public final Bitmap bitmap;
        public int percent;
        public boolean originalColors;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF mBounds = new RectF();
        private int mTint;
        private boolean mTinted;

        public Art(Bitmap image, int size, boolean original) {
            bitmap = image;
            percent = size;
            originalColors = original;
        }

        public static String key(int slot) {
            return KEYS[slot];
        }

        public static Art decode(String value) {
            if (value == null || value.length() > 16384) return null;
            try {
                String[] parts = value.split(":", 3);
                if (parts.length != 3 || !("0".equals(parts[1]) || "1".equals(parts[1]))) return null;
                int size = Integer.parseInt(parts[0]);
                if (size < 40 || size > 95) return null;
                byte[] data = Base64.decode(parts[2], Base64.NO_WRAP);
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                if (!"image/png".equals(opts.outMimeType) || opts.outWidth < 1 || opts.outWidth > 160
                        || opts.outHeight < 1 || opts.outHeight > 160) return null;
                Bitmap image = BitmapFactory.decodeByteArray(data, 0, data.length);
                return image == null ? null : new Art(image, size, "1".equals(parts[1]));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        public void draw(Canvas canvas, float x, float y, float width, float height, int tint) {
            float scale = Math.min(width / bitmap.getWidth(), height / bitmap.getHeight())
                    * percent / 100f;
            float dx = bitmap.getWidth() * scale * .5f;
            float dy = bitmap.getHeight() * scale * .5f;
            mBounds.set(x - dx, y - dy, x + dx, y + dy);
            if (originalColors && mTinted) {
                mPaint.setColorFilter(null);
                mTinted = false;
            } else if (!originalColors && (!mTinted || tint != mTint)) {
                mPaint.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
                mTint = tint;
                mTinted = true;
            }
            canvas.drawBitmap(bitmap, null, mBounds, mPaint);
        }
    }
}
