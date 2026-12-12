package com.aidock

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.test.core.app.ApplicationProvider
import com.aidock.data.LaunchMode
import com.aidock.data.SettingsRepository
import com.aidock.data.ThemeMode
import com.aidock.launch.LaunchActivity
import com.aidock.launch.ProviderLauncher
import com.aidock.provider.ProviderRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val shadowApp get() = shadowOf(app)

    private fun installApp(pkg: String) {
        val pm = shadowOf(app.packageManager)
        val component = ComponentName(pkg, "$pkg.Main")
        pm.addActivityIfNotPresent(component)
        pm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    @Test fun opensInstalledApp() {
        installApp("com.anthropic.claude")
        assertTrue(ProviderLauncher.isInstalled(app, "com.anthropic.claude"))
        ProviderLauncher.launch(app, ProviderRegistry.CLAUDE, LaunchMode.APP_THEN_WEB)
        val started = shadowApp.nextStartedActivity
        assertEquals("com.anthropic.claude", started.component?.packageName)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun fallsBackToWebsiteWhenMissing() {
        assertFalse(ProviderLauncher.isInstalled(app, "ai.x.grok"))
        ProviderLauncher.launch(app, ProviderRegistry.GROK, LaunchMode.APP_THEN_WEB)
        val started = shadowApp.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(Uri.parse("https://grok.com/"), started.data)
    }

    @Test fun fallsBackToStoreWhenConfigured() {
        ProviderLauncher.launch(app, ProviderRegistry.GEMINI, LaunchMode.APP_THEN_STORE)
        val started = shadowApp.nextStartedActivity
        assertEquals("market://details?id=com.google.android.apps.bard", started.dataString)
    }

    @Test fun webOnlyIgnoresInstalledApp() {
        installApp("com.openai.chatgpt")
        ProviderLauncher.launch(app, ProviderRegistry.CHATGPT, LaunchMode.WEB_ONLY)
        val started = shadowApp.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("https://chatgpt.com/", started.dataString)
    }

    @Test fun trampolineLaunchesAndFinishes() {
        installApp("com.openai.chatgpt")
        val intent = LaunchActivity.intent(app, "chatgpt", LaunchMode.APP_THEN_WEB)
        val activity = Robolectric.buildActivity(LaunchActivity::class.java, intent).create().get()
        assertTrue(activity.isFinishing)
        assertEquals("com.openai.chatgpt", shadowOf(activity).nextStartedActivity.component?.packageName)
    }

    @Test fun keyClickVibratesOnlyWhenEnabled() {
        installApp("com.openai.chatgpt")
        val vibrator = shadowOf(app.getSystemService(VibratorManager::class.java).defaultVibrator)
        Robolectric.buildActivity(LaunchActivity::class.java, LaunchActivity.intent(app, "chatgpt", LaunchMode.APP_THEN_WEB, haptic = false)).create()
        assertNull(vibrator.vibrationAttributesFromLastVibration)
        val activity = Robolectric.buildActivity(LaunchActivity::class.java, LaunchActivity.intent(app, "chatgpt", LaunchMode.APP_THEN_WEB, haptic = true)).create().get()
        // A system click effect, flagged as touch feedback so the phone's haptics setting applies.
        val attrs = vibrator.vibrationAttributesFromLastVibration as VibrationAttributes
        assertEquals(VibrationAttributes.USAGE_TOUCH, attrs.usage)
        assertEquals(VibrationEffect.EFFECT_CLICK, vibrator.effectId)
        // The click never gets in the way of launching.
        assertEquals("com.openai.chatgpt", shadowOf(activity).nextStartedActivity.component?.packageName)
    }

    @Test fun trampolineIgnoresUnknownProvider() {
        val intent = LaunchActivity.intent(app, "unknown", LaunchMode.APP_THEN_WEB)
        val activity = Robolectric.buildActivity(LaunchActivity::class.java, intent).create().get()
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test fun settingsPersistAndReset() = runTest {
        val repo = SettingsRepository.get(app)
        repo.setTheme(ThemeMode.DARK)
        repo.setDisplayName("claude", "Claude Work")
        repo.move("grok", -3)
        repo.setEnabled("gemini", false)
        val s = repo.current()
        assertEquals(ThemeMode.DARK, s.theme)
        assertEquals(listOf("grok", "chatgpt", "claude", "gemini"), s.providers.map { it.id })
        assertEquals("Claude Work", s.providers.first { it.id == "claude" }.name)
        assertFalse(s.providers.first { it.id == "gemini" }.enabled)
        repo.resetToDefaults()
        assertEquals(com.aidock.data.DockSettings.DEFAULT.providers.map { it.id }, repo.current().providers.map { it.id })
        assertEquals(ThemeMode.SYSTEM, repo.current().theme)
    }
}
