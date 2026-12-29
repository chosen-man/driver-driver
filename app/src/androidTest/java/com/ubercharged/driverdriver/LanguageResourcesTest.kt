package com.ubercharged.driverdriver

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageResourcesTest {
    @Test fun packagedResourcesResolveInEveryLanguageWithoutChangingTheSystemLocale() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val original = Locale.getDefault()
        val settings = mapOf(
            "en" to "Settings", "es" to "Ajustes", "pt-BR" to "Configurações", "fr" to "Paramètres",
            "de" to "Einstellungen", "it" to "Impostazioni", "ja" to "設定", "zh-Hans" to "设置",
            "ko" to "설정", "id" to "Setelan", "ru" to "Настройки",
        )
        val warnings = mutableSetOf<String>()
        val gpu = DeviceProfile("Adreno 740", 7)
        val file = DriverAsset(21, "Turnip-A740.zip", "https://github.com/a/b/releases/download/v1/a.zip", 100, 2)
        val row = DriverRelease("a/b", "creator", "v1", "Driver", "", "", false, listOf(file))
        val advice = DeviceAdvisor.advice(row, file, gpu)
        for (tag in supportedLanguages.keys) {
            val config = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val context = app.createConfigurationContext(config)
            assertEquals(tag, settings.getValue(tag), context.getString(R.string.settings))
            assertEquals(DeviceAdvisor.Match.EXACT, advice.match)
            val reason = context.render(advice.reason)
            assertTrue("$tag $reason", "740" in reason && "%" !in reason)
            val requirement = context.render(msg(R.string.requires_spec, msg(R.string.android_arm_launcher)))
            assertTrue("$tag $requirement", "15" in requirement && "ADPKG" in requirement)
            assertTrue("$tag fell back to another language", warnings.add(context.getString(R.string.different_gpu_warning)))
            assertEquals("Adreno 740", context.displayGpu(gpu.label))
            assertEquals("My 100% folder", context.folderDisplayName("My 100% folder"))
        }
        assertEquals(original, Locale.getDefault())
    }

    @Test fun oldAndNewChecksFollowTheLanguageWithoutLosingHistory() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val text = BackgroundCheck(java.time.Instant.parse("2026-09-15T00:46:20.368188Z"), 1, 2, listOf("org/builds")).encode()
        val messages = mutableSetOf<String>()
        for (tag in supportedLanguages.keys) {
            val configuration = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val context = app.createConfigurationContext(configuration)
            val summary = context.downloadSummary(text)
            assertTrue(tag, messages.add(summary))
            assertTrue(tag, "org/builds" in summary && "1" in summary && "2" in summary && "%" !in summary)
            assertFalse(tag, "T00:46" in summary)
            assertEquals(context.getString(R.string.no_background_check), context.downloadSummary(null))
            val warning = "Update could not finish. Open Downloads."
            assertEquals(warning, context.downloadSummary(warning))
            assertTrue(tag, summary.startsWith(context.downloadSummary("Checked 2026-09-15T00:46:20.368188Z; downloaded 1 new files.")))
        }
    }
}
