/*
 * Copyright (C) 2026 Resurrected RemixOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.server.display;

import android.content.Context;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Slog;
import android.view.Display;
import android.view.IWindowManager;
import android.view.WindowManagerGlobal;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Objects;

/**
 * NX809J only, instantiated by DisplayManagerService after the product resource gate.
 * The Settings process owns the preview, never the watchdog. This class never persists
 * the low mode. Its journal is durable before the actual mode request is sent.
 *
 * Lock ordering: the guard lock may acquire DMS's lock through Host. No DMS code may
 * enter the guard while holding mSyncRoot. WindowManager calls run without mSyncRoot.
 */
final class Nx809jResolutionGuard {
    private static final String TAG = "Nx809jResolutionGuard";
    static final int NATIVE_WIDTH = 1216;
    static final int NATIVE_HEIGHT = 2688;
    static final int LOW_WIDTH = 1064;
    static final int LOW_HEIGHT = 2352;
    static final long TIMEOUT_MS = 45_000;
    private static final long RESTORE_MS = 12_000;
    private static final long SAMPLE_MS = 250;
    private static final int JOURNAL_VERSION = 1;

    interface Host {
        int currentUser();
        boolean isReady();
        Display.Mode activeMode();
        Display.Mode findMode(int width, int height, float refreshRate);
        boolean applyTemporary(Display.Mode mode);
    }

    private final Context mContext;
    private final Host mHost;
    private final Handler mWatchdog;
    private final AtomicFile mJournal;
    private final SecureRandom mRandom = new SecureRandom();

    private Snapshot mSnapshot;
    private IBinder mOwner;
    private IBinder.DeathRecipient mDeath;
    private int mOwnerUid = -1;
    private long mToken;
    private long mDeadline;
    private long mRestoreDeadline;
    private boolean mConfirmed;
    private boolean mRestoring;
    private boolean mBlocked;
    private boolean mRebootRequested;
    private boolean mBootRecoveryComplete;
    private String mReason;
    private int mNativeSamples;

    Nx809jResolutionGuard(Context context, Host host) {
        mContext = context;
        mHost = host;
        mJournal = new AtomicFile(new File(Environment.getDataSystemDirectory(),
                "nx809j-resolution-trial.bin"));
        HandlerThread thread = new HandlerThread("Nx809jResolutionWatchdog");
        thread.start();
        mWatchdog = new Handler(thread.getLooper());
    }

    static boolean enabled(Context context) {
        return "NX809J".equalsIgnoreCase(android.os.Build.DEVICE)
                && context.getResources().getBoolean(
                        com.android.internal.R.bool.config_nx809jGuardedResolution);
    }

    static boolean isLow(Display.Mode mode) {
        return mode != null && mode.getPhysicalWidth() == LOW_WIDTH
                && mode.getPhysicalHeight() == LOW_HEIGHT;
    }

    static boolean isNative(Display.Mode mode) {
        return mode != null && mode.getPhysicalWidth() == NATIVE_WIDTH
                && mode.getPhysicalHeight() == NATIVE_HEIGHT;
    }

    /** Native default is also enforced by DMS before this late recovery runs. */
    void recoverAfterBoot() {
        mWatchdog.post(() -> {
            synchronized (this) {
                if (mBootRecoveryComplete) return;
                try {
                    if (mJournal.exists()) {
                        mSnapshot = readJournal();
                        mRebootRequested = mSnapshot.recoveryRequested;
                        // An interrupted session must restore the saved native density.
                        beginRestoreLocked("interrupted boot/session", false);
                    } else {
                        mBootRecoveryComplete = true;
                    }
                } catch (IOException | RuntimeException e) {
                    mBlocked = true;
                    Slog.e(TAG, "Unreadable resolution journal; trials disabled", e);
                    // DMS enforces native even when the journal is corrupt. Do not loop.
                }
            }
        });
    }

    synchronized long begin(IBinder owner, int uid) {
        if (owner == null || mBlocked || !mBootRecoveryComplete || !mHost.isReady()
                || mSnapshot != null || mRestoring) return 0;
        Display.Mode nativeMode = mHost.activeMode();
        if (!isNative(nativeMode)) return 0;
        Display.Mode target = mHost.findMode(LOW_WIDTH, LOW_HEIGHT, nativeMode.getRefreshRate());
        if (target == null) return 0;
        Snapshot snapshot;
        try {
            int user = mHost.currentUser();
            if (android.os.UserHandle.getUserId(uid) != user) return 0;
            String density = density(user);
            if (!density.isEmpty() && !density.matches("[0-9]{1,5}")) return 0;
            snapshot = new Snapshot(user, nativeMode.getRefreshRate(), density, false);
            writeJournal(snapshot);
        } catch (IOException | RuntimeException e) {
            Slog.e(TAG, "Cannot persist native recovery state", e);
            return 0;
        }
        mSnapshot = snapshot;
        mToken = newToken();
        long token = mToken;
        mOwner = owner;
        mOwnerUid = uid;
        mDeadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        mConfirmed = false;
        mDeath = () -> mWatchdog.post(() -> ownerDied(token));
        try {
            owner.linkToDeath(mDeath, 0);
        } catch (RemoteException e) {
            beginRestoreLocked("Settings already dead", false);
            return 0;
        }
        // Arrange the independent deadline BEFORE sending the hardware request.
        mWatchdog.postDelayed(() -> checkTrial(token), SAMPLE_MS);
        try {
            if (!mHost.applyTemporary(target)) {
                beginRestoreLocked("resolution request rejected", false);
                return 0;
            }
        } catch (RuntimeException e) {
            Slog.e(TAG, "Temporary resolution request failed", e);
            beginRestoreLocked("resolution request failed", false);
            return 0;
        }
        Slog.i(TAG, "Started guarded preview at " + target.getRefreshRate());
        return token;
    }

    /** -1 means stale, ended, or unavailable. Positive values are authoritative. */
    synchronized long remaining(long token, int uid) {
        if (!ownsPending(token, uid)) return -1;
        long left = mDeadline - SystemClock.elapsedRealtime();
        return Math.max(0, left);
    }

    synchronized boolean confirm(long token, int uid) {
        if (!ownsPending(token, uid) || SystemClock.elapsedRealtime() >= mDeadline
                || mHost.currentUser() != mSnapshot.userId || !isLow(mHost.activeMode())) {
            return false;
        }
        mConfirmed = true;
        unlinkOwner();
        // Deliberately retain journal until native is restored; never write low to PDS.
        Slog.i(TAG, "Explicitly confirmed low mode for this boot session");
        return true;
    }

    synchronized boolean revert(long token, int uid) {
        if (!ownsPending(token, uid)) return false;
        beginRestoreLocked("explicit Revert", false);
        return true;
    }

    synchronized boolean nativeResolution() {
        if (!mBootRecoveryComplete || mRestoring) return false;
        if (mSnapshot != null) {
            beginRestoreLocked("selected Max resolution", false);
            return true;
        }
        return isNative(mHost.activeMode());
    }

    void userChanged() {
        // Called before DMS acquires its lock for the new user.
        synchronized (this) {
            if (mSnapshot != null && !mRestoring) beginRestoreLocked("user switched", false);
        }
    }

    private synchronized void ownerDied(long token) {
        if (mSnapshot != null && mToken == token && !mConfirmed && !mRestoring) {
            beginRestoreLocked("Settings process died", false);
        }
    }

    private synchronized void checkTrial(long token) {
        if (mSnapshot == null || mToken != token || mConfirmed || mRestoring) return;
        if (mHost.currentUser() != mSnapshot.userId) {
            beginRestoreLocked("user changed during preview", false);
        } else if (SystemClock.elapsedRealtime() >= mDeadline) {
            // Timeout returns to native, blocks further trials until boot and requests
            // one reboot even if the mode recovered: the user never confirmed visibility.
            beginRestoreLocked("preview timed out", true);
        } else {
            mWatchdog.postDelayed(() -> checkTrial(token), SAMPLE_MS);
        }
    }

    private void beginRestoreLocked(String reason, boolean rebootOnSuccess) {
        if (mRestoring || mSnapshot == null) return;
        mRestoring = true;
        mReason = reason;
        mConfirmed = false;
        unlinkOwner();
        mNativeSamples = 0;
        mRestoreDeadline = SystemClock.elapsedRealtime() + RESTORE_MS;
        mWatchdog.post(() -> restoreStep(rebootOnSuccess));
    }

    private synchronized void restoreStep(boolean rebootOnSuccess) {
        if (!mRestoring || mSnapshot == null) return;
        boolean restored = false;
        try {
            Display.Mode active = mHost.activeMode();
            // Preserve refresh rate when returning to native, falling back to the
            // exact saved native mode if the low-mode rate is not available.
            float rate = active == null ? mSnapshot.rate : active.getRefreshRate();
            Display.Mode target = mHost.findMode(NATIVE_WIDTH, NATIVE_HEIGHT, rate);
            if (target == null) {
                target = mHost.findMode(NATIVE_WIDTH, NATIVE_HEIGHT, mSnapshot.rate);
            }
            // Repeat a native request until the physical active mode is actually native.
            boolean accepted = target != null && mHost.applyTemporary(target);
            if (accepted && isNative(mHost.activeMode())) {
                mNativeSamples++;
            } else {
                mNativeSamples = 0;
            }
            restored = mNativeSamples >= 3 && restoreDensity(mSnapshot);
        } catch (RuntimeException e) {
            Slog.w(TAG, "Native restoration not yet verified", e);
        }
        if (restored) {
            if (rebootOnSuccess) {
                requestRecoveryRebootLocked();
            } else {
                mJournal.delete();
                mSnapshot = null;
                mToken = 0;
                mRestoring = false;
                mRebootRequested = false;
                mBootRecoveryComplete = true;
                Slog.i(TAG, "Native mode and density restored: " + mReason);
            }
        } else if (SystemClock.elapsedRealtime() >= mRestoreDeadline) {
            requestRecoveryRebootLocked();
        } else {
            mWatchdog.postDelayed(() -> restoreStep(rebootOnSuccess), SAMPLE_MS);
        }
    }

    private void requestRecoveryRebootLocked() {
        mBlocked = true;
        mRestoring = false;
        if (mRebootRequested) {
            Slog.e(TAG, "Recovery reboot already used; guarded resolution blocked");
            return;
        }
        try {
            Snapshot next = new Snapshot(mSnapshot.userId, mSnapshot.rate,
                    mSnapshot.density, true);
            writeJournal(next);
            mSnapshot = next;
            mRebootRequested = true;
        } catch (IOException | RuntimeException e) {
            Slog.e(TAG, "Cannot durably latch recovery reboot; refusing reboot", e);
            return;
        }
        Slog.e(TAG, "One-shot native recovery reboot: " + mReason);
        try {
            mContext.getSystemService(PowerManager.class).reboot("nx809j-resolution");
        } catch (RuntimeException e) {
            Slog.e(TAG, "Recovery reboot request failed", e);
        }
    }

    private boolean ownsPending(long token, int uid) {
        return token != 0 && token == mToken && uid == mOwnerUid && mSnapshot != null
                && !mConfirmed && !mRestoring && !mBlocked;
    }

    private long newToken() {
        long token;
        do { token = mRandom.nextLong() & Long.MAX_VALUE; } while (token == 0);
        return token;
    }

    private void unlinkOwner() {
        if (mOwner != null && mDeath != null) {
            try { mOwner.unlinkToDeath(mDeath, 0); }
            catch (java.util.NoSuchElementException ignored) { }
        }
        mOwner = null;
        mDeath = null;
        mOwnerUid = -1;
    }

    private String density(int user) {
        String value = Settings.Secure.getStringForUser(mContext.getContentResolver(),
                Settings.Secure.DISPLAY_DENSITY_FORCED, user);
        return value == null || value.isEmpty() ? "" : value;
    }

    private boolean restoreDensity(Snapshot snapshot) {
        if (Objects.equals(density(snapshot.userId), snapshot.density)) return true;
        IWindowManager wm = WindowManagerGlobal.getWindowManagerService();
        if (wm == null) return false;
        try {
            if (snapshot.density.isEmpty()) {
                wm.clearForcedDisplayDensityForUser(Display.DEFAULT_DISPLAY, snapshot.userId);
            } else {
                wm.setForcedDisplayDensityForUser(Display.DEFAULT_DISPLAY,
                        Integer.parseInt(snapshot.density), snapshot.userId);
            }
        } catch (RemoteException | RuntimeException e) {
            Slog.w(TAG, "Could not restore forced density", e);
            return false;
        }
        return Objects.equals(density(snapshot.userId), snapshot.density);
    }

    private void writeJournal(Snapshot snapshot) throws IOException {
        FileOutputStream file = mJournal.startWrite();
        try {
            DataOutputStream out = new DataOutputStream(file);
            out.writeInt(JOURNAL_VERSION);
            out.writeInt(snapshot.userId);
            out.writeFloat(snapshot.rate);
            out.writeUTF(snapshot.density);
            out.writeBoolean(snapshot.recoveryRequested);
            out.flush();
            mJournal.finishWrite(file);
        } catch (IOException | RuntimeException e) {
            mJournal.failWrite(file);
            throw e;
        }
        Snapshot check = readJournal();
        if (check.userId != snapshot.userId || check.rate != snapshot.rate
                || !check.density.equals(snapshot.density)
                || check.recoveryRequested != snapshot.recoveryRequested) {
            throw new IOException("Journal verification failed");
        }
    }

    private Snapshot readJournal() throws IOException {
        try (DataInputStream in = new DataInputStream(mJournal.openRead())) {
            if (in.readInt() != JOURNAL_VERSION) throw new IOException("Unknown journal");
            int user = in.readInt();
            float rate = in.readFloat();
            String density = in.readUTF();
            boolean reboot = in.readBoolean();
            if (user < 0 || !Float.isFinite(rate) || rate <= 0
                    || (!density.isEmpty() && !density.matches("[0-9]{1,5}"))
                    || in.read() != -1) throw new IOException("Invalid journal");
            return new Snapshot(user, rate, density, reboot);
        }
    }

    private static final class Snapshot {
        final int userId;
        final float rate;
        final String density;
        final boolean recoveryRequested;
        Snapshot(int userId, float rate, String density, boolean recoveryRequested) {
            this.userId = userId;
            this.rate = rate;
            this.density = density;
            this.recoveryRequested = recoveryRequested;
        }
    }
}
