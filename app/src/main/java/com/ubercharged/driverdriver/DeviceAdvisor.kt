package com.ubercharged.driverdriver

import android.os.Build

object DeviceAdvisor {
    fun withOverride(detected: DeviceProfile, adrenoGeneration: Int?): DeviceProfile =
        adrenoGeneration?.takeIf { it in 6..8 && detected.canSelectFamily }
            ?.let { DeviceProfile("Adreno ${it}xx (manual)", it) }
            ?: detected

    fun detect(): DeviceProfile {
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null
        return Hardware.identify(runCatching { Hardware.renderer() }.getOrNull(), soc, Build.HARDWARE)
    }

    fun isRecommended(release: DriverRelease, profile: DeviceProfile): Boolean {
        return release.assets.any { isAssetRecommended(release, it, profile) }
    }

    private val model = Regex("""(?i)(?<![a-z0-9])(?:adreno[ _-]*(?:\(tm\)|™)?[ _-]*|a)([678]\d{2})(?!\d)""")
    private val family = Regex("""(?i)(?<![a-z0-9])(?:(?:adreno[ _-]*|a)?([678])xx|gen[ _-]?([678])(?!\d))""")
    private val unified = Regex("""(?i)(?<![a-z])(?:unified|axxx)(?![a-z])""")
    private fun hasTarget(text: String) = model.containsMatchIn(text) ||
        family.containsMatchIn(text) || unified.containsMatchIn(text)

    // A single, explicit creator declaration can inform a manual pick. Don't infer
    // support from incidental changelog entries, sibling assets or conflicting lines.
    private val purpleSupport = Regex("""(?im)^[ •-]*Unified:[ ]*(A[678]XX(?:,[ ]*A[678]XX)*)[ ]*\r?$""")

    internal fun hasPackageTarget(release: DriverRelease, asset: DriverAsset) =
        hasTarget(asset.name) || (release.originalAssetCount == 1 && release.assets.size == 1 &&
            hasTarget(release.title + " " + release.tag))
    private val otherPlatform = Regex("""(?i)(?:^|[^a-z])(linux|wayland|glibc|windows|win32|macos|x86_64)(?:[^a-z]|$)""")
    private val droidDeckEmulator = Regex("""DD-Turnip-Emu-v\d+\.\d+\.\d+\.zip""", RegexOption.IGNORE_CASE)

    enum class Match(@androidx.annotation.StringRes val label: Int, @androidx.annotation.StringRes val filter: Int) {
        EXACT(R.string.exact_model, R.string.exact_gpu),
        FAMILY(R.string.gpu_family, R.string.family),
        UNIVERSAL(R.string.unified_build, R.string.unified),
        EXPERIMENTAL(R.string.experimental_review, R.string.experimental),
        UNKNOWN(R.string.unclear_gpu, R.string.unclear),
        MISMATCH(R.string.different_gpu, R.string.different_gpu),
        OTHER(R.string.other_platform, R.string.other_platform)
    }

    data class Advice(val match: Match, val reason: UiMessage)

    private val panPackage = Regex("""Mesa-PanVK-Android-v\d+\.\d+\.\d+-[a-f0-9]{7,40}(-adrenotools|\.adpkg)\.zip""", RegexOption.IGNORE_CASE)
    private val armTarget = Regex("""(?i)(?<![a-z])(?:mali|immortalis|panvk|panfrost)(?![a-z])""")
    private val qualcommTarget = Regex("""(?i)(?<![a-z])(?:turnip|adreno|qualcomm)(?![a-z])""")

    // Community labels are untrusted descriptions. Use explicit vendor names to rule
    // out impossible combinations, never to positively identify a matching archive.
    internal fun conflictsWithGpu(driver: String, profile: DeviceProfile): Boolean {
        if (driver.length !in 1..600) return false
        return (profile.otherGpu && qualcommTarget.containsMatchIn(driver)) ||
            ((profile.adrenoGeneration != null || profile.otherGpu && !profile.mali) && armTarget.containsMatchIn(driver))
    }

    fun advice(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile): Advice {
        val name = asset.name
        val title = "${release.title} ${release.tag}"
        if (release.sourceRepo.equals(DriverCatalog.PANVK, true)) {
            if (!panPackage.matches(name)) return Advice(Match.OTHER, msg(R.string.format_other))
            if (profile.adrenoGeneration != null || profile.otherGpu && !profile.mali)
                return Advice(Match.MISMATCH, msg(R.string.panvk_target))
            val spec = requireNotNull(DownloadPolicy.requirement(release.sourceRepo, name))
            return Advice(Match.EXPERIMENTAL, msg(R.string.panvk_requires, msg(spec.description)))
        }
        val curated = DriverCatalog.curated.any { it.repo.equals(release.sourceRepo, true) }
        if ((profile.otherGpu || profile.legacyAdreno) && (curated || qualcommTarget.containsMatchIn(name) ||
                model.containsMatchIn(name) || family.containsMatchIn(name))) {
            return Advice(Match.MISMATCH, msg(R.string.adreno_only, profile))
        }
        if (armTarget.containsMatchIn(name) || !curated && armTarget.containsMatchIn(title)) {
            if (profile.adrenoGeneration != null || profile.otherGpu && !profile.mali)
                return Advice(Match.MISMATCH, msg(R.string.arm_only))
            return Advice(Match.UNKNOWN, msg(R.string.arm_requirements))
        }
        // The standard DroidDeck ZIP contains nested Android and Linux drivers.
        // Only the separate Emu archive has an AdrenoTools manifest at the root.
        if (DriverCatalog.isDroidDeck(release.sourceRepo)) {
            return if (droidDeckEmulator.matches(name)) {
                Advice(Match.UNKNOWN, msg(R.string.emulator_package))
            } else Advice(Match.OTHER, msg(R.string.droiddeck_nested))
        }
        if (otherPlatform.containsMatchIn(name) || (otherPlatform.containsMatchIn(title) &&
                !name.contains("android", true) && !title.contains("android", true))) {
            return Advice(Match.OTHER, msg(R.string.platform_warning))
        }
        if (release.sourceRepo.equals(DriverCatalog.MESA_LIBRARY, true)) return Advice(Match.UNKNOWN,
            msg(R.string.raw_vulkan))
        if (DriverCatalog.isManual(release.sourceRepo)) return reviewSpecialist(release, name, profile)
        val generation = profile.adrenoGeneration
            ?: return Advice(Match.UNKNOWN, msg(R.string.gpu_check))
        val gpu = profile.label.removePrefix("Adreno ").toIntOrNull()
        fun repo(value: String) = release.sourceRepo.equals(value, true)
        val mismatch = Advice(Match.MISMATCH, msg(R.string.target_differs, profile))
        val manual = Advice(Match.UNKNOWN, msg(R.string.model_specific))
        val mixed = release.originalAssetCount > 1 || release.assets.size > 1
        val isTest = DownloadPolicy.needsReview(release, asset) ||
            repo("whitebelyash/AdrenoToolsDrivers")
        fun supported(match: Match, explanation: UiMessage): Advice =
            if (isTest) Advice(Match.EXPERIMENTAL, msg(R.string.test_variant, explanation))
            else Advice(match, explanation)
        // A release may bundle multiple platforms and models. A sibling’s hints never apply to this file.
        val fileSpecific = hasTarget(name)
        val hints = if (fileSpecific) name else if (!mixed) title else ""
        val source = if (fileSpecific) msg(R.string.hint_filename) else msg(R.string.hint_release)
        val models = model.findAll(hints).map { it.groupValues[1].toInt() }.toSet()
        val families = family.findAll(hints).map { (it.groupValues[1] + it.groupValues[2]).toInt() }.toSet()
        // A creator's focus is a fallback, never stronger than an explicit incompatible target.
        if (repo(DriverCatalog.DUO) || repo(DriverCatalog.VAUZI) || repo(DriverCatalog.BANNER)) {
            if (models.isNotEmpty() && gpu !in models) {
                return if (gpu == null && models.any { it / 100 == generation }) manual else mismatch
            }
            if (models.isEmpty() && families.isNotEmpty() && generation !in families) return mismatch
        }
        when {
            repo(DriverCatalog.ARMS) -> return Advice(Match.UNKNOWN, msg(R.string.armsx2))
            repo(DriverCatalog.DUO) -> return when (gpu) {
                722 -> supported(Match.EXACT, msg(R.string.duo_target))
                null -> if (generation == 7) manual else mismatch
                else -> mismatch
            }
            repo(DriverCatalog.VAUZI) -> return when (gpu) {
                710, 720, 722 -> Advice(Match.EXPERIMENTAL, msg(R.string.vauzi_target))
                null -> if (generation == 7) manual else mismatch
                else -> mismatch
            }
            repo(DriverCatalog.BANNER) -> return when {
                name.contains("710-720-test", true) -> when {
                    gpu == null && generation == 7 -> manual
                    gpu == 710 || gpu == 720 || gpu == 722 -> Advice(Match.EXPERIMENTAL, msg(R.string.banner_test))
                    else -> mismatch
                }
                name.contains("8g2-oneui", true) -> when {
                    gpu == null && generation == 7 -> manual
                    gpu == 740 -> Advice(Match.EXPERIMENTAL, msg(R.string.one_ui))
                    else -> mismatch
                }
                name.contains("a8xx", true) -> if (generation == 8) supported(Match.FAMILY, msg(R.string.banner_8)) else mismatch
                name.contains("banners-aio", true) -> supported(Match.UNIVERSAL, msg(R.string.banner_all))
                else -> Advice(Match.UNKNOWN, msg(R.string.banner_notes))
            }
        }
        return when {
            gpu != null && gpu in models -> supported(Match.EXACT, msg(R.string.hint_gpu, source, gpu))
            models.any { it / 100 == generation } -> if (gpu == null) manual else mismatch
            generation in families -> supported(Match.FAMILY, msg(R.string.hint_family, source, generation))
            models.isNotEmpty() || families.isNotEmpty() -> mismatch
            unified.containsMatchIn(hints) && generation in 6..8 ->
                supported(Match.UNIVERSAL, msg(R.string.hint_unified, source))
            repo(DriverCatalog.FAUX) && generation in 6..8 ->
                supported(Match.FAMILY, msg(R.string.faux_gpu))
            isTest -> Advice(Match.EXPERIMENTAL, msg(R.string.manual_variant))
            mixed -> Advice(Match.UNKNOWN, msg(R.string.several_files))
            repo(DownloadPolicy.PURPLE) && release.originalAssetCount == 1 -> {
                val supportedFamilies = purpleSupport.findAll(release.notes).singleOrNull()?.groupValues?.get(1)
                when {
                    supportedFamilies == null -> Advice(Match.UNKNOWN, msg(R.string.no_model))
                    supportedFamilies.contains("A${generation}XX", true) ->
                        Advice(Match.UNIVERSAL, msg(R.string.hint_unified, msg(R.string.hint_release)))
                    else -> mismatch
                }
            }
            else -> Advice(Match.UNKNOWN, msg(R.string.no_model))
        }
    }

    // Only surface the known Android packaging patterns. Neither a tag nor a filename
    // can promote these specialised builds into the unattended download path.
    private val turnipZ = Regex("""Turnip-?Z-v?\d+\.\d+\.\d+(?:-Mesa-[\d.]+)?\.zip""", RegexOption.IGNORE_CASE)
    private val apex = Regex("""Balemuni_Apex_(?:v\d+_)?(Ultimate_SD8Gen2|Universal(?:_AllAdreno)?)\.zip""", RegexOption.IGNORE_CASE)
    private val peanuts = Regex("""Turnip(?:-Peanuts)?[-_](A6xx[-_]A7xx|A8xx)[-_][A-Za-z0-9._-]+\.zip""", RegexOption.IGNORE_CASE)
    private fun reviewSpecialist(release: DriverRelease, name: String, profile: DeviceProfile): Advice {
        val other = Advice(Match.OTHER, msg(R.string.unrecognised))
        val mismatch = Advice(Match.MISMATCH, msg(R.string.build_mismatch, profile))
        val gen = profile.adrenoGeneration
        val gpu = profile.label.removePrefix("Adreno ").toIntOrNull()
        fun review(reason: UiMessage) = Advice(Match.EXPERIMENTAL, reason)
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
                    early -> review(msg(R.string.z_early))
                    else -> review(msg(R.string.z_target))
                }
            }
            release.sourceRepo.equals(DriverCatalog.APEX, true) -> {
                if (name.equals("Balemuni.s_turnip_mesa26.1.6.zip", true))
                    return review(msg(R.string.balemuni_older))
                val variant = apex.matchEntire(name)?.groupValues?.get(1) ?: return other
                val ultimate = variant.startsWith("Ultimate", true)
                when {
                    ultimate && ((gpu != null && gpu != 740) || (gen != null && gen != 7)) -> mismatch
                    ultimate -> review(msg(R.string.apex_ultimate))
                    else -> review(msg(R.string.apex_universal))
                }
            }
            release.sourceRepo.equals(DriverCatalog.PEANUTS, true) -> {
                val variant = peanuts.matchEntire(name)?.groupValues?.get(1) ?: return other
                val eight = variant.equals("A8xx", true)
                when {
                    gen != null && (if (eight) gen != 8 else gen !in 6..7) -> mismatch
                    eight -> review(msg(R.string.peanuts_eight))
                    else -> review(msg(R.string.peanuts_legacy))
                }
            }
            else -> other
        }
    }

    fun match(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile) = advice(release, asset, profile).match

    fun isAssetRecommended(release: DriverRelease, asset: DriverAsset, profile: DeviceProfile) =
        match(release, asset, profile) !in setOf(Match.OTHER, Match.MISMATCH)

    internal data class Selection(val releases: List<DriverRelease>, val matches: List<DriverRelease>)

    /** Keep expensive evidence checks outside text edits, chip toggles and scrolling. */
    internal class Catalog(
        releases: List<DriverRelease>,
        profile: DeviceProfile,
        private val sdk: Int = Build.VERSION.SDK_INT,
        hasArm64: Boolean = Build.SUPPORTED_64_BIT_ABIS?.contains("arm64-v8a") ?: true,
    ) {
        private class File(val asset: DriverAsset, val match: Match, val supported: Boolean) {
            val suggested = supported && (match == Match.EXACT || match == Match.FAMILY || match == Match.UNIVERSAL)
        }

        // A newer visible release or the stable filter can make a whole row unnecessary.
        // Resolve each row once, after those checks, so later searches can still use it.
        private val rows = releases.map { release ->
            release to lazy {
                release.assets.map { file ->
                    File(file, match(release, file, profile),
                        DownloadPolicy.requirement(release.sourceRepo, file.name)?.met(sdk, hasArm64) != false)
                }
            }
        }

        fun select(
            stable: Boolean, recommended: Boolean, latest: Boolean, query: String = "",
            filter: Match? = null, unattended: Boolean = false,
        ): Selection {
            val results = mutableListOf<DriverRelease>()
            val matches = mutableListOf<DriverRelease>()
            val shown = mutableSetOf<String>()
            for ((release, files) in rows) {
                if (stable && release.prerelease || latest && release.sourceRepo in shown) continue
                val all = query.isEmpty() || release.title.contains(query, true) || release.sourceName.contains(query, true) ||
                    release.tag.contains(query, true) || release.sourceRepo.contains(query, true)
                val visible = files.value.filter { file ->
                    file.match != Match.OTHER && (filter == null || filter == file.match) &&
                        (!recommended || file.match != Match.MISMATCH && file.supported) &&
                        (all || file.asset.name.contains(query, true)) &&
                        (!unattended || DownloadPolicy.automatic(release, file.asset, file.match, sdk))
                }
                if (visible.isEmpty()) continue
                if (latest) shown += release.sourceRepo
                val row = if (visible.size == release.assets.size) release else release.copy(
                    assets = visible.map { it.asset },
                    originalAssetCount = maxOf(release.originalAssetCount, release.assets.size),
                )
                results += row
                // Limit to the same rows as the current search. Never silently show an older tag.
                val suggested = visible.filter { it.suggested }
                if (suggested.isNotEmpty()) matches += if (suggested.size == visible.size) row
                    else row.copy(assets = suggested.map { it.asset },
                        originalAssetCount = maxOf(release.originalAssetCount, release.assets.size))
            }
            return Selection(results, matches)
        }
    }

    fun gpuMatches(
        releases: List<DriverRelease>, profile: DeviceProfile, sdk: Int = Build.VERSION.SDK_INT,
        hasArm64: Boolean = Build.SUPPORTED_64_BIT_ABIS?.contains("arm64-v8a") ?: true,
    ) = Catalog(releases, profile, sdk, hasArm64).select(false, false, false).matches

    fun eligible(
        releases: List<DriverRelease>, profile: DeviceProfile, stable: Boolean, recommended: Boolean,
        latest: Boolean, query: String = "", unattended: Boolean = false, filter: Match? = null,
        sdk: Int = Build.VERSION.SDK_INT,
        hasArm64: Boolean = Build.SUPPORTED_64_BIT_ABIS?.contains("arm64-v8a") ?: true,
    ) = Catalog(releases, profile, sdk, hasArm64).select(stable, recommended, latest, query, filter, unattended).releases
}
