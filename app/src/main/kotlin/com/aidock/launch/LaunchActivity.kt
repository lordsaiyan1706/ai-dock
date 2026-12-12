package com.aidock.launch

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.aidock.data.LaunchMode
import com.aidock.provider.ProviderRegistry

/**
 * Invisible trampoline started by widget taps. It resolves the target at tap time (so a newly
 * installed or removed app is always handled correctly), starts it and finishes in onCreate,
 * which never draws a frame (Theme.NoDisplay).
 *
 * The launch mode travels in the tap's Intent, so no storage is read on the tap path.
 */
@SuppressLint("CustomSplashScreen") // Not a splash screen: an invisible tap trampoline.
class LaunchActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent?.data
        val spec = data?.lastPathSegment?.let(ProviderRegistry::find)
        if (spec != null) {
            val mode = data.getQueryParameter(PARAM_MODE)
                ?.let { runCatching { LaunchMode.valueOf(it) }.getOrNull() }
                ?: LaunchMode.APP_THEN_WEB
            if (data.getQueryParameter(PARAM_HAPTIC) == "1") KeyClick.play(this)
            ProviderLauncher.launch(this, spec, mode)
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val PARAM_MODE = "mode"
        private const val PARAM_HAPTIC = "haptic"
        const val ACTION_LAUNCH = "com.aidock.action.LAUNCH_PROVIDER"

        /** A distinct data URI per provider + mode keeps every PendingIntent unique. */
        fun intent(context: Context, providerId: String, mode: LaunchMode, haptic: Boolean = false): Intent =
            Intent(context, LaunchActivity::class.java)
                .setAction(ACTION_LAUNCH)
                .setData(
                    Uri.Builder().scheme("aidock").authority("launch").appendPath(providerId)
                        .appendQueryParameter(PARAM_MODE, mode.name)
                        .appendQueryParameter(PARAM_HAPTIC, if (haptic) "1" else "0").build(),
                )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
