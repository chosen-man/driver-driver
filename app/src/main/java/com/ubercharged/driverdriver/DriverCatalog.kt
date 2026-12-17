package com.ubercharged.driverdriver

object DriverCatalog {
    val curated = listOf(
        DriverSource(
            repo = "K11MCH1/AdrenoToolsDrivers",
            displayName = "KIMCHI",
            description = "Long-running AdrenoTools driver archive for Eden, Vita3K, Winlator and more.",
        ),
        DriverSource(
            repo = "StevenMXZ/Adreno-Tools-Drivers",
            displayName = "StevenMXZ",
            description = "Current Qualcomm and Turnip builds, including Adreno 7xx and 8xx releases.",
        ),
        DriverSource(
            repo = "whitebelyash/AdrenoToolsDrivers",
            displayName = "whitebelyash",
            description = "Experimental mainline Turnip builds with newer GPU-family support.",
        ),
        DriverSource(
            repo = "WinNative-Emu/Drivers",
            displayName = "WinNative",
            description = "Unified AdrenoTools-compatible Turnip packages from the WinNative team.",
        ),
        DriverSource(
            repo = "MrPurple666/purple-turnip",
            displayName = "Mr Purple",
            description = "Unified Mr Purple Turnip packages for Adreno 6xx, 7xx and 8xx devices.",
        ),
        DriverSource(
            repo = "nihui/mesa-turnip-android-driver",
            displayName = "Mesa Android",
            description = "Mesa Turnip Android builds tracking upstream stable releases for Adreno 6xx and 7xx.",
        ),
    )

    fun isValidRepo(value: String): Boolean =
        value.matches(Regex("^[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}$")) && value.substringAfter('/') !in setOf(".", "..")

    fun enabledSources(sources: List<DriverSource>): List<DriverSource> =
        sources.filter { it.enabled }

    fun isDriverAsset(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".zip") || lower.endsWith(".adpkg") || lower.endsWith(".adpkg.zip")
    }

    fun safeFileName(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .ifBlank { "driver.zip" }
}
