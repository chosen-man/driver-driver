package com.ubercharged.driverdriver

import android.os.Build
import javax.microedition.khronos.egl.EGL10

data class DeviceProfile(val label: String, val adrenoGeneration: Int?)

object DeviceAdvisor {
    fun withOverride(detected: DeviceProfile, adrenoGeneration: Int?): DeviceProfile =
        adrenoGeneration?.takeIf { it in 6..8 }
            ?.let { DeviceProfile("Adreno ${it}xx (manual)", it) }
            ?: detected

    fun detect(): DeviceProfile {
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null
        val renderer = detectGlRenderer()
        val combined = listOfNotNull(soc, renderer, Build.HARDWARE).joinToString(" • ")
        val adreno = Regex("(?i)adreno[^0-9]*(\\d{3})").find(combined)?.groupValues?.get(1)?.toIntOrNull()
            ?: when {
                Build.MODEL.replace('_',' ').contains("Retroid Pocket Duo",true) -> 722
                combined.contains("SM8550", true) || combined.contains("kalama", true) -> 740
                else -> null
            }
        val label = when {
            adreno != null -> "Adreno $adreno"
            soc?.isNotBlank() == true -> soc
            else -> Build.MODEL
        }
        return DeviceProfile(label, adreno?.div(100))
    }

    fun isRecommended(release: DriverRelease, profile: DeviceProfile): Boolean {
        return release.assets.any { isAssetRecommended(release, it, profile) }
    }

    private val model = Regex("""(?i)(?<![a-z0-9])(?:adreno[ _-]*|a)([678]\d{2})(?!\d)""")
    private val family = Regex("""(?i)(?<![a-z0-9])(?:(?:adreno[ _-]*|a)?([678])xx|gen[ _-]?([678])(?!\d))""")
    private val unified = Regex("""(?i)(?<![a-z])(?:unified|axxx)(?![a-z])""")
    private val experiment = Regex("""(?i)(?<![a-z])(?:exp|experimental|test|testing|alpha|beta|nightly|oneui)(?![a-z])""")
    private val otherPlatform = Regex("""(?i)(?:^|[^a-z])(linux|wayland|glibc|windows|win32|macos|x86_64)(?:[^a-z]|$)""")

    enum class Match(val label: String, val filter: String) {
        EXACT("Exact GPU model", "Exact GPU"),
        FAMILY("GPU family", "Family"),
        UNIVERSAL("Unified build", "Unified"),
        EXPERIMENTAL("Experimental • manual review", "Experimental"),
        UNKNOWN("GPU support unclear", "Unclear"),
        MISMATCH("Different GPU", "Different GPU"),
        OTHER("Other platform", "Other platform")
    }

    data class Advice(val match: Match, val reason: String)

    fun advice(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile): Advice {
        val name = asset.name
        val title = "${release.title} ${release.tag}"
        if (otherPlatform.containsMatchIn(name) || (otherPlatform.containsMatchIn(title) &&
                !name.contains("android", true) && !title.contains("android", true))) {
            return Advice(Match.OTHER, "This package targets another platform.")
        }
        val generation = profile.adrenoGeneration
            ?: return Advice(Match.UNKNOWN, "An Adreno GPU wasn’t detected. Check your hardware before using Turnip.")
        val gpu = profile.label.removePrefix("Adreno ").toIntOrNull()
        fun repo(value: String) = release.sourceRepo.equals(value, true)
        val mismatch = Advice(Match.MISMATCH, "The stated target differs from ${profile.label}.")
        val manual = Advice(Match.UNKNOWN, "This file names a specific model. A family setting can’t confirm an exact match.")
        val mixed = release.originalAssetCount > 1 || release.assets.size > 1
        val isTest = experiment.containsMatchIn(name) || experiment.containsMatchIn(title) ||
            repo("whitebelyash/AdrenoToolsDrivers")
        fun supported(match: Match, explanation: String): Advice =
            if (isTest) Advice(Match.EXPERIMENTAL, "$explanation This is a test or device-specific variant. Check the release notes.")
            else Advice(match, explanation)
        when {
            repo(DriverCatalog.ARMS) -> return Advice(Match.UNKNOWN, "This package targets ARMSX2. Check emulator and GPU support.")
            repo(DriverCatalog.DUO) -> return when (gpu) {
                722 -> supported(Match.EXACT, "Turnip Duo targets the Retroid Pocket Duo’s Adreno 722.")
                null -> if (generation == 7) manual else mismatch
                else -> mismatch
            }
            repo(DriverCatalog.VAUZI) -> return when (gpu) {
                710, 720, 722 -> Advice(Match.EXPERIMENTAL, "Vauzi targets Adreno 710, 720 and 722. Check the emulator variant.")
                null -> if (generation == 7) manual else mismatch
                else -> mismatch
            }
            repo(DriverCatalog.BANNER) -> return when {
                name.contains("710-720-test", true) -> when {
                    gpu == null && generation == 7 -> manual
                    gpu == 710 || gpu == 720 || gpu == 722 -> Advice(Match.EXPERIMENTAL, "Banner labels this 710/720/722 variant as a test.")
                    else -> mismatch
                }
                name.contains("8g2-oneui", true) -> when {
                    gpu == null && generation == 7 -> manual
                    gpu == 740 -> Advice(Match.EXPERIMENTAL, "This Adreno 740 variant is specific to One UI. Check the firmware too.")
                    else -> mismatch
                }
                name.contains("a8xx", true) -> if (generation == 8) supported(Match.FAMILY, "Banner specifies Adreno 8xx.") else mismatch
                name.contains("banners-aio", true) -> supported(Match.UNIVERSAL, "Banner labels this an all-in-one build. Review the release notes.")
                else -> Advice(Match.UNKNOWN, "Check Banner’s notes for the intended variant.")
            }
        }
        // A release may bundle multiple platforms and models. A sibling’s hints never apply to this file.
        val fileSpecific = model.containsMatchIn(name) || family.containsMatchIn(name) || unified.containsMatchIn(name)
        val hints = if (fileSpecific) name else if (!mixed) title else ""
        val source = if (fileSpecific) "filename" else "release"
        val models = model.findAll(hints).map { it.groupValues[1].toInt() }.toSet()
        val families = family.findAll(hints).map { (it.groupValues[1] + it.groupValues[2]).toInt() }.toSet()
        return when {
            gpu != null && gpu in models -> supported(Match.EXACT, "The $source names Adreno $gpu.")
            models.any { it / 100 == generation } -> if (gpu == null) manual else mismatch
            generation in families -> supported(Match.FAMILY, "The $source includes Adreno ${generation}xx. Individual models may vary.")
            models.isNotEmpty() || families.isNotEmpty() -> mismatch
            unified.containsMatchIn(hints) && generation in 6..8 ->
                supported(Match.UNIVERSAL, "The $source says unified or Axxx. Check the creator’s supported GPU list.")
            repo(DriverCatalog.FAUX) && generation in 6..8 ->
                supported(Match.FAMILY, "faux123 lists Adreno 6xx, 7xx and 8xx. Check your emulator version.")
            isTest -> Advice(Match.EXPERIMENTAL, "This variant needs manual review. GPU support is unclear.")
            mixed -> Advice(Match.UNKNOWN, "This release has several files. This filename doesn’t specify a GPU.")
            else -> Advice(Match.UNKNOWN, "No matching Adreno model or family is listed. Read the creator’s notes.")
        }
    }

    fun match(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile) = advice(release, asset, profile).match

    fun isAssetRecommended(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile) =
        match(release, asset, profile) !in setOf(Match.OTHER, Match.MISMATCH)

    fun eligible(releases:List<DriverRelease>, profile:DeviceProfile, stable:Boolean, recommended:Boolean,
                 latest:Boolean, query:String = "", unattended:Boolean = false, filter: Match? = null):List<DriverRelease> {
        val result = releases.filter { !stable || !it.prerelease }.mapNotNull { release ->
            val all = listOf(release.title, release.sourceName, release.tag, release.sourceRepo).any { it.contains(query,true) }
            val files = release.assets.filter { asset ->
                val m = match(release, asset, profile)
                (all || asset.name.contains(query,true)) && m != Match.OTHER &&
                    (filter == null || filter == m) && (!recommended || m != Match.MISMATCH) &&
                    (!unattended || (!release.sourceRepo.equals(DriverCatalog.BANNER,true) &&
                        (m == Match.EXACT || m == Match.FAMILY || m == Match.UNIVERSAL)))
            }
            if (files.isEmpty()) null else release.copy(assets = files, originalAssetCount = maxOf(release.assets.size, release.originalAssetCount))
        }
        return if (latest) result.distinctBy { it.sourceRepo } else result
    }

    @Suppress("DEPRECATION")
    private fun detectGlRenderer(): String? = try {
        val egl = EGL10::class.java.cast(javax.microedition.khronos.egl.EGLContext.getEGL()) ?: return null
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!egl.eglInitialize(display, version)) return null
        val attributes = intArrayOf(EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
        val configs = arrayOfNulls<javax.microedition.khronos.egl.EGLConfig>(1)
        val count = IntArray(1)
        egl.eglChooseConfig(display, attributes, configs, 1, count)
        val config = configs.firstOrNull() ?: return null
        val context = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, intArrayOf(0x3098, 2, EGL10.EGL_NONE))
        val surface = egl.eglCreatePbufferSurface(display, config, intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE))
        egl.eglMakeCurrent(display, surface, surface, context)
        val renderer = android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER)
        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, context)
        egl.eglTerminate(display)
        renderer
    } catch (_: Exception) { null }
}
