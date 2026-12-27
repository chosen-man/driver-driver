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
            !renderer.isNullOrBlank() -> renderer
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
    private val droidDeckEmulator = Regex("""DD-Turnip-Emu-v\d+\.\d+\.\d+\.zip""", RegexOption.IGNORE_CASE)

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
        // The standard DroidDeck ZIP contains nested Android and Linux drivers.
        // Only the separate Emu archive has an AdrenoTools manifest at the root.
        if (release.sourceRepo.equals(DriverCatalog.DROID, true)) {
            return if (droidDeckEmulator.matches(name)) {
                Advice(Match.UNKNOWN, "Android emulator package. Check GPU and Android version support before use.")
            } else Advice(Match.OTHER, "This is not a standalone DroidDeck emulator package.")
        }
        if (otherPlatform.containsMatchIn(name) || (otherPlatform.containsMatchIn(title) &&
                !name.contains("android", true) && !title.contains("android", true))) {
            return Advice(Match.OTHER, "This package targets another platform.")
        }
        if (DriverCatalog.isManual(release.sourceRepo)) return reviewSpecialist(release, name, profile)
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

    // Only surface the known Android packaging patterns. Neither a tag nor a filename
    // can promote these specialised builds into the unattended download path.
    private val turnipZ = Regex("""Turnip-?Z-v?\d+\.\d+\.\d+(?:-Mesa-[\d.]+)?\.zip""", RegexOption.IGNORE_CASE)
    private val apex = Regex("""Balemuni_Apex_(?:v\d+_)?(Ultimate_SD8Gen2|Universal(?:_AllAdreno)?)\.zip""", RegexOption.IGNORE_CASE)
    private val peanuts = Regex("""Turnip(?:-Peanuts)?[-_](A6xx[-_]A7xx|A8xx)[-_][A-Za-z0-9._-]+\.zip""", RegexOption.IGNORE_CASE)
    private fun reviewSpecialist(release: DriverRelease, name: String, profile: DeviceProfile): Advice {
        val other = Advice(Match.OTHER, "Not a recognised Android driver package.")
        val mismatch = Advice(Match.MISMATCH, "This build does not target ${profile.label}.")
        val gen = profile.adrenoGeneration
        val gpu = profile.label.removePrefix("Adreno ").toIntOrNull()
        fun review(reason: String) = Advice(Match.EXPERIMENTAL, reason)
        return when {
            release.sourceRepo.equals(DriverCatalog.TURNIP_Z, true) -> {
                val legacy = name.equals("Turnip-Z-v1.2-Final-Mesa-26.3.0.zip", true) ||
                    name.equals("Turnip-SD865-26.3.0-Z.zip", true)
                val early = legacy || release.tag.lowercase() in setOf("v0.1.0", "v0.2.0", "v0.3.0", "v0.4.0")
                when {
                    !legacy && !turnipZ.matches(name) -> other
                    gen != null && gen !in 6..7 -> mismatch
                    gpu != null && gpu != 650 && gpu != 740 -> mismatch
                    early && gen == 7 -> mismatch
                    early -> review("This early TurnipZ build targets Adreno 650 only.")
                    else -> review("TurnipZ targets Adreno 650. Initial 740 support arrived in v0.5.0. Check the release notes.")
                }
            }
            release.sourceRepo.equals(DriverCatalog.APEX, true) -> {
                if (name.equals("Balemuni.s_turnip_mesa26.1.6.zip", true))
                    return review("Older Balemuni build. Check the release notes for your GPU and Android version.")
                val variant = apex.matchEntire(name)?.groupValues?.get(1) ?: return other
                val ultimate = variant.startsWith("Ultimate", true)
                when {
                    ultimate && ((gpu != null && gpu != 740) || (gen != null && gen != 7)) -> mismatch
                    ultimate -> review("Ultimate targets Snapdragon 8 Gen 2 and Adreno 740. Apex v2 requires Android 13 or newer.")
                    else -> review("Check the Universal release notes for your GPU. Apex v2 requires Android 13 or newer.")
                }
            }
            release.sourceRepo.equals(DriverCatalog.PEANUTS, true) -> {
                val variant = peanuts.matchEntire(name)?.groupValues?.get(1) ?: return other
                val eight = variant.equals("A8xx", true)
                when {
                    gen != null && (if (eight) gen != 8 else gen !in 6..7) -> mismatch
                    eight -> review("Peanuts Native for Adreno 8xx. P1-Fix requires Android 14 or newer.")
                    else -> review("Peanuts Native for Adreno 6xx and 7xx. P1-Fix requires Android 12 or newer.")
                }
            }
            else -> other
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
