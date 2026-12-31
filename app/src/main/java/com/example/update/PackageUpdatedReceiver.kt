package com.example.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Triggered automatically by Android immediately after Turaburane finishes installing an update
 * APK. Deletes all downloaded APK files from app cache so no leftover installer remains on disk.
 */
class PackageUpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AppUpdateManager.forceCleanupUpdateFiles(context.applicationContext)
        }
    }
}
