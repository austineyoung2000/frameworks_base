/*
 * Copyright (C) 2026 The ResurrectedRemix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.server.pm;

import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Slog;

import com.android.internal.os.BackgroundThread;
import com.android.server.rr.QuickSwitchService;

import java.util.Iterator;

/** Reconcile the actual HOME role with RR's effective home once on a fresh install. */
final class RrFirstBootHome extends ContentObserver implements Runnable {
    private static final String TAG = "RrFirstBootHome";
    private static final int USER = UserHandle.USER_SYSTEM;
    private static final long CHECK_MS = 30_000;
    private static final int MAX_CHECKS = 60;

    private final PackageManagerService mPm;
    private final Context mContext;
    private final Handler mWorker;
    private boolean mObserving;
    private int mChecks;
    private ComponentName mCandidate;

    static void start(PackageManagerService pm) {
        // No OTA, ordinary reboot, headless system user or work profile.
        if (!pm.isFirstBoot() || UserManager.isHeadlessSystemUserMode()) return;
        Handler worker = BackgroundThread.getHandler();
        worker.post(new RrFirstBootHome(pm, worker));
    }

    private RrFirstBootHome(PackageManagerService pm, Handler worker) {
        super(worker);
        mWorker = worker;
        mPm = pm;
        mContext = pm.mContext;
    }

    @Override
    public void onChange(boolean selfChange) {
        if (mObserving) run();
    }

    @Override
    public void run() {
        try {
            if (mChecks == 0) {
                // Register before reading to avoid missing setup completion.
                if (!mObserving) {
                    mContext.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(
                            Settings.Secure.USER_SETUP_COMPLETE), false, this, USER);
                    mObserving = true;
                }
                if (Settings.Secure.getIntForUser(mContext.getContentResolver(),
                        Settings.Secure.USER_SETUP_COMPLETE, 0, USER) != 1) return;
                mObserving = false;
                mContext.getContentResolver().unregisterContentObserver(this);
            }
            if (++mChecks > MAX_CHECKS) {
                Slog.i(TAG, "Setup did not settle; leaving HOME unchanged");
                return;
            }
            if (!ready()) {
                retry();
                return;
            }
            RoleManager roles = mContext.getSystemService(RoleManager.class);
            if (!unassigned(roles)) return;

            ComponentName candidate = findCandidate();
            if (candidate == null) {
                retry();
                return;
            }
            // Require the same decision on consecutive passes. A restored preference
            // arriving between passes takes precedence over QuickSwitch.
            if (!candidate.equals(mCandidate)) {
                mCandidate = candidate;
                mWorker.postDelayed(this, CHECK_MS);
                return;
            }
            if (!ready() || !candidate.equals(findCandidate())) {
                retry();
                return;
            }
            if (!unassigned(roles)) return;
            // One request only. RoleController validates eligibility. Never pin the
            // preferred activity or enforce the selection again after this request.
            roles.addRoleHolderAsUser(RoleManager.ROLE_HOME, candidate.getPackageName(),
                    0, UserHandle.SYSTEM,
                    mContext.getMainExecutor(), ok ->
                            Slog.i(TAG, "Initial HOME assignment succeeded=" + ok));
        } catch (RuntimeException e) {
            Slog.w(TAG, "Cannot establish initial HOME; leaving selection alone", e);
        }
    }

    private void retry() {
        mCandidate = null;
        mWorker.postDelayed(this, CHECK_MS);
    }

    private boolean ready() {
        if (!SystemProperties.getBoolean("sys.boot_completed", false)
                || !mContext.getSystemService(UserManager.class).isUserUnlocked(UserHandle.SYSTEM)
                || Settings.Global.getInt(mContext.getContentResolver(),
                        Settings.Global.DEVICE_PROVISIONED, 0) != 1
                || Settings.Secure.getIntForUser(mContext.getContentResolver(),
                        Settings.Secure.USER_SETUP_COMPLETE, 0, USER) != 1) return false;
        for (PackageInstaller.SessionInfo session :
                mContext.getPackageManager().getPackageInstaller().getAllSessions()) {
            if (session.getInstallReason() == PackageManager.INSTALL_REASON_DEVICE_RESTORE) {
                return false;
            }
        }
        return true;
    }

    private static boolean unassigned(RoleManager roles) {
        return roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)
                && roles.isRoleFallbackEnabled(RoleManager.ROLE_HOME)
                && roles.getRoleHoldersAsUser(RoleManager.ROLE_HOME, UserHandle.SYSTEM).isEmpty();
    }

    private static boolean home(WatchedIntentFilter filter) {
        return filter.hasAction(Intent.ACTION_MAIN) && filter.hasCategory(Intent.CATEGORY_HOME);
    }

    private ComponentName findCandidate() {
        // Read the saved filters directly. Resolving HOME would substitute QuickSwitch
        // and can hide a saved preference whose APK hasn't been restored yet.
        ComponentName saved = null;
        synchronized (mPm.mLock) {
            PersistentPreferredIntentResolver policy =
                    mPm.mSettings.getPersistentPreferredActivities(USER);
            if (policy != null) {
                Iterator<PersistentPreferredActivity> it = policy.filterIterator();
                while (it.hasNext()) {
                    if (home(it.next())) return null;
                }
            }
            PreferredIntentResolver prefs = mPm.mSettings.getPreferredActivities(USER);
            if (prefs != null) {
                Iterator<PreferredActivity> it = prefs.filterIterator();
                while (it.hasNext()) {
                    PreferredActivity pref = it.next();
                    if (!home(pref) || !pref.mPref.mAlways) continue;
                    ComponentName component = pref.mPref.mComponent;
                    if (component == null || (saved != null && !saved.equals(component))) {
                        return null;
                    }
                    saved = component;
                }
            }
        }
        String selected = QuickSwitchService.getSelectedLauncherPackage();
        if (selected == null) return null;
        String pkg = saved != null ? saved.getPackageName() : selected;
        if (pkg.equals(mPm.mSetupWizardPackage)
                || "com.android.settings".equals(pkg)) return null;
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(pkg);
        for (ResolveInfo ri : mContext.getPackageManager().queryIntentActivitiesAsUser(
                intent, PackageManager.MATCH_DEFAULT_ONLY, USER)) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || !ai.exported || !pkg.equals(ai.packageName)
                    || (ai.applicationInfo.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) continue;
            if (saved != null ? saved.equals(ai.getComponentName())
                    : ai.applicationInfo.isSystemApp()) {
                return ai.getComponentName();
            }
        }
        return null;
    }
}
