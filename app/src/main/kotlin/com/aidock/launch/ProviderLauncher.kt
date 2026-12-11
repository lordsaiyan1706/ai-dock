package com.aidock.launch

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.net.toUri
import com.aidock.R
import com.aidock.data.LaunchMode
import com.aidock.provider.ProviderSpec

/**
 * Opens providers. Entirely local: PackageManager lookups and Intents, no network.
 *
 * Package visibility (Android 11+) is granted by the `<queries>` block in the manifest, so no
 * QUERY_ALL_PACKAGES permission is needed.
 */
object ProviderLauncher {

    fun isInstalled(context: Context, packageName: String): Boolean =
        appLaunchIntent(context.packageManager, packageName) != null

    /** Launches [spec] according to [mode]. Returns false only if nothing at all could be opened. */
    fun launch(context: Context, spec: ProviderSpec, mode: LaunchMode): Boolean {
        val pm = context.packageManager
        if (mode != LaunchMode.WEB_ONLY) {
            appLaunchIntent(pm, spec.packageName)?.let { if (start(context, it)) return true }
        }
        val opened = when (mode) {
            LaunchMode.APP_THEN_STORE -> openStore(context, spec.packageName) || openWeb(context, spec.fallbackUrl, false)
            LaunchMode.WEB_ONLY -> openWeb(context, spec.fallbackUrl, forceBrowser = true)
            LaunchMode.APP_THEN_WEB -> openWeb(context, spec.fallbackUrl, forceBrowser = false)
        }
        if (!opened) Toast.makeText(context, context.getString(R.string.launch_failed, spec.defaultName), Toast.LENGTH_SHORT).show()
        return opened
    }

    private fun appLaunchIntent(pm: PackageManager, packageName: String): Intent? =
        pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }

    /**
     * Opens [url]. With [forceBrowser], the default browser is targeted explicitly so a verified
     * app link cannot route the request back into the provider's app.
     */
    private fun openWeb(context: Context, url: String, forceBrowser: Boolean): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (forceBrowser) defaultBrowserPackage(context.packageManager)?.let(intent::setPackage)
        return start(context, intent) || (intent.`package` != null && start(context, intent.setPackage(null)))
    }

    private fun openStore(context: Context, packageName: String): Boolean {
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(context, market)) return true
        return openWeb(context, "https://play.google.com/store/apps/details?id=$packageName", false)
    }

    private fun defaultBrowserPackage(pm: PackageManager): String? {
        val probe = Intent(Intent.ACTION_VIEW, "https://www.example.com".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val pkg = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        // "android" is the system chooser: no default browser is set, let the system decide.
        return pkg?.takeUnless { it == "android" }
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
