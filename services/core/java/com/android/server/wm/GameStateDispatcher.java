/*
 * Copyright (C) 2025-2026 AxionOS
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
package com.android.server.wm;

import android.app.ActivityManager;
import android.app.IActivityManager;
import android.app.GameManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.os.RemoteException;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;

import com.android.server.LocalServices;
import com.android.server.pm.UserManagerInternal;

class GameStateDispatcher {
    private static final String TAG = "GameStateDispatcher";
    private static final String GAME_SPACE_PACKAGE = "io.chaldeaprjkt.gamespace";
    private static final String GAME_SPACE_SESSION_SERVICE =
            "io.chaldeaprjkt.gamespace.gamebar.SessionService";
    private static final ComponentName GAME_SPACE_SESSION_COMPONENT =
            new ComponentName(GAME_SPACE_PACKAGE, GAME_SPACE_SESSION_SERVICE);
    private static final String ACTION_GAME_START = "game_start";
    private static final String EXTRA_PACKAGE_NAME = "package_name";
    private static final String KEY_GAMING_MODE_ACTIVE = "ax_gaming_mode_active";
    private static final String KEY_GAME_REFRESH_ACTIVE = "rr_game_refresh_active";

    private final Context mContext;
    private final IActivityManager mActivityManager;

    private static final boolean NX809J = "NX809J".equalsIgnoreCase(Build.DEVICE)
            || "canoe".equalsIgnoreCase(Build.DEVICE);
    private final Handler mRmHandler = new Handler(Looper.getMainLooper());
    private String mRmPackage;
    private int mRmUser = UserHandle.USER_NULL;
    private final Runnable mRmRefresh = new Runnable() {
        @Override public void run() {
            if (mRmPackage == null || mRmUser != ActivityManager.getCurrentUser()) {
                updateRmHardware(false, false);
                return;
            }
            boolean perf = false;
            try {
                final Context userContext = mContext.createContextAsUser(
                        UserHandle.of(mRmUser), 0);
                final GameManager gm = userContext.getSystemService(GameManager.class);
                perf = gm != null && gm.getGameMode(mRmPackage)
                        == GameManager.GAME_MODE_PERFORMANCE;
            } catch (RuntimeException e) {
                Slog.w(TAG, "Cannot read the selected game mode", e);
            }
            updateRmHardware(true, perf);
            mRmHandler.postDelayed(this, 2000);
        }
    };

    private void updateRmHardware(boolean front, boolean perf) {
        if (!front) perf = false;
        try {
            SystemProperties.set("sys.rm.game_perf", perf ? "1" : "0");
            SystemProperties.set("sys.rm.game_front", front ? "1" : "0");
        } catch (RuntimeException e) {
            Slog.w(TAG, "NX809J game state publish failed", e);
        }
    }

    private void queueRmGame(String packageName, int userId) {
        if (!NX809J) return;
        mRmHandler.post(() -> {
            mRmHandler.removeCallbacks(mRmRefresh);
            mRmPackage = packageName;
            mRmUser = userId;
            updateRmHardware(packageName != null, false);
            if (packageName != null) mRmRefresh.run();
        });
    }

    private int mSessionUserId = UserHandle.USER_NULL;

    GameStateDispatcher(Context context) {
        mContext = context;
        mActivityManager = ActivityManager.getService();
    }

    void dispatchGameState(boolean active, String packageName) {
        if (!active) queueRmGame(null, UserHandle.USER_NULL);
        final int userId;
        if (active) {
            userId = ActivityManager.getCurrentUser();
            mSessionUserId = userId;
        } else {
            if (mSessionUserId == UserHandle.USER_NULL) {
                return;
            }
            userId = mSessionUserId;
            mSessionUserId = UserHandle.USER_NULL;
        }
        Settings.Secure.putIntForUser(mContext.getContentResolver(), KEY_GAMING_MODE_ACTIVE,
                active ? 1 : 0, userId);
        updateGameSession(active, packageName, userId);
    }

    void clearHeldRefreshRate() {
        final ContentResolver resolver = mContext.getContentResolver();
        try {
            if (Settings.Global.getInt(resolver, KEY_GAME_REFRESH_ACTIVE, 0) != 0) {
                Settings.Global.putInt(resolver, KEY_GAME_REFRESH_ACTIVE, 0);
            }
        } catch (RuntimeException e) {
            Slog.w(TAG, "Failed to clear the held refresh rate", e);
        }
    }

    void clearGameState() {
        queueRmGame(null, UserHandle.USER_NULL);
        final UserManagerInternal userManager =
                LocalServices.getService(UserManagerInternal.class);
        if (userManager == null) {
            return;
        }
        final ContentResolver resolver = mContext.getContentResolver();
        try {
            for (int userId : userManager.getUserIds()) {
                if (Settings.Secure.getIntForUser(resolver, KEY_GAMING_MODE_ACTIVE, 0,
                        userId) != 0) {
                    Settings.Secure.putIntForUser(resolver, KEY_GAMING_MODE_ACTIVE, 0, userId);
                }
            }
        } catch (RuntimeException e) {
            Slog.w(TAG, "Failed to clear the game state", e);
        }
    }

    private void updateGameSession(boolean active, String packageName, int userId) {
        if (active) {
            startGameSession(packageName, userId);
            return;
        }
        stopGameSession(userId);
    }

    private void startGameSession(String packageName, int userId) {
        if (packageName == null) {
            return;
        }
        final Intent intent = new Intent(ACTION_GAME_START)
                .setComponent(GAME_SPACE_SESSION_COMPONENT)
                .putExtra(EXTRA_PACKAGE_NAME, packageName);
        try {
            final ComponentName result = mActivityManager.startService(null, intent, null, false,
                    mContext.getOpPackageName(), mContext.getAttributionTag(), userId);
            if (result == null) {
                queueRmGame(null, UserHandle.USER_NULL);
                Slog.w(TAG, "GameSpace session service not found");
            } else {
                queueRmGame(packageName, userId);
            }
        } catch (RemoteException | RuntimeException e) {
            queueRmGame(null, UserHandle.USER_NULL);
            Slog.w(TAG, "Failed to start GameSpace session", e);
        }
    }

    private void stopGameSession(int userId) {
        final Intent intent = new Intent().setComponent(GAME_SPACE_SESSION_COMPONENT);
        try {
            mActivityManager.stopService(null, intent, null, userId);
        } catch (RemoteException | RuntimeException e) {
            Slog.w(TAG, "Failed to stop GameSpace session", e);
        }
    }
}
