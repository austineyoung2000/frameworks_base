// SPDX-License-Identifier: Apache-2.0
package com.android.wm.shell.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.hardware.HardwareBuffer;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.animation.AlphaAnimation;
import android.view.animation.LinearInterpolator;
import android.window.ScreenCapture.ScreenCaptureParams;
import android.window.ScreenCaptureInternal;

import com.android.internal.policy.RrAnimationStyle;
import com.android.internal.policy.RrFracture;
import com.android.wm.shell.common.ShellExecutor;

/** A short-lived, masked copy of the foreground layer. The live leash supplies the fade fallback. */
final class RrPixelDissolve extends AlphaAnimation {
    private static final String TAG = "RrPixelDissolve";
    // Wait for the first rendered mask, not a fixed number of frames. Preparation is separate
    // from the selected effect duration and cannot stall the transition indefinitely.
    private static final long MAX_CAPTURE_PREPARE_MS = 240;
    private final boolean mEnter;
    private final int mStyle;
    private final int mAccent;
    private RrFracture mFracture;
    private final Paint mPaint = new Paint();
    private SurfaceControl mOverlay;
    private Surface mSurface;
    private RuntimeShader mMask;
    private boolean mClosed;
    private boolean mFailed;
    private boolean mReportedFirstFrame;
    private RrSurfaceCaptureGate mCaptureGate;

    RrPixelDissolve(boolean enter, int speed, int style, int accent) {
        super(enter ? 0f : 1f, enter ? 1f : 0f);
        mEnter = enter;
        mStyle = style;
        mAccent = accent;
        setInterpolator(new LinearInterpolator());
        setDuration(RrAnimationStyle.duration(RrAnimationStyle.WINDOW_DURATION_MS, speed));
    }

    boolean isEntering() {
        return mEnter;
    }

    void prepare(SurfaceControl leash, SurfaceControl root, Rect crop, Point offset,
            SurfaceControl.Transaction start, SurfaceControl.Transaction finish,
            ValueAnimator animator, ShellExecutor animationExecutor) {
        final int w = crop.width();
        final int h = crop.height();
        if (animator.getDuration() == 0 || crop.isEmpty() || (long) w * h > 5000000L) {
            markFailure("invalid or unsupported capture bounds=" + w + "x" + h
                    + " duration=" + animator.getDuration());
            return;
        }
        Log.i(TAG, "Preparing: style=" + mStyle + " entering=" + mEnter
                + " size=" + w + "x" + h + " duration=" + animator.getDuration());
        mCaptureGate = new RrSurfaceCaptureGate(animationExecutor, MAX_CAPTURE_PREPARE_MS,
                () -> markFailure("capture deadline expired"));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) { release(); }
            @Override public void onAnimationCancel(Animator animation) { release(); }
        });
        try {
            mOverlay = new SurfaceControl.Builder().setName(TAG).setParent(root)
                    .setBufferSize(w, h).setFormat(PixelFormat.RGBA_8888)
                    .setOpaque(false).setHidden(true).build();
            finish.reparent(mOverlay, null);
            start.setRelativeLayer(mOverlay, leash, 1).setPosition(mOverlay, offset.x, offset.y);
            start.setAlpha(leash, mEnter ? 0f : 1f);
            // The leash is assembled by start; capturing before that transaction commits can
            // grab a stale or empty page. Never block the Shell main or animation thread.
            start.addTransactionCommittedListener(animationExecutor, () -> {
                if (mClosed || mFailed) return;
                try {
                    // Never request secure or protected pixels. Only the changing app, never the display.
                    final var args = new ScreenCaptureInternal.LayerCaptureArgs.Builder(leash)
                            .setChildrenOnly(true)
                            .setSourceCrop(crop)
                            .setSecureContentPolicy(ScreenCaptureParams.SECURE_CONTENT_POLICY_THROW_EXCEPTION)
                            .setProtectedContentPolicy(
                                    ScreenCaptureParams.PROTECTED_CONTENT_POLICY_THROW_EXCEPTION)
                            .build();
                    int result = ScreenCaptureInternal.captureLayers(args,
                            new ScreenCaptureInternal.ScreenCaptureListener((shot, status) ->
                                    animationExecutor.execute(() -> receive(shot, status, w, h))));
                    if (result != 0) fail("capture request status=" + result);
                } catch (RuntimeException e) {
                    Log.w(TAG, "Capture failed", e);
                    fail("capture exception");
                }
            });
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot create effect surface", e);
            fail("effect surface preparation failed");
        }
    }

    void startWhenReady(Runnable play) {
        if (mCaptureGate == null) {
            play.run();
        } else {
            mCaptureGate.await(play);
        }
    }

    /** Prevent a callback from starting playback after merge/end/cancel. */
    boolean abortPendingStart() {
        final boolean pending = mCaptureGate != null && mCaptureGate.close();
        if (pending) mFailed = true;
        return pending;
    }

    private void markFailure(String reason) {
        if (mClosed || mFailed) return;
        mFailed = true;
        Log.i(TAG, "Using window fade: style=" + mStyle + " entering=" + mEnter + " " + reason);
    }

    private void fail(String reason) {
        markFailure(reason);
        if (mCaptureGate != null) mCaptureGate.ready();
    }

    private void receive(ScreenCaptureInternal.ScreenshotHardwareBuffer shot, int status,
            int width, int height) {
        if (shot == null || shot.getHardwareBuffer() == null) {
            fail("empty capture status=" + status);
            return;
        }
        try (HardwareBuffer buffer = shot.getHardwareBuffer()) {
            if (mClosed || mFailed) return;
            if (status != 0 || shot.containsSecureLayers() || shot.containsHdrLayers()
                    || buffer.getWidth() != width || buffer.getHeight() != height) {
                fail("capture rejected status=" + status + " secure=" + shot.containsSecureLayers()
                        + " hdr=" + shot.containsHdrLayers() + " size=" + buffer.getWidth()
                        + "x" + buffer.getHeight() + " expected=" + width + "x" + height);
                return;
            }
            Bitmap page = Bitmap.wrapHardwareBuffer(buffer, shot.getColorSpace());
            if (page == null) {
                fail("could not wrap capture");
                return;
            }
            if (mStyle == RrAnimationStyle.FRACTURE) {
                mFracture = new RrFracture(page);
            } else {
                if (mStyle == RrAnimationStyle.TIME_ECHO) {
                    mMask = RrAnimationStyle.timeEchoMask(mAccent);
                } else if (mStyle == RrAnimationStyle.INK_BLEED) {
                    mMask = RrAnimationStyle.inkBleedMask(mAccent);
                } else if (mStyle == RrAnimationStyle.DOMINO) {
                    mMask = RrAnimationStyle.dominoMask(mAccent);
                } else if (mStyle == RrAnimationStyle.PRISM_SHIFT) {
                    mMask = RrAnimationStyle.prismShiftMask(mAccent);
                } else if (mStyle == RrAnimationStyle.GRAVITY_WELL) {
                    mMask = RrAnimationStyle.gravityWellMask(mAccent);
                } else if (mStyle == RrAnimationStyle.LIQUID_PEEL) {
                    mMask = RrAnimationStyle.liquidPeelMask();
                } else {
                    mMask = RrAnimationStyle.pixelMask();
                }
                mMask.setFloatUniform("size", width, height);
                mMask.setInputShader("page", new BitmapShader(page, Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP));
                mPaint.setShader(mMask);
            }
            mSurface = new Surface(mOverlay);
            // Queue an initial buffer while the overlay is hidden, before hiding the live leash.
            drawMask(mEnter ? 0f : 1f);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot prepare mask", e);
            fail("mask preparation failed");
            return;
        }
        Log.i(TAG, "Mask ready: style=" + mStyle + " entering=" + mEnter);
        mCaptureGate.ready();
    }

    /** Called only by the existing Shell animator. Switch surfaces in its frame transaction. */
    float drawFrame(SurfaceControl.Transaction transaction, float visibility) {
        if (mClosed || mOverlay == null || mFailed) return visibility;
        float progress = mEnter ? visibility : 1f - visibility;
        if (progress >= 1f) {
            transaction.hide(mOverlay);
            return visibility;
        }
        if (mSurface == null) {
            // Never switch from a partially played fade to a late screenshot. Normally
            // the readiness gate prevents playback before the initial mask is queued.
            if (progress > 0f) {
                markFailure("capture not ready at playback");
            }
            return visibility;
        }
        try {
            drawMask(visibility);
            transaction.show(mOverlay);
            if (!mReportedFirstFrame && progress > 0f) {
                mReportedFirstFrame = true;
                Log.i(TAG, "Playing mask: style=" + mStyle + " entering=" + mEnter);
            }
            return 0f;
        } catch (RuntimeException e) {
            transaction.hide(mOverlay);
            markFailure("mask drawing failed");
            Log.w(TAG, "Cannot draw mask", e);
            return visibility;
        }
    }

    private void drawMask(float visibility) {
        Canvas canvas = mSurface.lockHardwareCanvas();
        try {
            canvas.drawColor(0, PorterDuff.Mode.CLEAR);
            if (mFracture != null) {
                mFracture.draw(canvas, visibility);
            } else {
                mMask.setFloatUniform("visibility", visibility);
                canvas.drawPaint(mPaint);
            }
        } finally {
            mSurface.unlockCanvasAndPost(canvas);
        }
    }

    private void release() {
        if (mClosed) return;
        mClosed = true;
        if (mCaptureGate != null) mCaptureGate.close();
        if (mSurface != null) mSurface.release();
        if (mOverlay != null) mOverlay.release();
        mPaint.setShader(null);
        mMask = null;
        mFracture = null;
        mSurface = null;
        mOverlay = null;
    }
}
