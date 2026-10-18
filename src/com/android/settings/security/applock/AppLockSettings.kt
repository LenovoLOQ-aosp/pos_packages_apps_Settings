/*
 * Copyright (C) 2026 The PixelOS Project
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

package com.android.settings.security.applock

import android.app.PendingIntent
import android.content.pm.LauncherActivityInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.ApplicationInfoFlags
import android.content.pm.PackageManager.NameNotFoundException
import android.os.Bundle
import android.util.Log

import com.android.settings.R
import com.android.settings.core.BaseAppListSettingsFragment

/**
 * Lists apps that support App Lock and lets the user enable or disable it.
 *
 * The actual state change is performed by the platform's AppLockActivity, launched through
 * PackageManager.getEnableAppLockIntentForPackage(), so biometric or device credential
 * authentication is always required.
 */
class AppLockSettings : BaseAppListSettingsFragment() {

    private lateinit var packageManager: PackageManager
    private val appLockSupportCache = mutableMapOf<String, Boolean>()

    override val excludeSystemApps = false
    override val restartPackageOnChange = false
    override val appFilter: (LauncherActivityInfo) -> Boolean = { info ->
        isAppLockSupported(info.componentName.packageName)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packageManager = requireContext().packageManager
    }

    override fun getTitleResId() = R.string.app_lock_title

    override fun getInitialCheckedList(): List<String> {
        return try {
            packageManager.getInstalledApplications(getAppLockInfoFlags())
                .filter { it.isAppLockEnabled }
                .map { it.packageName }
        } catch (e: SecurityException) {
            Log.e(TAG, "Unable to read App Lock state", e)
            emptyList()
        }
    }

    override fun onListUpdate(packageName: String, isChecked: Boolean) {
        try {
            val pendingIntent = packageManager.getEnableAppLockIntentForPackage(
                packageName, isChecked)
            if (pendingIntent == null) {
                reload()
                return
            }
            pendingIntent.send()
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "App Lock request was canceled for $packageName", e)
            reload()
        } catch (e: SecurityException) {
            Log.e(TAG, "Unable to change App Lock state for $packageName", e)
            reload()
        }
    }

    override fun onResume() {
        super.onResume()
        appLockSupportCache.clear()
        reload()
    }

    private fun isAppLockSupported(packageName: String): Boolean {
        return appLockSupportCache.getOrPut(packageName) {
            try {
                packageManager.getApplicationInfo(packageName, getAppLockInfoFlags())
                    .isAppLockSupported
            } catch (e: NameNotFoundException) {
                false
            } catch (e: SecurityException) {
                Log.e(TAG, "Unable to read App Lock support for $packageName", e)
                false
            }
        }
    }

    private fun getAppLockInfoFlags() =
        ApplicationInfoFlags.of(PackageManager.GET_APP_LOCK_INFO)

    companion object {
        private const val TAG = "AppLockSettings"
    }
}
