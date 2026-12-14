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

    fun isAssetRecommended(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile): Boolean {
        val generation = profile.adrenoGeneration ?: return true
        val pattern = Regex("(?:adreno[ _-]?|a)([678])(?:xx|\\d{2})")
        val name = asset.name.lowercase()
        val text = if (pattern.containsMatchIn(name)) name else "${release.title} ${release.tag} $name".lowercase()
        val explicitGenerations = pattern.findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .toSet()
        return explicitGenerations.isEmpty() || generation in explicitGenerations || "unified" in text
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
