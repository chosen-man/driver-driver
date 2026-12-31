package com.ubercharged.driverdriver

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

data class DeviceProfile(val label: String, val adrenoGeneration: Int?) {
    val mali = label.contains(armGpu)
    val hasArmModel = mali && label.contains(armModel)
    val otherGpu = mali || label.contains(otherVendor)
    val legacyAdreno = adrenoGeneration != null && adrenoGeneration < 6
    val canSelectFamily get() = !otherGpu && !legacyAdreno && label != "Virtual GPU"

    companion object {
        private val armModel = Regex("""(?i)(?:mali|immortalis)[ _-]*g\d""")
        private val armGpu = Regex("""(?i)(?<![a-z])(?:mali|immortalis)(?![a-z])""")
        private val otherVendor = Regex("""(?i)(?<![a-z])(?:powervr|xclipse|tegra|nvidia|radeon|videocore|vivante|intel)(?![a-z])""")
    }
}

/** A reported GPU takes precedence over board hints. Device branding is never a matching rule. */
internal object Hardware {
    private val adreno = Regex("""(?i)\badreno\s*(?:\(tm\)|™)?[ _-]*(?:gpu[ _-]*)?(\d{3})(?!\d)""")
    private val arm = Regex("""(?i)\b(mali|immortalis)[ _-]*([gt]\d{1,4}(?:-(?:ultra|premium|pro))?)\b""")
    private val fallback740 = Regex("""(?i)(?<![a-z0-9])(?:sm8550|qcs8550|kalama)(?![a-z0-9])""")
    private val fallback722 = Regex("""(?i)(?<![a-z0-9])q-?7790(?![a-z0-9])""")

    fun identify(renderer: String?, soc: String?, board: String?): DeviceProfile {
        val gpu = renderer.orEmpty().trim()
        fun qualcomm(model: Int) = DeviceProfile("Adreno $model", model / 100)
        adreno.find(gpu)?.let { return qualcomm(it.groupValues[1].toInt()) }
        arm.find(gpu)?.let { match ->
            val vendor = if (match.groupValues[1].equals("mali", true)) "Mali" else "Immortalis"
            return DeviceProfile("$vendor-" + match.groupValues[2].uppercase(), null)
        }
        if (gpu.contains("swiftshader", true) || gpu.contains("llvmpipe", true) ||
            gpu.contains("Android Emulator", true)) return DeviceProfile("Virtual GPU", null)
        if (gpu.isNotBlank() && !gpu.equals("unknown", true)) return DeviceProfile(gpu.take(60), null)
        val hints = listOfNotNull(soc, board).joinToString(" ")
        return when {
            fallback740.containsMatchIn(hints) -> qualcomm(740)
            fallback722.containsMatchIn(hints) -> qualcomm(722)
            else -> DeviceProfile("GPU unknown", null)
        }
    }

    // Only a successful renderer probe is stable for this process. Never cache a board
    // fallback, a user override or a failed probe as an exact GPU for Autopilot.
    @Volatile private var observed: String? = null
    fun observedGpu(): String? = observed?.let { identify(it, null, null).label }

    @Synchronized
    fun renderer(): String? {
        observed?.let { return it }
        return probe()?.takeUnless { it.isBlank() || it.equals("unknown", true) }?.also { observed = it }
    }

    // This probe runs on a worker thread. Keep the surface off screen and release it on every exit.
    private fun probe(): String? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, null, 0, null, 0)) return null
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        var bound = false
        try {
            val attributes = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE)
            val configs = arrayOfNulls<EGLConfig>(1)
            if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, IntArray(1), 0)) return null
            val config = configs[0] ?: return null
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            if (context == EGL14.EGL_NO_CONTEXT) return null
            surface = EGL14.eglCreatePbufferSurface(display, config,
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            if (surface == EGL14.EGL_NO_SURFACE) return null
            bound = EGL14.eglMakeCurrent(display, surface, surface, context)
            return if (bound) GLES20.glGetString(GLES20.GL_RENDERER) else null
        } finally {
            if (bound) EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
    }
}
