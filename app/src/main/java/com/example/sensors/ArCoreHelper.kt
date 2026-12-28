package com.example.sensors

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.google.ar.core.ArCoreApk

data class ArCapabilityState(
    val isSupported: Boolean,
    val isInstalled: Boolean,
    val statusText: String,
)

object ArCoreHelper {
    private const val ARCORE_PACKAGE = "com.google.ar.core"
    private const val PLAY_STORE_PACKAGE = "com.android.vending"
    private const val PLAY_INSTALL_SERVICE_ACTION =
        "com.google.android.play.core.install.BIND_INSTALL_SERVICE"

    fun checkAvailability(context: Context): ArCapabilityState {
        return runCatching {
            val arCoreInstalled = isPackageInstalled(context, ARCORE_PACKAGE)
            if (arCoreInstalled) {
                val availability = ArCoreApk.getInstance().checkAvailability(context)
                return when (availability) {
                    ArCoreApk.Availability.SUPPORTED_INSTALLED -> ArCapabilityState(
                        isSupported = true,
                        isInstalled = true,
                        statusText = "ARCore Ready",
                    )
                    ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD -> ArCapabilityState(
                        isSupported = true,
                        isInstalled = false,
                        statusText = "ARCore Update Optional",
                    )
                    else -> ArCapabilityState(
                        isSupported = false,
                        isInstalled = false,
                        statusText = "Camera + IMU Mode",
                    )
                }
            }

            // Avoid calling ArCoreApk.checkAvailability() when ARCore is absent so the SDK
            // never tries to bind the Play Store install service on emulators or devices
            // without Play Store support.
            val canInstallViaPlayStore = canResolveInstallService(context)
            ArCapabilityState(
                isSupported = canInstallViaPlayStore,
                isInstalled = false,
                statusText = if (canInstallViaPlayStore) {
                    "ARCore Available (Optional)"
                } else {
                    "Camera + IMU Mode"
                },
            )
        }.getOrElse {
            ArCapabilityState(
                isSupported = false,
                isInstalled = false,
                statusText = "Camera + IMU Mode",
            )
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun canResolveInstallService(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val intent = Intent(PLAY_INSTALL_SERVICE_ACTION).setPackage(PLAY_STORE_PACKAGE)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveService(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveService(intent, 0)
            }
            resolved != null
        }.getOrDefault(false)
    }
}
