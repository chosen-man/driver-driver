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

    private val family = Regex("""(?i)(?:adreno[ _-]?|a)([678])(?:xx|\d{2})|\bgen[ _-]?([678])\b|_gen([678])""")
    private val otherPlatform = Regex("""(?i)(?:^|[^a-z])(linux|wayland|glibc|windows|win32|macos|x86_64)(?:[^a-z]|$)""")

    enum class Match(val label:String) {
        EXACT("GPU model match"), EXPERIMENTAL("Experimental • check notes"), FAMILY("GPU family match"), UNIVERSAL("Creator labels this unified"),
        UNKNOWN("GPU support unclear • check notes"), MISMATCH("Different GPU family"), OTHER("Other platform")
    }

    fun match(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile): Match {
        val text = "${release.title} ${release.tag} ${asset.name}"
        if (otherPlatform.containsMatchIn(text)) return Match.OTHER
        val generation = profile.adrenoGeneration ?: return Match.UNKNOWN
        val gpu = profile.label.removePrefix("Adreno ").toIntOrNull()
        val name = asset.name.lowercase()
        when {
            release.sourceRepo.equals(DriverCatalog.ARMS,true) -> return Match.UNKNOWN
            release.sourceRepo.equals(DriverCatalog.DUO,true) -> return when(gpu) {
                722 -> if ("exp" in name) Match.EXPERIMENTAL else Match.EXACT
                null -> Match.UNKNOWN
                else -> Match.MISMATCH
            }
            release.sourceRepo.equals(DriverCatalog.VAUZI,true) -> return when(gpu) {
                710,720,722 -> Match.EXPERIMENTAL
                else -> Match.UNKNOWN
            }
            release.sourceRepo.equals(DriverCatalog.FAUX,true) && generation in 6..8 -> return Match.FAMILY
            release.sourceRepo.equals(DriverCatalog.BANNER,true) -> return when {
                "710-720-test" in name -> if(gpu==null || gpu in setOf(710,720,722)) Match.EXPERIMENTAL else Match.MISMATCH
                "8g2-oneui" in name -> if(gpu==740) Match.EXACT else Match.MISMATCH
                "a8xx" in name -> if(generation==8) Match.FAMILY else Match.MISMATCH
                "banners-aio" in name -> Match.UNIVERSAL
                else -> Match.UNKNOWN
            }
        }
        val fileSpecific = family.containsMatchIn(asset.name)
        val hints = if (fileSpecific) asset.name else text
        val families = family.findAll(hints).flatMap { it.groupValues.drop(1) }.mapNotNull { it.toIntOrNull() }.toSet()
        return when {
            generation in families -> Match.FAMILY
            families.isNotEmpty() -> Match.MISMATCH
            hints.contains("unified", true) || hints.contains("Axxx", true) -> Match.UNIVERSAL
            else -> Match.UNKNOWN
        }
    }

    fun isAssetRecommended(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile) =
        match(release, asset, profile) !in setOf(Match.OTHER, Match.MISMATCH)

    fun eligible(releases:List<DriverRelease>, profile:DeviceProfile, stable:Boolean, recommended:Boolean,
                 latest:Boolean, query:String = "", unattended:Boolean = false):List<DriverRelease> {
        val result = releases.filter { !stable || !it.prerelease }.mapNotNull { release ->
            val all = listOf(release.title, release.sourceName, release.tag, release.sourceRepo).any { it.contains(query,true) }
            val files = release.assets.filter {
                val m = match(release,it,profile)
                (all || it.name.contains(query,true)) && m != Match.OTHER &&
                    (!recommended || m != Match.MISMATCH) &&
                    (!unattended || (!release.sourceRepo.equals(DriverCatalog.BANNER,true) && m in setOf(Match.EXACT, Match.FAMILY, Match.UNIVERSAL)))
            }
            if (files.isEmpty()) null else release.copy(assets = files)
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
