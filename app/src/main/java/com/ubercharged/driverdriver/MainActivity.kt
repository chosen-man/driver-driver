package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.work.*
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: AppPreferences
    private var mode by mutableStateOf<AppMode?>(null)
    private var replayTour by mutableStateOf(false)
    private var showDroidDeckMove by mutableStateOf(false)
    private var guideRun by mutableIntStateOf(0)
    private var completedTours by mutableStateOf(emptySet<String>())
    private var sharedGame by mutableStateOf(false)
    private var guideEntry: SavedDriver?
        get() = session.guide.value
        set(value) { session.guide.value = value }

    private fun chooseMode(choice: AppMode) {
        preferences.chooseMode(choice)
        mode = choice
        replayTour = choice.name in completedTours && preferences.tourStep(choice) != null
        if (sharedGame) closeSharedReport()
    }

    private fun closeSharedReport() {
        sharedGame = false
        session.closeShared()
    }

    private fun startWalkthrough() {
        preferences.saveTour(requireNotNull(mode), TourStep.INTRO.name, null)
        guideRun++
        replayTour = true
    }

    private lateinit var authStore: GitHubAuthStore
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var detectedDeviceProfile: DeviceProfile
    private var uiState by mutableStateOf(DriverUiState())
    private lateinit var library: DriverLibrary
    private val work by lazy { WorkManager.getInstance(applicationContext) }
    private var depth by mutableIntStateOf(1)
    private var compare by mutableStateOf<DriverRelease?>(null)
    private val forgottenMessage get() = getString(R.string.forgotten)
    private var undo by mutableStateOf<SavedDriver?>(null)
    private var savedByKey by mutableStateOf<Map<String, SavedDriver>>(emptyMap())
    private var savedUrls by mutableStateOf<Set<String>>(emptySet())
    private var checks by mutableStateOf<Map<String, FileCheck>>(emptyMap())
    private var deepScan by mutableStateOf(false)
    private var libraryReady by mutableStateOf(false)
    private var transfersReady by mutableStateOf(false)
    private var folderReady by mutableStateOf<Boolean?>(null)
    private var folderCheck: Job? = null

    private fun writableFolder(uri: Uri): String {
        checkDestinationVolume(uri)
        if (uri.isDownloadsFolder()) return DOWNLOADS_LABEL
        val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, uri)
        if (root == null || !root.isDirectory || !root.canRead() || !root.canWrite()) fail(msg(R.string.choose_writable))
        return root.name ?: getString(R.string.selected_folder)
    }

    private fun checkDownloadFolder() {
        folderCheck?.cancel()
        val folder = preferences.destinationUri
        if (folder == null) {
            uiState = uiState.copy(destinationProblem = null)
            folderReady = false
            return
        }
        folderReady = null
        folderCheck = activityScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { writableFolder(folder) } }
            if (isActive && folder == preferences.destinationUri) {
                val issue = (result.exceptionOrNull() as? Exception)?.storageIssue()
                uiState = withFolderStatus(uiState, result.isSuccess, issue?.let { msg(it.label) })
                folderReady = result.isSuccess
            }
        }
    }

    private var inspection: Job? = null
    private var links = emptyMap<String, String>()

    private fun inspectFiles(rows: List<SavedDriver>, deep: Boolean) {
        inspection?.cancel()
        deepScan = deep
        val linked = rows.filter { it.documentUri != null }
        val previous = checks
        checks = previous.filterKeys { it in links }
        inspection = activityScope.launch {
            try {
                checks = withContext(Dispatchers.IO) {
                    linked.associate { entry ->
                        if (!isActive) throw CancellationException()
                        val key = entry.asset.archiveKey
                        key to checkArchive(this@MainActivity, entry, deep || previous[key]?.problem == true) { !isActive }
                    }
                }
            } finally {
                if (isActive) deepScan = false
            }
        }
    }

    private fun relink(key: String, uri: Uri) {
        runTask({
            val entry = library.all().singleOrNull { it.asset.archiveKey == key }
                ?: fail(msg(R.string.record_changed))
            if (entry.checksum == null) fail(msg(R.string.missing_hash))
            if (uri.scheme != "content") fail(msg(R.string.unreadable_file))
            val health = checkArchive(this, entry.copy(documentUri = uri.toString()))
            if (health == FileCheck.DISCONNECTED) fail(msg(health.label))
            if (health == FileCheck.MISSING || health == FileCheck.UNREADABLE) fail(msg(R.string.unreadable_file))
            if (!health.verified()) fail(msg(R.string.relink_differs))
            if (entry.documentUri == uri.toString()) fail(msg(R.string.relink_same))
            val alreadyGranted = contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                library.relink(entry, uri.toString())
            } catch (error: Exception) {
                if (!alreadyGranted) releaseReadGrant(uri)
                throw error
            }
            if (entry.relinked) entry.documentUri?.let { releaseReadGrant(it.toUri()) }
        }, R.string.unavailable_file) {
            uiState = uiState.copy(message = getString(R.string.relinked))
        }
    }

    private fun releaseReadGrant(uri: Uri) {
        runCatching { contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private fun <T> runTask(
        action: () -> T,
        @androidx.annotation.StringRes fallback: Int = R.string.operation_failed,
        success: (T) -> Unit,
    ): Job = activityScope.launch {
        try {
            val result = withContext(Dispatchers.IO) { action() }
            success(result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            uiState = uiState.copy(message = render(failure.userMessage(fallback)))
        }
    }

    private fun io(@androidx.annotation.StringRes fallback: Int = R.string.operation_failed, action: () -> String) =
        runTask(action, fallback) { message ->
            uiState = uiState.copy(message = message)
        }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("tab", selectedTab.name)
        guideEntry?.let {
            outState.putString("guideArchive", it.asset.archiveKey)
            outState.putString("guideDownload", it.savedAt)
        }
        outState.putBoolean("sharedGame", sharedGame)
        outState.putBoolean("pinnedOnly", pinnedOnly)
        outState.putString("search",uiState.searchQuery)
        super.onSaveInstanceState(outState)
    }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appUpdates get() = (application as DriverDriverApp).appUpdates
    private val login get() = (application as DriverDriverApp).signIn
    private var showLogin by mutableStateOf(false)
    private var loginStatus by mutableStateOf(LoginStatus())
    private var refreshAfterLogin=false
    private var pinnedOnly by mutableStateOf(false)
    private var selectedTab by mutableStateOf(Destination.DRIVERS)
    private val session by viewModels<GameSession>()
    private var editingDriver: SavedDriver?
        get() = session.draft.value
        set(value) { session.draft.value = value }
    private var releaseDetails by mutableStateOf<DriverRelease?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = AppPreferences(this)
        mode = preferences.initialMode()
        completedTours = preferences.completedTours
        replayTour = mode?.let { it.name in completedTours && preferences.tourStep(it) != null } == true
        sharedGame = savedInstanceState?.getBoolean("sharedGame") == true && session.isShared
        library = (application as DriverDriverApp).library
        authStore = GitHubAuthStore(this)
        detectedDeviceProfile = DeviceProfile("Detecting device…", null)
        deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
        uiState = uiState.copy(
            destinationName = preferences.destinationName?.let(::folderDisplayName),
            autoUpdate = preferences.autoUpdate,
            recommendedOnly = preferences.recommendedOnly,
            mostRecentOnly = preferences.mostRecentOnly,
            deviceProfile = deviceProfile.label,
            githubUser = authStore.userName,
            themeMode = preferences.themeMode,
            accentColor = preferences.accentColor,
            ramboMode = preferences.ramboMode,
            console = preferences.console,
            stableOnly = preferences.stableOnly,
            wifiOnly = preferences.wifiOnly,
            library = library.entries.value,
            lastChecked = preferences.lastCatalogCheck,
            message = library.error()?.let(::render),
        )
        pinnedOnly = savedInstanceState?.getBoolean("pinnedOnly") ?: false
        selectedTab = Destination.entries.firstOrNull { it.name == savedInstanceState?.getString("tab") } ?: Destination.DRIVERS
        uiState=uiState.copy(searchQuery=savedInstanceState?.getString("search").orEmpty())
        val guideKey = savedInstanceState?.getString("guideArchive").takeIf { guideEntry == null }
        val guideDownload = savedInstanceState?.getString("guideDownload")
        activityScope.launch {
            val restored = withContext(Dispatchers.IO) { library.all() }
            // An external picker or emulator can outlive our process. Reopen only the same download.
            if (guideKey != null && guideEntry == null) {
                guideEntry = restored.singleOrNull {
                    it.asset.archiveKey == guideKey && it.savedAt == guideDownload && it.documentUri != null
                }
            }
            library.entries.collect { rows ->
                savedByKey = rows.associateBy { it.asset.archiveKey }
                savedUrls = rows.map { it.asset.downloadUrl }.toSet()
                val current = rows.mapNotNull { entry -> entry.documentUri?.let { entry.asset.archiveKey to it } }.toMap()
                if (links != current) {
                    checks = checks.filterKeys { links[it] != null && links[it] == current[it] }
                    links = current
                    inspectFiles(rows, false)
                }
                uiState = uiState.copy(library = rows, message = library.error()?.let(::render) ?: uiState.message)
                libraryReady = true
            }
        }
        val seen=mutableSetOf<java.util.UUID>()
        var initial=true
        work.getWorkInfosByTagLiveData("archives").observe(this) { jobs ->
            val progress = jobs.filterNot { it.state.isFinished }.mapNotNull { job ->
                val url = job.tags.firstOrNull { it.startsWith("https://") } ?: return@mapNotNull null
                url to job.progress.getLong("bytes", 0)
            }.toMap()
            uiState = uiState.copy(downloadingUrls = progress.keys, downloadProgress = progress)
            val finished=jobs.filter { it.state.isFinished && seen.add(it.id) }
            if (!initial) {
                val result = finished.firstOrNull { it.state == WorkInfo.State.FAILED } ?: finished.lastOrNull()
                if (result != null) {
                    val success = result.state == WorkInfo.State.SUCCEEDED
                    val guided = mode?.showTour(completedTours, replayTour) == true
                    if (!success || !guided && mode != AppMode.SIMPLE) {
                        uiState = uiState.copy(message = result.outputData.getString("message") ?: getString(R.string.cancelled))
                    }
                    if (!success) checkDownloadFolder()
                }
            }
            transfersReady = true
            initial=false
        }
        activityScope.launch {
            login.state.collect { status ->
                loginStatus=status
                if(status.busy) {
                    uiState=uiState.copy(githubAuthBusy=true,githubDeviceCode=status.code)
                } else if(status.message!=null) {
                    uiState=uiState.copy(githubUser=status.user ?: uiState.githubUser,githubAuthBusy=false,
                        githubDeviceCode = null, message = render(status.message))
                    showLogin=status.failed
                    if(status.user!=null) {
                        login.acknowledge()
                        if(uiState.loadingState==LoadingState.LOADING) refreshAfterLogin=true else refreshCatalog()
                    }
                }
            }
        }
        setContent {
            DriverDriverTheme(uiState.themeMode, uiState.accentColor, uiState.ramboMode, uiState.console) {
                CompositionLocalProvider(LocalArchiveChecks provides checks) { DriverDriverScreen() }
            }
        }
        activityScope.launch {
            detectedDeviceProfile = withContext(Dispatchers.Default) { DeviceAdvisor.detect() }
            deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
            preferences.configureCreators(detectedDeviceProfile)
            showDroidDeckMove = preferences.showDroidDeckMove
            uiState = uiState.copy(deviceProfile = deviceProfile.label,sources=allConfiguredSources())
            refreshCatalog(startup = true)
        }
    }

    private fun allConfiguredSources(): List<DriverSource> {
        val enabled = preferences.enabledRepos
        val custom = preferences.customRepos.map { repo ->
            DriverSource(
                repo = repo,
                displayName = repo.substringBefore('/'),
                custom = true,
            )
        }
        return (DriverCatalog.curated + custom).distinctBy { it.repo.lowercase() }.map { it.copy(enabled = it.repo in enabled) }
    }

    private fun refreshCatalog(only: Set<String>? = null, startup: Boolean = false) {
        if (uiState.loadingState == LoadingState.LOADING) return
        uiState = uiState.copy(loadingState = LoadingState.LOADING)
        activityScope.launch {
            val configured = allConfiguredSources()
            val enabledSources = DriverCatalog.enabledSources(configured)
            val requestRepos = enabledSources.map { it.repo }.toSet()
            val requested = only?.intersect(requestRepos) ?: requestRepos
            try {
                val token = withContext(Dispatchers.IO) { authStore.token() }
                if (token==null && uiState.githubUser!=null) uiState=uiState.copy(githubUser=null,message=getString(R.string.signin_again))
                val client = GitHubClient(token, this@MainActivity).also { it.depth=depth }
                if (uiState.releases.isEmpty() && only == null) {
                    val saved = withContext(Dispatchers.IO) { client.loadSavedCatalog(enabledSources) }
                    if (saved.releases.isNotEmpty()) uiState = uiState.copy(
                        sources = mergeSources(allConfiguredSources(), saved.sources),
                        releases = saved.releases,
                    )
                    if (startup && client.canReuseSavedCatalog(saved, preferences.lastCatalogCheck)) {
                        uiState = uiState.copy(loadingState = LoadingState.READY)
                        return@launch
                    }
                }
                val snapshot = withContext(Dispatchers.IO) {
                    client.loadCatalog(enabledSources.filter { it.repo in requested })
                }
                val enabled = preferences.enabledRepos
                if (client.sessionExpired && !refreshAfterLogin && authStore.userName == null) {
                    uiState = uiState.copy(githubUser = null, message = getString(R.string.signin_again))
                }
                if (requested.isNotEmpty() && requested == enabled && snapshot.failures.isEmpty()) {
                    preferences.lastCatalogCheck = Instant.now().toString()
                }
                uiState = uiState.copy(
                    loadingState = LoadingState.READY,
                    sources = mergeSources(allConfiguredSources(), snapshot.sources),
                    releases = DriverCatalog.mergeReleases(uiState.releases, snapshot, requested, enabled),
                    rateLimitRemaining = snapshot.rateLimitRemaining,
                    sourceErrors = ((uiState.sourceErrors - requested) + snapshot.failures).filterKeys { it in enabled },
                    lastChecked = preferences.lastCatalogCheck,
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                uiState = uiState.copy(
                    loadingState = LoadingState.ERROR,
                    sources = allConfiguredSources(),
                    message = render(error.catalogProblem().message),
                )
            } finally {
                if(isActive && refreshAfterLogin) { refreshAfterLogin=false; refreshCatalog() }
                else if (isActive) refreshIfEnabledSourcesChanged(requestRepos)
            }
        }
    }

    private fun mergeSources(
        configured: List<DriverSource>,
        hydrated: List<DriverSource>,
    ): List<DriverSource> {
        val hydratedByRepo = hydrated.associateBy { it.repo }
        val previousByRepo = uiState.sources.associateBy { it.repo }
        return configured.map { source ->
            (hydratedByRepo[source.repo] ?: previousByRepo[source.repo] ?: source)
                .copy(enabled = source.enabled)
        }.sortedByDescending { it.stars }
    }

    private fun refreshIfEnabledSourcesChanged(requestRepos: Set<String>) {
        val currentRepos = DriverCatalog.enabledSources(allConfiguredSources()).map { it.repo }.toSet()
        if (currentRepos != requestRepos) refreshCatalog()
    }

    private fun useDestination(uri: Uri) {
        runTask({
            val name = writableFolder(uri)
            if (!uri.isDownloadsFolder()) contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            name
        }, R.string.choose_writable) { name ->
            folderCheck?.cancel()
            folderReady = true
            preferences.selectDestination(uri, name)
            uiState = uiState.copy(
                destinationName = folderDisplayName(name), destinationProblem = null,
                message = if (mode == AppMode.SIMPLE || mode?.showTour(completedTours, replayTour) == true) null else getString(R.string.save_destination, folderDisplayName(name)),
            )
            if (!deepScan) inspectFiles(uiState.library, false)
        }
    }

    private fun setAutoUpdate(enabled: Boolean) {
        if (enabled && folderReady != true) {
            uiState = uiState.copy(message = uiState.destinationProblem?.let { render(it) } ?: getString(R.string.auto_needs_folder))
            return
        }
        preferences.autoUpdate = enabled
        uiState = uiState.copy(autoUpdate = enabled)
        if (enabled) UpdateScheduler.schedule(this) else UpdateScheduler.cancel(this)
    }

    private fun toggleSource(source: DriverSource) {
        val enabled = preferences.enabledRepos.toMutableSet()
        if (source.repo in enabled) enabled -= source.repo else enabled += source.repo
        preferences.enabledRepos = enabled
        if (source.repo == DriverCatalog.DROID) dismissDroidDeckMove()
        uiState = uiState.copy(
            sources = uiState.sources.map { if (it.repo == source.repo) it.copy(enabled = it.repo in enabled) else it },
            sourceErrors = uiState.sourceErrors.filterKeys { it in enabled },
        )
        if(source.repo in enabled) refreshCatalog(setOf(source.repo))
    }

    private fun addCustomSource(repo: String): Boolean {
        val normalized = repo.trim().removePrefix("https://github.com/").removeSuffix("/")
        if (DriverCatalog.retired(normalized)) {
            uiState = uiState.copy(message = getString(R.string.archived_summary))
            return true
        }
        if (!DriverCatalog.isValidRepo(normalized)) {
            uiState = uiState.copy(message = getString(R.string.repo_format))
            return false
        }
        if (allConfiguredSources().any { it.repo.equals(normalized,true) }) {
            uiState=uiState.copy(message=getString(R.string.already_listed))
            return true
        }
        preferences.rule(normalized, "Notify")
        preferences.customRepos = preferences.customRepos + normalized
        preferences.enabledRepos = preferences.enabledRepos + normalized
        refreshCatalog(setOf(normalized))
        return true
    }

    private var pendingArchive by mutableStateOf<ArchiveRequest?>(null)

    private fun archiveRequest(
        release: DriverRelease, asset: DriverAsset, force: Boolean = false, game: Boolean = false, guided: Boolean = false,
    ): ArchiveRequest {
        val previous = savedByKey[asset.archiveKey]
        val entry = SavedDriver(asset, release.sourceRepo.substringBefore('/'), release.title, release.htmlUrl,
            documentUri = previous?.documentUri, verdict = previous?.verdict ?: DriverVerdict.UNTESTED)
        return ArchiveRequest(entry, release, force, game, guided)
    }

    private fun assessment(request: ArchiveRequest): ArchiveReview {
        val stale = uiState.loadingState != LoadingState.READY || request.release?.sourceRepo in uiState.sourceErrors
        val asset = request.entry.asset
        return reviewArchive(request, deviceProfile, detectedDeviceProfile, android.os.Build.VERSION.SDK_INT,
            "arm64-v8a" in android.os.Build.SUPPORTED_64_BIT_ABIS, stale,
            changed = asset.downloadUrl in savedUrls && savedByKey[asset.archiveKey] == null)
    }

    private fun reviewSaved(entry: SavedDriver) {
        val release = uiState.releases.firstOrNull { row -> row.assets.any { it.archiveKey == entry.asset.archiveKey } }
        pendingArchive = ArchiveRequest(entry, release, force = true)
    }

    private fun queueArchive(request: ArchiveRequest) {
        if (!libraryReady || library.error() != null) {
            uiState = uiState.copy(message = getString(if (libraryReady) R.string.restore_before else R.string.checking_setup))
            return
        }
        val assessment = assessment(request)
        if (assessment.blocked != null) {
            pendingArchive = request
            return
        }
        val asset = request.entry.asset
        val confirmedGpu = if (uiState.loadingState == LoadingState.READY &&
            request.release?.sourceRepo !in uiState.sourceErrors)
            confirmedGpuForEden(request.release, asset, detectedDeviceProfile, android.os.Build.VERSION.SDK_INT) else null
        val entry = SavedDriver(asset, requireNotNull(assessment.repo).substringBefore('/'),
            request.entry.releaseTitle, request.entry.releaseUrl, confirmedGpu = confirmedGpu)
        val force = request.force || request.entry.fromBackup || request.release == null ||
            uiState.loadingState != LoadingState.READY || request.release.sourceRepo in uiState.sourceErrors
        val destination = preferences.destinationUri
        if (destination == null || folderReady != true) {
            uiState = uiState.copy(message = uiState.destinationProblem?.let { render(it) }
                ?: if (uiState.ramboMode) getString(R.string.no_extraction) else getString(R.string.need_folder))
            return
        }
        if (asset.downloadUrl in uiState.downloadingUrls) return
        val payload = DriverLibrary.encode(entry).toString()
        if (payload.toByteArray().size + destination.toString().toByteArray().size > 4000) {
            uiState=uiState.copy(message=getString(R.string.archive_too_long))
            return
        }
        val request=OneTimeWorkRequestBuilder<ArchiveWorker>()
            .setInputData(workDataOf("folder" to destination.toString(),"entry" to payload,"force" to force))
            .addTag("archives").addTag(asset.downloadUrl).build()
        work.enqueueUniqueWork(asset.downloadUrl,ExistingWorkPolicy.KEEP,request)
    }

    private var mediaRefresh: Job? = null
    private var refreshDestination = false
    private var refreshLibrary = false
    private val mediaChanges = MediaChangeReceiver { volume, mounted ->
        val folder = preferences.destinationUri?.affectedByStorageChange(volume) == true
        val linked = links.filterValues { it.toUri().affectedByStorageChange(volume) }.keys
        if (folder || linked.isNotEmpty()) {
            if (!mounted) {
                // Stop offering a stale destination immediately. Do not wait for a transfer to fail.
                if (folder) {
                    folderCheck?.cancel()
                    folderReady = false
                    uiState = withFolderStatus(uiState, false, msg(R.string.storage_unavailable))
                }
                if (linked.isNotEmpty()) {
                    inspection?.cancel()
                    deepScan = false
                    checks = checks + linked.associateWith { FileCheck.DISCONNECTED }
                }
            }
            // Eject/unmount/remove can arrive in a burst. Coalesce them and re-read only
            // from our existing grants. A newly attached volume does not grant access.
            refreshDestination = refreshDestination || folder
            refreshLibrary = refreshLibrary || linked.isNotEmpty()
            mediaRefresh?.cancel()
            mediaRefresh = activityScope.launch {
                delay(450)
                if (refreshDestination) checkDownloadFolder()
                if (refreshLibrary && !deepScan) inspectFiles(uiState.library, false)
                refreshDestination = false
                refreshLibrary = false
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(this, mediaChanges, mediaChanges.filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(mediaChanges)
        mediaRefresh?.cancel()
        refreshDestination = false
        refreshLibrary = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        appUpdates.refresh()
        uiState = uiState.copy(githubUser = authStore.userName)
        login.resume()
        checkDownloadFolder()
        if (!deepScan) inspectFiles(uiState.library, false)
    }

    override fun onDestroy() {

        activityScope.cancel()
        super.onDestroy()
    }

    private fun openDriver(entry: SavedDriver, share: Boolean) {
        runTask({
            checkArchive(this, entry)
        }) { result ->
            if (savedByKey[entry.asset.archiveKey] != entry) return@runTask
            checks = checks + (entry.asset.archiveKey to result)
            if (result.problem) {
                uiState = uiState.copy(message = getString(R.string.file_problem, getString(result.label)))
                return@runTask
            }
            val uri = entry.documentUri?.toUri() ?: return@runTask
            if (!share) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/zip")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                    .onFailure { uiState = uiState.copy(message = getString(R.string.no_opener)) }
                return@runTask
            }
            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(entry.asset.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, getString(R.string.open_with))) }.onFailure {
                uiState = uiState.copy(message = getString(R.string.no_share))
            }
        }
    }

    private fun setRecommendedOnly(enabled: Boolean) {
        preferences.recommendedOnly = enabled
        uiState = uiState.copy(recommendedOnly = enabled)
    }

    private fun setMostRecentOnly(enabled: Boolean) {
        preferences.mostRecentOnly = enabled
        uiState = uiState.copy(mostRecentOnly = enabled)
    }

    private fun setGpuGenerationOverride(generation: Int?) {
        preferences.gpuGenerationOverride = generation
        deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, generation)
        uiState = uiState.copy(deviceProfile = deviceProfile.label)
    }

    private fun beginGitHubSignIn() {
        showLogin=true
        if(!loginStatus.busy) login.start()
    }

    private fun signOutGitHub() {
        login.acknowledge()
        authStore.clear()
        uiState = uiState.copy(githubUser = null, message = getString(R.string.signed_out))
        if (uiState.loadingState == LoadingState.LOADING) refreshAfterLogin = true else refreshCatalog()
    }

    private fun openNotificationSettings() {
        runCatching {
            startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
        }.onFailure { uiState = uiState.copy(message = getString(R.string.manage_alerts)) }
    }

    private fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        uiState = uiState.copy(themeMode = mode)
    }

    private fun setAccentColor(color: AccentColor) {
        preferences.accentColor = color
        uiState = uiState.copy(accentColor = color)
    }

    private fun setConsole(choice: ConsoleTheme) {
        preferences.console = choice
        uiState = uiState.copy(console = choice)
    }

    private fun setRamboMode(enabled: Boolean) {
        preferences.ramboMode = enabled
        uiState = uiState.copy(ramboMode = enabled)
    }

    private fun openStudio() {
        openWebLink(STUDIO_URL)
    }

    private fun saveLibraryEntry(entry: SavedDriver, keepNotes: Boolean = false, onSaved: () -> Unit = {}): Job =
        runTask({ library.save(entry, keepNotes) }) {
            onSaved()
            uiState = uiState.copy(message = getString(R.string.library_saved))
        }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun DriverDriverScreen() {
        var choosingMode by rememberSaveable { mutableStateOf(false) }
        if (mode == null || choosingMode) {
            androidx.activity.compose.BackHandler(choosingMode) { choosingMode = false }
            ModeWelcome { choice ->
                choosingMode = false
                chooseMode(choice)
            }
            return
        }
        val activeMode = requireNotNull(mode)
        val simple = activeMode == AppMode.SIMPLE
        val tour = activeMode.showTour(completedTours, replayTour) && (intent.action != Intent.ACTION_SEND || replayTour)
        var guideLibrary by rememberSaveable(activeMode, tour, guideRun) { mutableStateOf(false) }
        var guidePaused by rememberSaveable(activeMode, tour, guideRun) { mutableStateOf(false) }
        androidx.activity.compose.BackHandler(simple && sharedGame, onBack = ::closeSharedReport)
        var incoming by rememberSaveable { mutableStateOf(if(intent.action==Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(1024) else null) }
        incoming?.let { url ->
            val release = Regex("""https://github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)/releases/tag/([A-Za-z0-9_.+-]{1,160})/?""").matchEntire(url)
            val report = Regex("""https://(?:www\.)?emuready\.com/listings/([a-fA-F0-9-]{36})/?""").matchEntire(url)
            val valid = release!=null || report!=null
            AlertDialog(onDismissRequest={ incoming=null },title={Text(if(valid) getString(R.string.review_link) else getString(R.string.unsupported_link))},
                text={Text(if(valid) url else getString(R.string.share_formats))},
                confirmButton={ if(valid) TextButton(onClick={
                    incoming=null
                    if (release != null) runTask({
                        GitHubClient(context = applicationContext).release(release.groupValues[1], release.groupValues[2])
                    }, R.string.load_release_failure) { details ->
                        releaseDetails = details
                        uiState = uiState.copy(message = getString(R.string.review_source))
                    } else if (report != null) runTask({ EmuReadyClient().detail(report.groupValues[1]) }, R.string.network_unavailable) { row ->
                        session.showShared(row)
                        if (simple) sharedGame = true else selectedTab = Destination.GAMES
                        uiState = uiState.copy(message = getString(R.string.report_loaded))
                    }
                }) { Text(getString(R.string.review)) } }, dismissButton={TextButton(onClick={incoming=null}) {Text(getString(R.string.close))}})
        }
        var showAddSource by remember { mutableStateOf(false) }
        var showAddSourceGuide by remember { mutableStateOf(false) }
        var showHelp by rememberSaveable { mutableStateOf(false) }
        var reporting by rememberSaveable { mutableStateOf<ReportArea?>(null) }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var showTips by rememberSaveable { mutableStateOf(false) }
        val openTips = { showTips = true }
        val requestAddSource: () -> Unit = {
            if (preferences.skipAddSourceGuide) showAddSource = true else showAddSourceGuide = true
        }
        val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            appUpdates.refresh()
            if (!granted) uiState = uiState.copy(message = getString(R.string.alerts_off))
        }
        var storageChoice by rememberSaveable { mutableStateOf(false) }
        val canBrowse = remember { hasDocumentPicker() }
        val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) useDestination(uri)
        }
        fun browseFolder() {
            runCatching { folderPicker.launch(null) }.onFailure {
                uiState = uiState.copy(message = getString(R.string.picker_error))
            }
        }
        fun chooseFolder() {
            if (uiState.downloadingUrls.isNotEmpty()) {
                uiState = uiState.copy(message = getString(R.string.wait_for_files))
            } else if (android.os.Build.VERSION.SDK_INT >= 29 || !canBrowse) storageChoice = true
            else browseFolder()
        }
        fun documentAction(action: () -> Unit) {
            if (!canBrowse || runCatching { action() }.isFailure) {
                uiState = uiState.copy(message = getString(R.string.file_picker_needed))
            }
        }
        var pendingLink by rememberSaveable { mutableStateOf<String?>(null) }
        val linkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val key = pendingLink
            pendingLink = null
            if (key != null && uri != null) relink(key, uri)
        }
        val exportLibrary = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val data = session.backup
            session.backup = null
            if (uri != null) io(R.string.backup_write_error) {
                val backup = data ?: library.exportJson()
                contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(backup) }
                    ?: fail(msg(R.string.backup_write_error))
                getString(R.string.exported)
            }
        }
        val importLibrary=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runTask({
                val data=contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    val buf=CharArray(8192)
                    buildString {
                        while(true) {
                            val n=reader.read(buf)
                            if(n<0) break
                            if (length + n > DriverLibrary.MAX_BACKUP_CHARS) fail(msg(R.string.backup_too_large))
                            append(buf,0,n)
                        }
                    }
                } ?: fail(msg(R.string.backup_read_error))
                val preview = try { DriverLibrary.prepareImport(data) } catch (_: org.json.JSONException) {
                    fail(msg(R.string.choose_backup))
                }
                if (preview.rows.isEmpty()) fail(msg(R.string.no_valid_backup))
                preview
            }, R.string.backup_read_error) { session.pendingImport = it }
        }
        session.pendingImport?.let { preview ->
            val count = remember(preview, uiState.library) { preview.countNew(uiState.library) }
            val cancel = { session.pendingImport = null }
            AlertDialog(onDismissRequest = cancel, title = { Text(getString(R.string.import_title)) },
                text = { Text(getString(R.string.import_summary, count, preview.total - count)) },
                confirmButton = {
                    TextButton(enabled = libraryReady, onClick = {
                        session.pendingImport = null
                        io { library.mergeImport(preview); getString(R.string.library_restored) }
                    }) { Text(getString(R.string.merge)) }
                },
                dismissButton = { TextButton(onClick = cancel) { Text(getString(R.string.cancel)) } })
        }

        val pages = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        val downloadPick: (SimplePick) -> Unit = { pick ->
            uiState = uiState.copy(message = null)
            val release = pick.release
            val request = archiveRequest(release, pick.asset, guided = true)
            if (pick.asset.sha256 == null) pendingArchive = request else queueArchive(request)
        }
        val guide = if (tour) androidx.compose.runtime.key(activeMode, guideRun) {
            rememberLiveGuide(activeMode, preferences, uiState, detectedDeviceProfile, checks, paused = guidePaused,
                folderReady = folderReady, observersReady = libraryReady && transfersReady,
                onFinish = {
                    preferences.finishTour(activeMode)
                    completedTours = preferences.completedTours
                    replayTour = false
                },
                onRetry = { refreshCatalog() },
                onNotes = { editingDriver = it },
                onDownload = downloadPick,
                onDrivers = { guideLibrary = false },
            )
        } else null
        androidx.activity.compose.BackHandler(guide != null && guidePaused) { guidePaused = false }
        val live = guide?.takeUnless { guidePaused }
        val currentTab = when {
            live == null -> selectedTab
            live.needsLibrary && guideLibrary -> Destination.LIBRARY
            else -> Destination.DRIVERS
        }
        val guideTab = if (live?.action == GuideAction.INSTALL && !guideLibrary) Destination.LIBRARY else null
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val insets = WindowInsets.safeDrawing.asPaddingValues()
            val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
            val usableWidth = maxWidth - insets.calculateStartPadding(direction) - insets.calculateEndPadding(direction)
            val brandWidth = if (simple) null else headerBrandWidth(usableWidth)
            val inline = brandWidth != null
            val fieldRail = usableWidth >= 680.dp && maxWidth > maxHeight
            val selectTab: (Destination) -> Unit = {
                selectedTab = it
                if (live != null) {
                    if (it == Destination.GAMES || it == Destination.LIBRARY && !live.needsLibrary) guidePaused = true
                    else guideLibrary = it == Destination.LIBRARY
                }
            }
            if (uiState.ramboMode) FieldBackground(Modifier.matchParentSize(), fieldRail)
            else if (uiState.console != ConsoleTheme.CLASSIC) ConsoleBackground()
            Scaffold(
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentWindowInsets = WindowInsets(0),
                containerColor = if (!uiState.ramboMode && uiState.console == ConsoleTheme.CLASSIC) Ink else Color.Transparent,
                topBar = {
                    Column(Modifier.background(if (uiState.ramboMode) Panel.copy(alpha = .85f) else Panel)
                        .statusBarsPadding().fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = if (inline) 20.dp else 12.dp)) {
                            if (simple) SimpleHeader(
                                sharedGame && live == null, ::closeSharedReport, openTips, { showHelp = true }, { showSettings = true },
                                { refreshCatalog() }, uiState.loadingState == LoadingState.LOADING,
                            ) else DriverHeader(currentTab, brandWidth, selectTab, guideTab = guideTab,
                                star = { openProjectOnGitHub() }, coffee = openTips,
                                help = { showHelp = true }, settings = { showSettings = true })
                            if (live == null) AppUpdateBanner(appUpdates)
                            uiState.message?.let { message ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(message, modifier = Modifier.weight(1f), color = OnSurface, style = type.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    if(loginStatus.busy) TextButton(onClick={showLogin=true}) { Text(getString(R.string.view_code)) }
                                    if (message == forgottenMessage) undo?.let { old ->
                                        TextButton(onClick = {
                                            undo = null
                                            io { library.undoForget(old); getString(R.string.entry_restored) }
                                        }) { Text(getString(R.string.undo)) }
                                    }
                                    TextButton(onClick = { undo=null; uiState = uiState.copy(message = null) }) { Text(getString(R.string.dismiss)) }
                                }
                            }
                        }
                        if (live != null) GuideBar(live, activeMode, currentTab, displayGpu(detectedDeviceProfile.label), uiState.ramboMode)
                        else if (guide != null) Row(
                            Modifier.fillMaxWidth().background(AccentDim).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(getString(R.string.guide_paused), Modifier.weight(1f), style = type.labelLarge, color = OnSurface)
                            TextButton(onClick = { guidePaused = false }) { Text(getString(R.string.resume)) }
                            TextButton(onClick = guide.skip) { Text(getString(R.string.skip)) }
                        }
                        ConsoleHeaderStripe()
                    }
                },
                bottomBar = {
                    Column(Modifier.background(Panel).navigationBarsPadding().imePadding()) {
                        if (uiState.downloadingUrls.isNotEmpty()) {
                            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                val total = uiState.downloadProgress.values.sum()
                                val active = if (uiState.downloadingUrls.size == 1)
                                    uiState.downloadingUrls.first().substringAfterLast('/').take(42)
                                else getString(R.string.downloads_total, uiState.downloadingUrls.size)
                                Text(active + " • " + getString(R.string.received_total, formatBytes(total)),
                                    Modifier.weight(1f), color = Accent, fontSize = 12.sp)
                                TextButton(onClick = { work.cancelAllWorkByTag("archives") }) { Text(getString(R.string.cancel_all)) }
                            }
                        }
                        if (!simple && !inline && !WindowInsets.isImeVisible) CompactDestinations(currentTab, selectTab, guideTab)
                    }
                },
            ) { padding ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) content@{
                    if (simple && (!sharedGame || live != null)) {
                        SimpleHome(uiState, live, detectedDeviceProfile, checks,
                            onFolder = ::chooseFolder,
                            folderReady = folderReady, observersReady = libraryReady && transfersReady,
                            onRefresh = { refreshCatalog() },
                            onReport = { reporting = ReportArea.REFRESH },
                            onDownload = downloadPick,
                            onSettings = { showSettings = true },
                            onChooseMode = { choosingMode = true },
                            onDetails = { releaseDetails = it },
                            onNotes = { editingDriver = it },
                        )
                        return@content
                    }
                    val field = uiState.ramboMode && !simple && live == null
                    val rail = field && fieldRail
                    val pins = remember(uiState.library) { uiState.library.count { it.pinned } }
                    val showPins: () -> Unit = { selectedTab = Destination.LIBRARY; pinnedOnly = pins > 0 }
                    Row(Modifier.fillMaxSize()) {
                        if (rail) FieldPoster(Modifier.width((this@content.maxWidth * .28f).coerceIn(168.dp, 290.dp)).fillMaxHeight(), false, pins, showPins)
                        Column(Modifier.weight(1f)) {
                            if (field && !rail && this@content.maxHeight > 520.dp)
                                FieldPoster(Modifier.fillMaxWidth().height(158.dp), true, pins, showPins)
                            // The tab itself can be narrower than the display on a tablet.
                            // Give its alignment a full-width parent, including beside the poster.
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                val tab = if (simple) Destination.GAMES else currentTab
                                pages.SaveableStateProvider(tab.name) {
                                    if (tab == Destination.LIBRARY) {
                                        LibraryScreen(
                                            live = live,
                                            onRelink = { entry ->
                                                pendingLink = entry.asset.archiveKey
                                                documentAction { linkPicker.launch(arrayOf("*/*")) }
                                            },
                                            onExport = {
                                                runTask({ library.exportJson() }) { data ->
                                                    session.backup = data
                                                    documentAction { exportLibrary.launch("driver-driver-library.json") }
                                                }
                                            },
                                            // Some Android 8 document providers return a generic MIME type for .json.
                                            onImport = { documentAction { importLibrary.launch(arrayOf("*/*")) } },
                                        )
                                    } else if (tab == Destination.GAMES) {
                                        val gameReleases = rememberGameFiles(session, uiState, deviceProfile, simple)
                                        Box(Modifier.align(Alignment.TopCenter).widthIn(max = 820.dp).fillMaxSize()) {
                                            GameReportsScreen(session, uiState.library, { entry ->
                                                if (entry.documentUri != null) openDriver(entry, share = true)
                                                else reviewSaved(entry)
                                            }, detectedDeviceProfile.label, gameReleases, readOnly = simple,
                                                onSave = { game, emulator, release, asset ->
                                                    val old = savedByKey[asset.archiveKey] ?: SavedDriver(
                                                        asset, release.sourceRepo.substringBefore('/'), release.title,
                                                        release.htmlUrl, savedAt = Instant.now().toString(),
                                                    )
                                                    editingDriver = old.copy(game = game, emulator = emulator,
                                                        notes = "", verdict = DriverVerdict.UNTESTED)
                                                },
                                                onDownload = { release, asset ->
                                                    pendingArchive = archiveRequest(release, asset, game = true)
                                                },
                                            )
                                        }
                                    } else {
                                        DriverFeed(
                                            live = live,
                                            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 1176.dp).fillMaxSize(),
                                            onChooseFolder = ::chooseFolder,
                                            onAddSource = requestAddSource,
                                            onReport = { reporting = ReportArea.REFRESH },
                                            pauseGuide = { selectedTab = Destination.DRIVERS; guidePaused = true },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        guideEntry?.let { entry ->
            InstallDialog(entry, onDismiss = { guideEntry = null }, onNotes = {
                guideEntry = null
                editingDriver = entry
            })
        }
        editingDriver?.let { entry ->
            DriverNotesDialog(entry, onDismiss = { editingDriver = null }, onSave = {
                saveLibraryEntry(it) { if (editingDriver === entry) editingDriver = null }
            })
        }
        releaseDetails?.let { release ->
            val first = compare?.takeIf { !simple && !tour }
            val comparing = first != null && first != release
            CatalogDialog(if (comparing) getString(R.string.compare_releases) else getString(R.string.driver_details), { releaseDetails = null }, guide = live) {
                if (!simple && !tour) {
                    ToolButton(if (first == null) getString(R.string.compare_another) else getString(R.string.clear_comparison),
                        Icons.AutoMirrored.Outlined.CompareArrows, first != null) {
                        compare = if (first == null) release else null
                        if (compare != null) releaseDetails = null
                    }
                }
                val rows = listOfNotNull(first, release).distinct()
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CreatorMark(row.sourceName)
                        Column(Modifier.weight(1f)) {
                            Text(row.title, color = OnSurface, style = type.titleMedium)
                            Text("${row.sourceName}  ·  ${formatDate(row.publishedAt)}", color = Muted, style = type.bodySmall)
                        }
                    }
                    val target = if (simple || live != null) detectedDeviceProfile else deviceProfile
                    val advice = remember(row, target) { row.assets.map { it to DeviceAdvisor.advice(row, it, target) } }
                    advice.filter { it.second.match != DeviceAdvisor.Match.OTHER }.forEach { (file, info) ->
                        Column(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(file.name, color = OnSurface, style = type.labelLarge)
                            Text("${formatBytes(file.sizeBytes)} · ${getString(info.match.label)}", color = Accent, style = type.labelMedium)
                            Text(render(info.reason), color = Muted, style = type.bodySmall)
                            Text(file.publishedChecksumLabel() ?: getString(R.string.checksum_local),
                                color = Muted, style = type.bodySmall)
                        }
                    }
                    FlowRow {
                        ToolButton(getString(if (row.sourceRepo == DriverCatalog.DROID) R.string.creator_releases else R.string.view_github), Icons.AutoMirrored.Outlined.OpenInNew) { openWebLink(row.htmlUrl) }
                        uiState.sources.firstOrNull { it.repo.equals(row.sourceRepo, true) }?.let {
                            CreatorProfileButton(it, uiState)
                        }
                    }
                    HorizontalDivider(color = Line)
                }
                rows.forEach { row ->
                    Text(getString(R.string.release_notes, row.sourceName), style = type.titleSmall, color = OnSurface)
                    Text(row.notes.ifBlank { getString(R.string.no_release_notes) }, color = Muted, style = type.bodyMedium)
                }
            }
        }

        if (showAddSourceGuide) {
            AddSourceGuideDialog(
                onDismiss = { showAddSourceGuide = false },
                onContinue = {
                    showAddSourceGuide = false
                    showAddSource = true
                },
                onDoNotShowAgain = {
                    preferences.skipAddSourceGuide = true
                    showAddSourceGuide = false
                    showAddSource = true
                },
            )
        }

        if (showAddSource) {
            AddSourceDialog(onDismiss = { showAddSource = false }) { repo ->
                if (addCustomSource(repo)) showAddSource = false
            }
        }

        if(showLogin) GitHubCodeDialog()
        else if(loginStatus.busy) {
            androidx.compose.runtime.LaunchedEffect(loginStatus.code) {
                uiState=uiState.copy(message=getString(R.string.github_pending))
            }
        }


        if (showHelp) {
            val replay = { showHelp = false; startWalkthrough() }
            if (simple) SimpleHelp({ showHelp = false }, replay) { reporting = ReportArea.APP }
            else DriverHelpDialog({ showHelp = false }, replay) { reporting = ReportArea.APP }
        }

        if (showSettings) {
            SettingsDialog(
                onSupport = openTips, onReport = { reporting = ReportArea.APP },
                onChooseFolder = ::chooseFolder,
                requestNotifications = {
                    if (android.os.Build.VERSION.SDK_INT < 33) {
                        openNotificationSettings()
                    } else {
                        val permission = android.Manifest.permission.POST_NOTIFICATIONS
                        when {
                            checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED ->
                                openNotificationSettings()
                            !preferences.requestedNotifications || shouldShowRequestPermissionRationale(permission) -> {
                                preferences.requestedNotifications = true
                                notifications.launch(permission)
                            }
                            else -> openNotificationSettings()
                        }
                    }
                },
                onDismiss = { showSettings = false },
                onAddSource = {
                    showSettings = false
                    requestAddSource()
                },
            )
        }
        reporting?.let { ReportDialog(it, Hardware.observedGpu(), activeMode) { reporting = null } }
        pendingArchive?.let { request ->
            ArchiveDialog(request, assessment(request), uiState.destinationName?.takeIf { folderReady == true },
                dismiss = { pendingArchive = null }, choose = ::chooseFolder, confirm = {
                    pendingArchive = null
                    queueArchive(request)
                })
        }
        if (storageChoice) StorageChoice(canBrowse, useDownloads = {
            storageChoice = false
            if (android.os.Build.VERSION.SDK_INT >= 29) useDestination(downloadsFolder())
        }, browse = {
            storageChoice = false
            browseFolder()
        }, dismiss = { storageChoice = false })
        if (showTips) TipJar(onDismiss = { showTips = false })
    }

    @Composable
    private fun DriverFeed(
        live: LiveGuide?,
        pauseGuide: () -> Unit,
        modifier: Modifier,
        onChooseFolder: () -> Unit,
        onAddSource: () -> Unit,
        onReport: () -> Unit,
    ) {
        val enabledRepos = remember(uiState.sources) { uiState.sources.filter { it.enabled }.map { it.repo }.toSet() }
        var filter by rememberSaveable { mutableStateOf<DeviceAdvisor.Match?>(null) }
        var matchesOnly by rememberSaveable { mutableStateOf(false) }
        val index = remember(uiState.releases, enabledRepos, uiState.deviceProfile) {
            DeviceAdvisor.Catalog(uiState.releases.filter { it.sourceRepo in enabledRepos }, deviceProfile)
        }
        val (catalog, matched) = remember(index, uiState.searchQuery,
            uiState.stableOnly, uiState.recommendedOnly, uiState.mostRecentOnly, filter) {
            index.select(uiState.stableOnly, uiState.recommendedOnly, uiState.mostRecentOnly,
                uiState.searchQuery.trim(), filter)
        }
        val matches = remember(matched) { matched.sumOf { it.assets.size } }
        val limitToMatches = matchesOnly && live == null && filter == null
        val visibleReleases = if (limitToMatches) matched else catalog
        var creators by rememberSaveable { mutableStateOf(false) }
        val listState = rememberLazyListState()
        androidx.compose.runtime.LaunchedEffect(filter, limitToMatches, uiState.searchQuery) {
            if (filter != null || limitToMatches || uiState.searchQuery.isNotEmpty()) listState.scrollToItem(0)
        }
        val choosing = live?.action == GuideAction.CREATORS
        val folder = live?.action == GuideAction.FOLDER
        val focused = live?.pick?.takeIf { live.needsDownload || live.needsLibrary }
        androidx.compose.runtime.LaunchedEffect(live?.action, focused?.asset?.archiveKey) {
            if (live != null) listState.scrollToItem(0)
        }
        var showSetup by rememberSaveable { mutableStateOf(false) }
        val count = remember(visibleReleases) { visibleReleases.sumOf { it.assets.size } }
        if (creators) CatalogDialog(if (uiState.ramboMode) getString(R.string.crew) else getString(R.string.creators), { creators = false },
            guide = live, highlightDone = choosing, onDone = { creators = false; live?.creatorsDone?.invoke() }) {
            if (choosing) Text(getString(if (DriverCatalog.recommended(deviceProfile).isEmpty())
                R.string.who_to_follow else R.string.creator_prompt),
                color = Accent, style = type.bodyMedium)
            else ToolButton(getString(R.string.add_own), Icons.Outlined.Add, action = onAddSource)
            CreatorDirectory()
        }
        if (showSetup) CatalogDialog(getString(R.string.filters_folder), { showSetup = false }, guide = live) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(displayGpu(uiState.deviceProfile), Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
                MatchSelector(filter) { filter = it; matchesOnly = false }
            }
            FilterControls()
            HorizontalDivider(color = Line)
            DestinationCard(onChooseFolder)
            AutoUpdateRow()
            GitHubAccountCard()
            OlderReleases()
        }

        var showDevice by rememberSaveable { mutableStateOf(false) }
        if (showDevice) CatalogDialog(getString(R.string.device_details), { showDevice = false }) {
            DeviceDetails(detectedDeviceProfile, deviceProfile, uiState)
            DestinationCard(onChooseFolder)
        }
        BoxWithConstraints(modifier) {
            val wide = maxWidth >= 736.dp * LocalDensity.current.fontScale && maxHeight >= 260.dp
            val columnWidth = (maxWidth * .32f).coerceIn(245.dp, 326.dp)
            val narrow = maxWidth < 550.dp * LocalDensity.current.fontScale
            var showSearch by rememberSaveable { mutableStateOf(false) }
            val toolbar = @Composable {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToolButton(if (uiState.ramboMode) getString(R.string.crew) else getString(R.string.creators), Icons.Outlined.Group, guided = choosing) {
                        creators = true
                    }
                    ToolButton(getString(R.string.filters), Icons.Outlined.Tune,
                        filter != null || uiState.mostRecentOnly || !uiState.recommendedOnly || !uiState.stableOnly) {
                        if (live != null) pauseGuide()
                        showSetup = true
                    }
                    if (!wide && narrow && focused == null && !choosing && !folder) {
                        IconButton(modifier = Modifier.focusOutline(), onClick = {
                            showSearch = !(showSearch || uiState.searchQuery.isNotEmpty())
                            if (!showSearch) uiState = uiState.copy(searchQuery = "")
                        }) {
                            Icon(if (showSearch || uiState.searchQuery.isNotEmpty()) Icons.Outlined.Close else Icons.Outlined.Search,
                                if (showSearch || uiState.searchQuery.isNotEmpty()) getString(R.string.clear_search) else getString(R.string.search_drivers), tint = OnSurface)
                        }
                    }
                }
            }
            val overview = @Composable {
                DeviceOverview(uiState, folderReady, wide, folder,
                    enabledRepos.size, onChooseFolder, { refreshCatalog() }, { showDevice = true })
            }
            val search = @Composable {
                SearchField(uiState.searchQuery, {
                    if (live != null) pauseGuide()
                    uiState = uiState.copy(searchQuery = it.take(120))
                }, getString(R.string.search_drivers), Modifier.fillMaxWidth())
            }
            val heading = @Composable {
                FlowRow(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.padding(end = 6.dp)) {
                        Text(if (focused != null) getString(R.string.tour_suggestion) else getString(R.string.driver_releases), color = OnSurface,
                            style = if (wide) type.headlineSmall else type.titleLarge)
                        if (focused == null && live?.action != GuideAction.NO_MATCH) {
                            val summary = listOfNotNull(
                                getString(R.string.file_count, count), filter?.filter?.let { getString(it) },
                                if (!uiState.recommendedOnly) getString(R.string.all_gpus) else null,
                                if (uiState.mostRecentOnly) getString(R.string.latest_only) else null,
                            ).joinToString("    ")
                            Text(summary, color = Muted, style = type.bodySmall)
                        }
                    }
                    if (live == null) {
                        if (filter != null) ToolButton(getString(R.string.clear_match), Icons.Outlined.Close) { filter = null }
                        else if (matches > 0 || matchesOnly) FilterChip(
                            selected = matchesOnly, onClick = { matchesOnly = !matchesOnly },
                            modifier = Modifier.focusOutline(),
                            label = { Text(getString(R.string.match_count, matches)) },
                            leadingIcon = { Icon(if (matchesOnly) Icons.Outlined.Check else Icons.Outlined.Memory, null, Modifier.size(18.dp)) },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxSize()) {
                if (wide) Column(Modifier.width(columnWidth)
                    .fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 14.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    overview()
                    toolbar()
                    if (focused == null) search()
                    if (uiState.sourceErrors.isNotEmpty() || uiState.loadingState == LoadingState.ERROR) SourceFailures(onReport)
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!wide) {
                                    overview()
                                    if (focused == null && !choosing && !folder) {
                                        if (narrow) {
                                            toolbar()
                                            if (showSearch || uiState.searchQuery.isNotEmpty()) search()
                                        } else Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(Modifier.weight(1f)) { search() }
                                            toolbar()
                                        }
                                    } else toolbar()
                                }
                                heading()
                                compare?.takeIf { live == null }?.let { first ->
                                    Row(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(getString(R.string.compare_hint, first.sourceName), Modifier.weight(1f), color = OnSurface, style = type.bodySmall)
                                        TextButton(onClick = { compare = null }) { Text(getString(R.string.clear)) }
                                    }
                                }
                                if (!wide && (uiState.sourceErrors.isNotEmpty() || uiState.loadingState == LoadingState.ERROR))
                                    SourceFailures(onReport)
                            }
                        }
                        if (focused != null) {
                            item(key = focused.asset.archiveKey) {
                                ReleaseCard(focused.release, live)
                                if (live.action != GuideAction.TRANSFER) {
                                    ToolButton(getString(R.string.try_another), Icons.Outlined.Refresh, action = live.another)
                                }
                            }
                        } else if (live?.action == GuideAction.NO_MATCH) {
                            item {
                                Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(getString(R.string.no_match), style = type.titleLarge, color = OnSurface)
                                    Text(getString(when {
                                        detectedDeviceProfile.hasArmModel -> R.string.panvk_check
                                        SimpleAdvice.hardware(detectedDeviceProfile) != SimpleAdvice.Hardware.SUPPORTED -> R.string.no_confirmed_gpu
                                        enabledRepos.isEmpty() -> R.string.choose_creators
                                        else -> R.string.no_stable_match
                                    }), style = type.bodyMedium, color = Muted)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ToolButton(getString(R.string.browse_drivers), Icons.Outlined.Layers, action = live.skip)
                                        if (enabledRepos.isNotEmpty()) ToolButton(getString(R.string.check_again), Icons.Outlined.Refresh, action = live.retry)
                                        live.previous?.let { ToolButton(getString(R.string.previous_driver), Icons.AutoMirrored.Outlined.ArrowBack, action = it) }
                                    }
                                }
                            }
                        } else if (live?.action == GuideAction.CHECKING || uiState.loadingState == LoadingState.LOADING && uiState.releases.isEmpty()) {
                            item { LoadingCard() }
                        } else if (visibleReleases.isEmpty()) {
                            if (uiState.sourceErrors.isEmpty() && uiState.loadingState != LoadingState.ERROR || uiState.releases.isNotEmpty()) item {
                                EmptyCard(filter != null || matchesOnly, disabled = enabledRepos.isEmpty(),
                                    openCreators = { creators = true }, clear = { filter = null; matchesOnly = false })
                            }
                        } else {
                            items(visibleReleases, key = { "${it.sourceRepo}:${it.tag}" }) { release -> ReleaseCard(release, live) }
                        }
                        if (live == null && enabledRepos.isNotEmpty()) item {
                            val hasGitHub = enabledRepos.any { it != DriverCatalog.DROID }
                            if (hasGitHub) OlderReleases()
                            uiState.lastChecked?.let { Text(getString(R.string.last_refresh, formatDate(it)), color = Muted, fontSize = 12.sp) }
                            val limit = uiState.rateLimitRemaining?.takeIf { hasGitHub }?.let { getString(R.string.api_remaining, it) }
                                ?: getString(R.string.public_github)
                            Text(limit, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
                            StudioCredit()
                        }
                    }
                    VisibleScrollIndicator(
                        listState = listState,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 16.dp, horizontal = 4.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun OlderReleases() {
        val enabled = depth < 16 && uiState.loadingState != LoadingState.LOADING
        val label = if (depth == 16) getString(R.string.source_limit) else getString(R.string.older_releases)
        val loadMore: () -> Unit = {
            depth = minOf(16, depth * 2)
            refreshCatalog()
        }
        ToolButton(label, Icons.Outlined.History, enabled = enabled, action = loadMore)
    }

    @Composable
    private fun CatalogDialog(
        title: String, dismiss: () -> Unit, guide: LiveGuide? = null, highlightDone: Boolean = false, onDone: () -> Unit = dismiss,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        Dialog(dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(10.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.widthIn(max = 610.dp).fillMaxWidth().heightIn(max = 680.dp)
                    .clip(MaterialTheme.shapes.extraLarge).background(Panel)) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = type.titleLarge, color = OnSurface)
                        if (guide != null) TextButton(onClick = { dismiss(); guide.skip() }) { Text(getString(R.string.skip)) }
                        TextButton(onClick = onDone, modifier = Modifier.guideTarget(highlightDone)) { Text(getString(R.string.done)) }
                    }
                    HorizontalDivider(color = Line)
                    val scroll = rememberLazyListState()
                    Box(Modifier.weight(1f, fill = false)) {
                        LazyColumn(Modifier.fillMaxWidth(), state = scroll, contentPadding = PaddingValues(16.dp)) {
                            item { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
                        }
                        VisibleScrollIndicator(scroll, Modifier.align(Alignment.CenterEnd).padding(vertical = 8.dp, horizontal = 4.dp))
                    }
                }
            }
        }
    }

    @Composable
    private fun DestinationCard(onChooseFolder: () -> Unit) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onChooseFolder),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(AccentDim), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.FolderOpen, null, tint = Accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (uiState.ramboMode) getString(R.string.extraction_point) else getString(R.string.folder).uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (folderReady == false && uiState.destinationName != null) getString(R.string.reconnect_name, uiState.destinationName)
                        else uiState.destinationName ?: if (uiState.ramboMode) getString(R.string.landing_zone) else getString(R.string.choose_folder),
                        color = OnSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (folderReady == false) uiState.destinationProblem?.let {
                        Text(it.text(), color = Warning, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    @Composable
    private fun AutoUpdateRow() {
        CheckRow(if (uiState.ramboMode) getString(R.string.auto_deploy) else getString(R.string.automatic_updates),
            if (uiState.ramboMode) getString(R.string.reinforcements) else getString(R.string.check_every_twelve),
            uiState.autoUpdate, ::setAutoUpdate)
    }

    @Composable
    private fun FilterControls() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckRow(getString(R.string.hide_prereleases), getString(R.string.label_for_updates), uiState.stableOnly) { enabled ->
                preferences.stableOnly = enabled
                uiState = uiState.copy(stableOnly = enabled)
            }
            CheckRow(
                title = if (uiState.ramboMode) getString(R.string.recommended_gear) else getString(R.string.recommended_device),
                detail = if (deviceProfile.adrenoGeneration == null && !deviceProfile.otherGpu)
                    getString(R.string.gpu_unknown_requirements)
                else getString(R.string.hides_known, displayGpu(uiState.deviceProfile)),
                checked = uiState.recommendedOnly,
                change = ::setRecommendedOnly,
            )
            CheckRow(
                title = if (uiState.ramboMode) getString(R.string.newest_intel) else getString(R.string.most_recent_only),
                detail = if (uiState.ramboMode) getString(R.string.field_per_creator) else getString(R.string.one_per_creator),
                checked = uiState.mostRecentOnly,
                change = ::setMostRecentOnly,
            )
        }
    }

    @Composable
    private fun GitHubAccountCard() {
        Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Login, null, tint = if (uiState.githubUser != null) Accent else Muted)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        uiState.githubUser?.let { "@$it" } ?: if (uiState.ramboMode) getString(R.string.github_civilian) else getString(R.string.github_guest),
                        color = OnSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (uiState.githubUser != null) {
                            if (uiState.ramboMode) getString(R.string.signed_ammo) else getString(R.string.signed_allowance)
                        } else {
                            if (uiState.ramboMode) getString(R.string.more_ammo)
                            else getString(R.string.signin_benefit)
                        },
                        color = Muted,
                        fontSize = 12.sp,
                    )
                }
                TextButton(
                    onClick = { if (uiState.githubUser == null) beginGitHubSignIn() else signOutGitHub() },
                ) { Text(if(loginStatus.busy) getString(R.string.view_code) else if (uiState.githubUser == null) getString(R.string.sign_in) else getString(R.string.sign_out)) }
            }
            HorizontalDivider(color = Line)
            TextButton(onClick = { openProjectOnGitHub() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.StarOutline, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(getString(R.string.star_project), style = type.labelLarge, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
            }
        }
    }

    private fun dismissDroidDeckMove() {
        preferences.dismissDroidDeckMove()
        showDroidDeckMove = false
    }

    @Composable
    private fun DroidDeckMoveNotice() {
        val droid = uiState.sources.firstOrNull { it.repo == DriverCatalog.DROID }
        if (showDroidDeckMove && droid != null && !droid.enabled) {
            Column(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(14.dp)) {
                Text(getString(R.string.droid_move), color = OnSurface, style = type.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { toggleSource(droid) }) {
                        Text(getString(R.string.follow_droid))
                    }
                    TextButton(onClick = { dismissDroidDeckMove() }) {
                        Text(getString(R.string.dismiss))
                    }
                }
            }
        }
    }

    @Composable
    private fun CreatorDirectory(startWithAll: Boolean = false) {
        val picks=DriverCatalog.recommended(deviceProfile)
        var all by rememberSaveable { mutableStateOf(startWithAll) }
        var suggest by remember { mutableStateOf(false) }
        // A refresh can update star counts while the user is checking several rows.
        // Apply the new ranking the next time the directory opens.
        val order = remember { uiState.sources.mapIndexed { i, source -> source.repo to i }.toMap() }
        val sources = if (all || picks.isEmpty()) uiState.sources.sortedBy { order[it.repo] ?: Int.MAX_VALUE }
            else picks.mapNotNull { pick -> uiState.sources.find { it.repo == pick.repo } }
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            FlowRow {
                ToolButton(getString(R.string.recommended), Icons.Outlined.AutoAwesome, !all && picks.isNotEmpty(), picks.isNotEmpty()) { all = false }
                ToolButton(getString(R.string.all_creators), Icons.Outlined.Group, all || picks.isEmpty()) { all = true }
                ToolButton(getString(R.string.suggest_creator), Icons.Outlined.AddComment) { suggest = true }
            }
            DroidDeckMoveNotice()
            Text(getString(R.string.profile_hint), color = Muted, style = type.bodySmall)
            sources.forEach { source -> androidx.compose.runtime.key(source.repo) { SourceToggle(source) } }
        }
        if(suggest) {
            var repo by rememberSaveable { mutableStateOf("") }
            val name=repo.trim().removePrefix("https://github.com/").removeSuffix("/")
            AlertDialog(onDismissRequest={suggest=false},title={Text(getString(R.string.suggest_creator))},
                text={Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(getString(R.string.issue_intro))
                    OutlinedTextField(repo,{repo=it.take(170)},singleLine=true,label={Text(getString(R.string.owner_repo))})
                }},
                confirmButton={TextButton(enabled=DriverCatalog.isValidRepo(name) && !DriverCatalog.retired(name),onClick={
                    val url="$DRIVER_DRIVER_GITHUB/issues/new".toUri().buildUpon()
                        .appendQueryParameter("title",getString(R.string.issue_title, name))
                        .appendQueryParameter("body",getString(R.string.issue_body, name)).build()
                    suggest=false
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW,url)) }.onFailure { uiState=uiState.copy(message=getString(R.string.github_failed)) }
                }) {Text(getString(R.string.github_review))}},
                dismissButton={TextButton(onClick={suggest=false}) {Text(getString(R.string.cancel))}})
        }
    }

    @Composable
    private fun SourceToggle(source: DriverSource) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Panel),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).toggleable(source.enabled, role = Role.Checkbox) { toggleSource(source) }
                .padding(start = 10.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                CreatorMark(source.displayName)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(source.displayName, color = OnSurface, style = type.titleMedium)
                        if (source.stars > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.StarOutline, getString(R.string.github_stars), Modifier.size(16.dp), tint = Muted)
                            Text(formatStars(source.stars), color = Muted, style = type.labelSmall)
                        }
                    }
                    Text(DriverCatalog.displayRepo(source.repo), color = Muted, style = type.bodySmall)
                    DriverCatalog.curated.find { it.repo == source.repo }?.let { Text(creatorSummary(it), color = Muted, style = type.bodySmall) }
                }
                androidx.compose.material3.Checkbox(checked = source.enabled, onCheckedChange = null)
            }
            CreatorProfileButton(source, uiState, compact = true)
        }
    }

    @Composable
    private fun ReleaseCard(release: DriverRelease, live: LiveGuide? = null) {
        val selected = live == null && compare == release
        val shape = MaterialTheme.shapes.large
        Column(Modifier.fillMaxWidth().clip(shape).background(if (uiState.ramboMode) Panel.copy(.91f) else Panel)
            .then(if (selected) Modifier.border(1.dp, Accent, shape) else Modifier)
            .padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth().focusOutline().clip(shape).clickable(role = Role.Button, onClickLabel = getString(R.string.driver_details)) {
                releaseDetails = release
            }.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val largeText = LocalDensity.current.fontScale >= 1.35f
                if (!largeText) CreatorMark(release.sourceName)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(release.title, color = OnSurface, style = type.titleMedium,
                        maxLines = if (largeText) 4 else 2, overflow = TextOverflow.Ellipsis)
                    Text("${release.sourceName}  ·  ${formatDate(release.publishedAt)}" + if (release.prerelease) "  ·  " + getString(R.string.prerelease) else "",
                        style = type.bodySmall, color = if (release.prerelease) Warning else Muted)
                }
                if (!largeText || live == null && compare != null && !selected) {
                    Text(if (live != null || compare == null || selected) getString(R.string.details) else getString(R.string.compare),
                        color = Accent, style = type.labelLarge)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = Accent, modifier = Modifier.size(18.dp))
            }
            release.assets.filter { live == null || !live.needsDownload && !live.needsLibrary || it.archiveKey == live.pick?.asset?.archiveKey }.forEach { asset ->
                HorizontalDivider(color = Line)
                AssetRow(release, asset, live)
            }
        }
    }

    @Composable
    private fun AssetRow(release: DriverRelease, asset: DriverAsset, live: LiveGuide?) {
        val downloading = asset.downloadUrl in uiState.downloadingUrls
        val saved = savedByKey[asset.archiveKey]
        val status = checks[asset.archiveKey]
        val downloaded = saved?.documentUri != null && status?.problem == false
        val replacement = saved == null && asset.downloadUrl in savedUrls
        val profile = if (live != null) detectedDeviceProfile else deviceProfile
        val request = archiveRequest(release, asset, replacement || status?.problem == true, guided = live != null)
        val assessment = remember(request, profile, uiState.loadingState, uiState.sourceErrors, replacement) {
            assessment(request)
        }
        val advice = assessment.match
        var explain by remember(asset.archiveKey) { mutableStateOf(false) }
        if (explain) AlertDialog(onDismissRequest = { explain = false },
            title = { Text(getString(advice.match.label)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(displayGpu(profile.label), style = type.titleMedium, color = OnSurface)
                Text(asset.name)
                Text(render(live?.pick?.takeIf { it.asset == asset }?.reason ?: advice.reason))
                Text(render(assessment.checksum))
                Text(getString(R.string.checksum_guide))
            } },
            confirmButton = { TextButton(onClick = { explain = false }) { Text(getString(R.string.got_it)) } },
        )
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 240.dp + 220.dp * LocalDensity.current.fontScale
                @Composable fun Tools() {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        if (live != null && !live.needsLibrary && !live.needsDownload) return@FlowRow
                        val label = if (saved == null) getString(R.string.save_for_later) else getString(R.string.view_library)
                        if (live == null) IconButton(modifier = Modifier.focusOutline(), onClick = {
                            if (saved != null) {
                                selectedTab = Destination.LIBRARY
                            } else {
                                saveLibraryEntry(SavedDriver(asset, release.sourceRepo.substringBefore('/'),
                                    release.title, release.htmlUrl, savedAt = Instant.now().toString()), keepNotes = true)
                            }
                        }) {
                            Icon(if (saved == null) Icons.Outlined.BookmarkBorder else Icons.Filled.Bookmark, label,
                                tint = if (saved == null) Muted else Accent, modifier = Modifier.size(22.dp))
                        }
                        if (downloading) TextButton(onClick = { work.cancelUniqueWork(asset.downloadUrl) }) { Text(getString(R.string.cancel)) }
                        else if (live?.needsLibrary == true) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = Accent)
                            Text(getString(R.string.saved), color = Accent, style = type.labelLarge)
                        } else Button(
                            modifier = Modifier.focusOutline().guideTarget(live != null),
                            shape = MaterialTheme.shapes.small,
                            onClick = {
                                when {
                                    live != null -> live.pick?.let(live.download)
                                    downloaded -> guideEntry = saved
                                    assessment.needsReview || folderReady != true -> pendingArchive = request
                                    else -> queueArchive(request)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (downloaded || live == null && assessment.needsReview) AccentDim else Accent,
                                contentColor = if (downloaded || live == null && assessment.needsReview) Accent else MaterialTheme.colorScheme.onPrimary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(when {
                                downloaded -> Icons.AutoMirrored.Outlined.MenuBook
                                live == null && assessment.needsReview -> Icons.AutoMirrored.Outlined.FactCheck
                                else -> Icons.Outlined.Download
                            }, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(when {
                                live != null -> getString(R.string.download)
                                downloaded -> getString(asset.importAction)
                                assessment.needsReview -> getString(assessment.action)
                                uiState.ramboMode -> getString(R.string.deploy)
                                else -> getString(R.string.download)
                            })
                        }
                    }
                }
                Column {
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).focusOutline().clip(MaterialTheme.shapes.small)
                            .clickable(role = Role.Button, onClickLabel = getString(R.string.explain_match)) { explain = true }
                            .heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                            Text(asset.name, color = OnSurface, style = type.labelLarge)
                            val tone = when (advice.match) {
                                DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.Match.MISMATCH -> Warning
                                DeviceAdvisor.Match.EXACT, DeviceAdvisor.Match.FAMILY -> Accent
                                else -> Muted
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                if (downloaded) Icon(Icons.Outlined.CheckCircle, getString(R.string.downloaded), Modifier.size(17.dp), tint = Accent)
                                Text(formatBytes(asset.sizeBytes), color = Muted, style = type.bodySmall)
                                Text(if (live?.pick?.asset == asset && advice.match == DeviceAdvisor.Match.UNKNOWN) getString(R.string.unified_build) else getString(advice.match.label), color = tone, style = type.bodySmall)
                                Icon(Icons.Outlined.Info, getString(R.string.why_match), Modifier.size(16.dp), tint = tone)
                            }
                        }
                        if (!stacked) Tools()
                    }
                    if (stacked) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { Tools() }
                }
            }
            if (replacement) Text(getString(R.string.same_link), color = Warning, style = type.bodySmall)
            if (status?.problem == true && live == null) TextButton(onClick = { selectedTab = Destination.LIBRARY }) { Text(getString(R.string.repair_library)) }
            if (downloading) {
                val bytes = uiState.downloadProgress[asset.downloadUrl] ?: 0L
                if (bytes == 0L) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { (bytes.toFloat() / asset.sizeBytes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
                Text(if (bytes == 0L) getString(R.string.connecting) else "${formatBytes(bytes)} / ${formatBytes(asset.sizeBytes)}", color = Accent, style = type.bodySmall)
            }
        }
    }

    @Composable
    private fun SourceFailures(onReport: () -> Unit) {
        CatalogIssues(
            state = uiState, signingIn = loginStatus.busy, onSignIn = ::beginGitHubSignIn,
            retry = { refreshCatalog(it) }, report = onReport,
        )
    }

    @Composable
    private fun LoadingCard() {
        Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Accent)
                Spacer(Modifier.height(14.dp))
                Text(if (uiState.ramboMode) getString(R.string.calling_support) else getString(R.string.reading_releases), color = Muted)
            }
        }
    }

    @Composable
    private fun MatchSelector(selected: DeviceAdvisor.Match?, change: (DeviceAdvisor.Match?) -> Unit) {
        var expanded by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { expanded = true }, shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.textButtonColors(containerColor = if (selected == null) Surface else AccentDim,
                        contentColor = if (selected == null) OnSurface else Accent),
                    contentPadding = PaddingValues(horizontal = 11.dp)) {
                    Text(selected?.filter?.let { getString(it) } ?: getString(R.string.gpu_match), style = type.labelLarge)
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(19.dp))
                }
                androidx.compose.material3.DropdownMenu(expanded, { expanded = false }) {
                    val filters = listOf(null, DeviceAdvisor.Match.EXACT, DeviceAdvisor.Match.FAMILY,
                        DeviceAdvisor.Match.UNIVERSAL, DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.Match.UNKNOWN)
                    filters.forEach { option ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(option?.filter?.let { getString(it) } ?: getString(R.string.all_matches)) },
                            trailingIcon = { if (option == selected) Icon(Icons.Outlined.Check, null, tint = Accent) },
                            onClick = { change(option); expanded = false },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun EmptyCard(filtered: Boolean, disabled: Boolean, openCreators: () -> Unit, clear: () -> Unit) {
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (disabled && showDroidDeckMove) {
                DroidDeckMoveNotice()
                Spacer(Modifier.height(10.dp))
                ToolButton(getString(R.string.creators), Icons.Outlined.Group, action = openCreators)
                return@Column
            }
            Text(if (uiState.ramboMode) getString(R.string.no_survivors) else getString(R.string.no_drivers), color = OnSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (disabled) {
                val explanation = when {
                    detectedDeviceProfile.hasArmModel -> R.string.panvk_check
                    detectedDeviceProfile.label == "Virtual GPU" || detectedDeviceProfile.otherGpu ||
                        detectedDeviceProfile.legacyAdreno -> R.string.no_confirmed_gpu
                    detectedDeviceProfile.adrenoGeneration == null -> R.string.identify_manually
                    else -> R.string.choose_creators
                }
                Text(getString(explanation), color = Muted, style = type.bodyMedium)
                Spacer(Modifier.height(10.dp))
                ToolButton(getString(R.string.creators), Icons.Outlined.Group, selected = true, action = openCreators)
            } else if (filtered) TextButton(onClick = clear) { Text(getString(R.string.clear_gpu_filter)) }
            else Text(if (uiState.ramboMode) getString(R.string.recruit_creator) else getString(R.string.enable_or_clear), color = Muted, fontSize = 12.sp)
        }
    }

    @Composable
    private fun AddSourceGuideDialog(
        onDismiss: () -> Unit,
        onContinue: () -> Unit,
        onDoNotShowAgain: () -> Unit,
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(getString(R.string.add_creator_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(getString(R.string.open_repo))
                    Text(getString(R.string.copy_repo))
                    Text(getString(R.string.repo_needs_releases))
                }
            },
            confirmButton = { TextButton(onClick = onContinue) { Text(getString(R.string.continue_action)) } },
            dismissButton = { TextButton(onClick = onDoNotShowAgain) { Text(getString(R.string.do_not_show)) } },
        )
    }

    @Composable
    private fun AddSourceDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(getString(R.string.add_github_creator)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(getString(R.string.list_assets))
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text(getString(R.string.owner_repo)) },
                        placeholder = { Text("creator/Driver-Releases") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onAdd(value) }),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { onAdd(value) }) { Text(getString(R.string.add_source)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(getString(R.string.cancel)) } },
        )
    }

    @Composable
    private fun GitHubCodeDialog() {
        val status = loginStatus
        var browserUnavailable by remember(status.code) { mutableStateOf(false) }
        val hide = { showLogin=false; login.acknowledge() }
        AlertDialog(onDismissRequest=hide, title={Text(getString(R.string.github_signin))},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    status.code?.let { code ->
                        Text(getString(R.string.enter_code))
                        Text(code.userCode,color=Accent,fontSize=23.sp,fontWeight=FontWeight.Bold)
                        Button(onClick={
                            val copied = copyText(getString(R.string.github_code), code.userCode, sensitive = true)
                            browserUnavailable = !copied || runCatching {
                                startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/login/device".toUri()))
                            }.isFailure
                        }) { Text(getString(R.string.copy_code_github)) }
                        if (browserUnavailable) Text(getString(R.string.login_browser), color = Warning)
                        TextButton(onClick={ login.checkApproval() }) { Text(getString(R.string.authorized)) }
                    }
                    if(status.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    status.message?.let { Text(render(it)) }
                }
            },
            confirmButton={TextButton(onClick=hide) { Text(if(status.failed) getString(R.string.close) else getString(R.string.hide)) }},
            dismissButton={TextButton(onClick={ if(status.failed) login.start() else login.cancel() }) {
                Text(if(status.failed) getString(R.string.retry) else getString(R.string.cancel_login))
            }})
    }

    @Composable
    private fun DialogList(
        spacing: androidx.compose.ui.unit.Dp,
        content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
    ) {
        val scroll = rememberLazyListState()
        Box(Modifier.heightIn(max = 560.dp)) {
            LazyColumn(
                modifier = Modifier.padding(end = 12.dp),
                state = scroll,
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content,
            )
            VisibleScrollIndicator(scroll, Modifier.align(Alignment.CenterEnd))
        }
    }

    @Composable
    private fun DriverHelpDialog(onDismiss: () -> Unit, replay: () -> Unit, report: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(getString(R.string.driver_help)) },
            text = {
                DialogList(14.dp) {
                    item { ReportButton(report) }
                    item {
                        HelpSection(
                            getString(R.string.help_why),
                            getString(R.string.help_why_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_start),
                            getString(R.string.help_start_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_keep),
                            getString(R.string.help_keep_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_match),
                            getString(R.string.help_match_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_move),
                            getString(R.string.help_move_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_install),
                            getString(R.string.help_install_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_recover),
                            getString(R.string.help_recover_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_update),
                            getString(R.string.help_update_body),
                        )
                    }
                    item {
                        HelpSection(
                            getString(R.string.help_compare),
                            getString(R.string.help_compare_body),
                        )
                    }
                    item {
                        Text(
                            getString(R.string.help_scope),
                            color = Warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(getString(R.string.got_it)) } },
            dismissButton = { TextButton(onClick = replay) { Text(getString(R.string.start_tour)) } },
        )
    }

    @Composable
    private fun HelpSection(title: String, body: String) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Accent, style = type.titleMedium)
            Text(body, color = OnSurface, style = type.bodyMedium)
        }
    }

    @Composable
    private fun SettingsDialog(
        requestNotifications: () -> Unit, onDismiss: () -> Unit, onAddSource: () -> Unit, onSupport: () -> Unit,
        onChooseFolder: () -> Unit, onReport: () -> Unit,
    ) {
        var directory by rememberSaveable { mutableStateOf(false) }
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        )) {
            if (directory) CatalogDialog(getString(R.string.creators), { directory = false }) { CreatorDirectory(startWithAll = true) }
            SettingsPages(onDismiss, onReport) { page ->
                val scroll = rememberLazyListState()
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        when (page) {
                            SettingsPage.LOOK -> {
                                item { LanguagePicker() }
                                item {
                                    ModeSetting(requireNotNull(mode)) { choice ->
                                        chooseMode(choice)
                                        onDismiss()
                                    }
                                }
                                item {
                                    ToolButton(getString(R.string.replay_guide, getString(requireNotNull(mode).label)), Icons.AutoMirrored.Outlined.MenuBook) {
                                        onDismiss()
                                        startWalkthrough()
                                    }
                                }
                                item { AppearanceOptions(uiState.themeMode, uiState.accentColor, uiState.ramboMode,
                                    ::setThemeMode, ::setAccentColor, ::setRamboMode, uiState.console, ::setConsole) }
                                item {
                                    ToolButton(getString(R.string.coffee), Icons.Outlined.Coffee, action = onSupport)
                                    StudioCredit()
                                }
                            }
                            SettingsPage.UPDATES -> item { AppUpdateSettings(appUpdates, requestNotifications) }
                            SettingsPage.FILES -> {
                                item { DestinationCard(onChooseFolder) }
                                item { AutoUpdateRow() }
                                item { GitHubAccountCard() }
                                item {
                                    SectionTitle(getString(R.string.automatic_downloads), Icons.Outlined.CloudDownload)
                                    CheckRow(getString(R.string.unmetered_network), getString(R.string.unmetered_explain), uiState.wifiOnly) { enabled ->
                                        preferences.wifiOnly = enabled
                                        uiState = uiState.copy(wifiOnly = enabled)
                                        if (preferences.autoUpdate) UpdateScheduler.schedule(this@MainActivity)
                                    }
                                    Text(downloadSummary(preferences.lastUpdateSummary), color = Muted, style = type.bodySmall)
                                }
                                item {
                                    SectionTitle(getString(R.string.matching), Icons.Outlined.Memory)
                                    Text(
                                        if (detectedDeviceProfile.canSelectFamily)
                                            getString(R.string.override_note)
                                        else getString(R.string.override_disabled),
                                        color = Muted,
                                        fontSize = 12.sp,
                                    )
                                    if (!detectedDeviceProfile.canSelectFamily) Text(displayGpu(detectedDeviceProfile.label),
                                        color = Accent, style = type.titleMedium)
                                    (if (detectedDeviceProfile.canSelectFamily) listOf(null, 6, 7, 8) else emptyList()).forEach { generation ->
                                        val label = when (generation) {
                                            null -> getString(R.string.auto_family, displayGpu(detectedDeviceProfile.label))
                                            else -> "Adreno ${generation}xx"
                                        }
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .selectable(preferences.gpuGenerationOverride == generation, role = Role.RadioButton) { setGpuGenerationOverride(generation) }
                                                .heightIn(min = 48.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RadioButton(
                                                selected = preferences.gpuGenerationOverride == generation,
                                                onClick = null, modifier = Modifier.padding(end = 12.dp),
                                            )
                                            Text(label, color = OnSurface)
                                        }
                                    }
                                }
                            }
                            SettingsPage.SOURCES -> {
                                item {
                                    SectionTitle(getString(R.string.creator_updates), Icons.Outlined.Group)
                                    Text(getString(R.string.creator_follow),
                                        color = Muted, style = type.bodyMedium)
                                    FlowRow {
                                        ToolButton(getString(R.string.all_creators), Icons.Outlined.Group) { directory = true }
                                        ToolButton(getString(R.string.add_github_source), Icons.Outlined.Add, action = onAddSource)
                                        ToolButton(getString(R.string.allow_releases), Icons.Outlined.Notifications, action = requestNotifications)
                                    }
                                }
                                items(uiState.sources.filter { it.enabled }, key = { it.repo }) { source ->
                                    CreatorRules(source, requestNotifications)
                                }
                                if (uiState.sources.any { it.custom }) item {
                                    SectionTitle(getString(R.string.custom_sources), Icons.Outlined.Link)
                                    uiState.sources.filter { it.custom }.forEach { source ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(DriverCatalog.displayRepo(source.repo), Modifier.weight(1f), color = OnSurface, fontSize = 12.sp)
                                            TextButton(onClick = {
                                                preferences.customRepos = preferences.customRepos - source.repo
                                                preferences.enabledRepos = preferences.enabledRepos - source.repo
                                                uiState = uiState.copy(sources = allConfiguredSources())
                                                refreshCatalog()
                                            }) { Text(getString(R.string.remove)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    VisibleScrollIndicator(scroll, Modifier.align(Alignment.CenterEnd).padding(vertical = 10.dp, horizontal = 5.dp))
                }
            }
        }
    }

    @Composable
    private fun CreatorRules(source: DriverSource, requestNotifications: () -> Unit) {
        val manual = DriverCatalog.isManual(source.repo)
        var rule by remember(source.repo) { mutableStateOf(preferences.rule(source.repo)) }
        val choices = if (manual) listOf("Notify", "Off") else listOf("Download", "Notify", "Balanced", "Performance", "Off")
        val shownRule = if (manual && rule != "Off") "Notify" else rule
        var unmetered by remember(source.repo) { mutableStateOf(preferences.unmetered(source.repo)) }
        var limit by remember(source.repo) { mutableIntStateOf(preferences.limit(source.repo)) }
        Column(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreatorMark(source.displayName)
                Column(Modifier.weight(1f)) {
                    Text(source.displayName, color = OnSurface, style = type.titleMedium)
                    Text(DriverCatalog.displayRepo(source.repo), color = Muted, style = type.bodySmall)
                }
                CreatorProfileButton(source, uiState)
            }
            Text(creatorSummary(source), color = Muted, style = type.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                choices.forEach { option ->
                    val label = when (option) {
                        "Download" -> R.string.download
                        "Notify" -> R.string.notify
                        "Balanced" -> R.string.balanced
                        "Performance" -> R.string.performance
                        else -> R.string.off
                    }
                    FilterChip(selected = shownRule == option, label = { Text(getString(label)) }, onClick = {
                        rule = option
                        preferences.rule(source.repo, option)
                        if (option == "Notify" && !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) {
                            requestNotifications()
                        }
                    })
                }
            }
            if (!uiState.wifiOnly) CheckRow(getString(R.string.unmetered_only), getString(R.string.skip_metered), unmetered) {
                unmetered = it
                preferences.unmetered(source.repo, it)
            }
            if (source.custom && rule !in setOf("Notify", "Off"))
                Text(getString(R.string.custom_auto), style = type.bodySmall, color = Muted)
            if (manual) Text(getString(R.string.manual_download_only), style = type.bodySmall, color = Muted)
            else ToolButton(if (limit == 0) getString(R.string.no_limit) else getString(R.string.size_limit, limit), Icons.Outlined.SwapVert) {
                limit = when (limit) {
                    0 -> 25
                    25 -> 50
                    50 -> 100
                    else -> 0
                }
                preferences.limit(source.repo, limit)
            }
        }
    }

    @Composable
    private fun LibraryScreen(live: LiveGuide?, onExport: () -> Unit, onImport: () -> Unit, onRelink: (SavedDriver) -> Unit) {
        var query by rememberSaveable { mutableStateOf("") }
        var knownGoodOnly by rememberSaveable { mutableStateOf(false) }
        var storage by rememberSaveable { mutableStateOf(false) }
        var setup by remember { mutableStateOf<String?>(null) }
        var remove by remember { mutableStateOf<SavedDriver?>(null) }
        var forget by remember { mutableStateOf<SavedDriver?>(null) }
        forget?.let { entry ->
            AlertDialog(onDismissRequest={forget=null},title={Text(getString(R.string.forget_title))},
                text={Text(entry.asset.name + "\n\n" + getString(R.string.forget_detail))},
                confirmButton={TextButton(onClick={
                    forget=null
                    runTask({ library.forget(entry) }) {
                        undo = entry
                        uiState = uiState.copy(message = forgottenMessage)
                    }
                }) {Text(getString(R.string.forget))}},dismissButton={TextButton(onClick={forget=null}) {Text(getString(R.string.cancel))}})
        }
        remove?.let { entry ->
            AlertDialog(onDismissRequest={remove=null},title={Text(getString(R.string.delete_title))},
                text={Text(entry.creator + "/" + entry.asset.name + "\n\n" + getString(R.string.delete_detail) + " " + getString(R.string.delete_skip))},
                confirmButton={ TextButton(onClick={
                    remove=null
                    io(R.string.delete_failed) {
                        val uri = entry.documentUri ?: fail(msg(R.string.stale_entry))
                        val folder = preferences.destinationUri ?: fail(msg(R.string.original_folder))
                        val archive = uri.toUri()
                        if (entry.checksum == null || entry.relinked || entry.pinned) fail(msg(R.string.use_files))
                        library.deleteArchive(entry) {
                            val deleted = if (android.os.Build.VERSION.SDK_INT >= 29 && archive.isDownloadItem()) {
                                DownloadsDirectory(this@MainActivity, entry.creator).delete(entry)
                            } else {
                                if (folder.isDownloadsFolder() || folder.authority != archive.authority ||
                                    android.provider.DocumentsContract.getTreeDocumentId(folder) !=
                                        android.provider.DocumentsContract.getTreeDocumentId(archive))
                                    fail(msg(R.string.original_folder))
                                val directory = androidx.documentfile.provider.DocumentFile.fromTreeUri(this@MainActivity, folder)
                                    ?.findFile(DriverCatalog.safeFileName(entry.creator))
                                val doc = directory?.listFiles()?.singleOrNull { it.uri == archive }
                                if (doc == null || !doc.isFile || !validArchiveName(doc.name.orEmpty(), entry.asset) ||
                                    !checkArchive(this@MainActivity, entry).verified())
                                    fail(msg(R.string.archive_protected))
                                doc.delete()
                            }
                            if (deleted) preferences.unmarkDownloaded(entry.asset, folder)
                            deleted
                        }
                        getString(R.string.archive_removed)
                    }
                }) { Text(getString(R.string.delete_file)) } }, dismissButton={TextButton(onClick={remove=null}) { Text(getString(R.string.cancel)) }})
        }
        setup?.let { preview ->
            AlertDialog(onDismissRequest={setup=null},title={Text(getString(R.string.share_setup))},text={Text(preview)},
                confirmButton={TextButton(onClick={
                    runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, preview)
                    }, getString(R.string.share_setup))) }.onFailure { uiState = uiState.copy(message = getString(R.string.share_setup_failed)) }
                    setup=null
                }) {Text(getString(R.string.share))}},dismissButton={TextButton(onClick={setup=null}){Text(getString(R.string.cancel))}})
        }
        val linked = remember(uiState.library) { uiState.library.filter { it.documentUri != null } }
        var problemsOnly by remember { mutableStateOf(false) }
        val changed = remember(uiState.library, uiState.releases) { replacements(uiState.library, uiState.releases) }
        val issues = remember(checks, changed, savedByKey) {
            checks.filterValues { it.problem }.keys + changed.filterValues { (_, asset) ->
                savedByKey[asset.archiveKey]?.documentUri == null
            }.keys
        }
        var tools by rememberSaveable { mutableStateOf(false) }
        val copies = remember(linked) { linked.filter { it.checksum != null }.groupBy { it.checksum } }
        val successes = remember(uiState.library) {
            uiState.library.associate { it.asset.archiveKey to it.currentSuccesses() }
        }
        val sorted = remember(uiState.library) { uiState.library.sortedByDescending { it.pinned } }
        val entries = if (live != null) listOfNotNull(live.file) else remember(sorted, problemsOnly, issues, pinnedOnly, storage, knownGoodOnly, query) {
            sorted.filter { entry ->
                (!problemsOnly || issues.isEmpty() || entry.asset.archiveKey in issues) &&
                    (!pinnedOnly || entry.pinned) && (!storage || entry.documentUri != null) &&
                    entry.matchesSearch(query, if (knownGoodOnly) successes[entry.asset.archiveKey].orEmpty() else null) {
                        getString(it.label)
                    }
            }
        }
        val scroll = rememberLazyListState()
        androidx.compose.runtime.LaunchedEffect(live?.file?.asset?.archiveKey) {
            if (live != null) scroll.scrollToItem(0)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 970.dp).fillMaxSize(), state = scroll, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    if (uiState.library.isNotEmpty()) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(if (uiState.ramboMode) getString(R.string.loadout) else getString(R.string.my_drivers), color = OnSurface, style = type.headlineSmall)
                            val downloaded = linked.count { checks[it.asset.archiveKey]?.problem == false }
                            val bookmarks = uiState.library.count { it.documentUri == null && !it.removedByUser && !it.fromBackup }
                            val history = uiState.library.size - linked.size - bookmarks
                            Text(listOfNotNull(getString(R.string.downloaded_count, downloaded), getString(R.string.bookmark_count, bookmarks),
                                if (history > 0) getString(R.string.history_count, history) else null).joinToString("    "),
                                color = Muted, style = type.bodySmall)
                        }
                        ToolButton(getString(R.string.storage_backup), Icons.Outlined.FolderOpen, tools || storage) { tools = !tools }
                    }
                    library.error()?.let { Text(render(it), color = Warning) }
                    if (tools && uiState.library.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={storage=!storage; problemsOnly=false}) {Text(if (storage) getString(R.string.all_entries) else getString(R.string.storage))}
                        OutlinedButton(enabled = linked.isNotEmpty(), onClick = {
                            if (deepScan) {
                                inspection?.cancel()
                                deepScan = false
                                inspectFiles(uiState.library, false)
                            } else {
                                storage = true
                                pinnedOnly = false
                                knownGoodOnly = false
                                query = ""
                                problemsOnly = false
                                inspectFiles(uiState.library, true)
                            }
                        }) { Text(if (deepScan) getString(R.string.stop_check) else getString(R.string.check_all, linked.size)) }
                        OutlinedButton(onClick = onExport, enabled = library.error() == null) { Text(getString(R.string.export_library)) }
                        OutlinedButton(onClick = onImport) { Text(getString(R.string.import_merge)) }
                    }
                }
                if (live == null && uiState.library.isNotEmpty()) item {
                    if (deepScan) {
                        Text(getString(R.string.verifying_files, linked.size), color = Muted)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else if (checks.values.any { it.verified() || it == FileCheck.NO_HASH }) {
                        Text(getString(R.string.check_totals, checks.values.count { it.verified() }, checks.values.count { it == FileCheck.NO_HASH }), color = OnSurface)
                    }
                    if (issues.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(getString(R.string.to_review, issues.size), Modifier.weight(1f), color = Warning, fontWeight = FontWeight.Bold)
                            TextButton(onClick = {
                                problemsOnly = !problemsOnly
                                if (problemsOnly) { pinnedOnly = false; storage = false; knownGoodOnly = false; query = "" }
                            }) { Text(if (problemsOnly) getString(R.string.all_files) else getString(R.string.problems_only)) }
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val wide = maxWidth >= 390.dp + 260.dp * LocalDensity.current.fontScale
                        val filters = @Composable {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = pinnedOnly, onClick = { pinnedOnly = !pinnedOnly },
                                    label = { Text(getString(R.string.pins)) }, leadingIcon = { Icon(Icons.Outlined.PushPin, null, Modifier.size(17.dp)) })
                                FilterChip(selected = knownGoodOnly, onClick = { knownGoodOnly = !knownGoodOnly },
                                    label = { Text(getString(R.string.good_only)) }, leadingIcon = { Icon(Icons.Outlined.CheckCircle, null, Modifier.size(17.dp)) })
                                if (storage && !tools) ToolButton(getString(R.string.storage), Icons.Outlined.Close, true) { storage = false }
                            }
                        }
                        if (wide && (!storage || tools)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SearchField(query, { query = it }, getString(R.string.search_library), Modifier.weight(1f))
                                filters()
                            }
                        } else {
                            Column {
                                SearchField(query, { query = it }, getString(R.string.search_library), Modifier.fillMaxWidth())
                                filters()
                            }
                        }
                    }
                }
                if (entries.isEmpty()) item {
                    if (uiState.library.isEmpty()) {
                        if (!libraryReady) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else if (library.error() != null) ToolButton(getString(R.string.import_library), Icons.Outlined.Restore, action = onImport)
                        else EmptyLibrary({ selectedTab = Destination.DRIVERS }, onImport)
                    } else {
                        Text(getString(R.string.library_empty_filter), color = Muted)
                        TextButton(onClick = {
                            pinnedOnly = false
                            knownGoodOnly = false
                            storage = false
                            problemsOnly = false
                            query = ""
                        }) { Text(getString(R.string.clear_filters)) }
                    }
                }
                items(entries, key = { it.asset.archiveKey }) { entry ->
                    var more by rememberSaveable { mutableStateOf(false) }
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val good = successes[entry.asset.archiveKey]?.firstOrNull {
                                it.game.isNotBlank() && (query.isBlank() || it.game.contains(query, true))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CreatorMark(entry.creator)
                                Column(Modifier.weight(1f)) {
                                    Text(entry.releaseTitle.ifBlank { entry.asset.name }, color = OnSurface, style = type.titleMedium)
                                    Text("${entry.creator}  ·  ${getString(entry.verdict.label)}", color = Muted, style = type.bodySmall)
                                }
                                IconButton(modifier = Modifier.focusOutline(), onClick = {
                                    val pin = !entry.pinned
                                    io {
                                        library.setPinned(entry, pin)
                                        getString(if (pin) R.string.driver_pinned else R.string.driver_unpinned)
                                    }
                                }) {
                                    if (entry.pinned) Icon(Icons.Filled.PushPin, getString(R.string.unpin), tint = Accent)
                                    else Icon(Icons.Outlined.PushPin, getString(R.string.pin), tint = Muted)
                                }
                            }
                            if (good != null) Text(listOf(getString(R.string.worked_for, good.game), good.emulator, formatDate(good.date))
                                .filter(String::isNotBlank).joinToString(" · "), color = Accent, style = type.labelLarge)
                            if (entry.releaseTitle.isNotBlank() && entry.releaseTitle != entry.asset.name) {
                                Text(entry.asset.name, color = OnSurface, style = type.bodyMedium)
                            }
                            val status = checks[entry.asset.archiveKey]
                            val current = changed[entry.asset.archiveKey]
                            val busy = entry.asset.downloadUrl in uiState.downloadingUrls
                            val hasFile = entry.documentUri != null && status?.problem != true
                            val description = when {
                                entry.removedByUser -> getString(R.string.deleted_with_history)
                                entry.documentUri == null && entry.fromBackup -> getString(R.string.restored_link)
                                entry.documentUri == null -> getString(R.string.saved_later)
                                status == null -> getString(R.string.checking_file)
                                status.problem -> getString(status.label)
                                entry.relinked -> getString(R.string.readonly_file)
                                else -> getString(R.string.downloaded)
                            }
                            if (status == FileCheck.DISCONNECTED) Text(description, color = Warning, style = type.bodyMedium)
                            else Text("$description  ·  ${formatBytes(entry.asset.sizeBytes)}",
                                color = if (status?.problem == true) Warning else Muted, style = type.bodySmall)
                            if (status?.verified() == true || status == FileCheck.NO_HASH) Text(getString(status.label), color = Accent)
                            if (current != null) {
                                val (release, replacement) = current
                                val newer = savedByKey[replacement.archiveKey]
                                Text(getString(R.string.listing_changed), color = Warning)
                                val change = if (entry.asset.id == replacement.id) getString(R.string.listing_difference)
                                    else getString(R.string.listing_ids, entry.asset.id, replacement.id)
                                Text(change, color = Muted, fontSize = 12.sp)
                                if (newer?.documentUri == null) OutlinedButton(
                                    onClick = { pendingArchive = archiveRequest(release, replacement, force = true) },
                                    enabled = !busy,
                                ) { Text(getString(R.string.download_separate)) }
                                else Text(getString(R.string.listed_saved), color = Accent)
                            }
                            if (status?.problem == true && entry.checksum == null && current == null) {
                                Text(getString(R.string.download_for_checksum), color = Muted)
                            }
                            if (storage && entry.documentUri != null) {
                                TextButton(enabled = !deepScan, onClick = {
                                    runTask({ checkArchive(this@MainActivity, entry) }) { result ->
                                        if (savedByKey[entry.asset.archiveKey] == entry) checks = checks + (entry.asset.archiveKey to result)
                                    }
                                }) { Text(getString(R.string.check_file)) }
                                if ((copies[entry.checksum]?.map { it.documentUri }?.distinct()?.size ?: 0) > 1) Text(getString(R.string.same_checksum), color = Accent)
                            }
                            if (more) entry.results.asReversed().forEach { r ->
                                Text(listOf(r.game, r.emulator, displayGpu(r.gpu), getString(r.verdict.label), formatDate(r.date))
                                    .filter(String::isNotBlank).joinToString(" · "), color = OnSurface, style = type.bodyMedium)
                                if(r.notes.isNotBlank()) Text(r.notes,color=Muted)
                                TextButton(onClick={ setup="${r.game}\n${r.emulator} • ${r.gpu}\n${entry.creator} / ${entry.asset.name}\n${getString(r.verdict.label)}" }) { Text(getString(R.string.share_setup)) }
                            }
                            if (entry.results.isEmpty() && entry.game.isNotBlank()) Text(entry.game, color = OnSurface)
                            if (entry.results.isEmpty() && entry.emulator.isNotBlank()) Text(entry.emulator, color = Muted)
                            if (entry.results.isEmpty() && entry.notes.isNotBlank()) Text(entry.notes, color = Muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            HorizontalDivider(color = Line)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (hasFile) ToolButton(getString(entry.asset.importAction), Icons.AutoMirrored.Outlined.MenuBook, guided = live != null) {
                                    if (live != null) live.install() else guideEntry = entry
                                }
                                ToolButton(getString(R.string.log_test), Icons.Outlined.EditNote) { editingDriver = entry }
                                if (entry.checksum != null && (!hasFile || storage)) {
                                    OutlinedButton(onClick = { onRelink(entry) }, enabled = !busy) { Text(getString(R.string.relink)) }
                                }
                                if (current == null && !hasFile) TextButton(
                                    onClick = { reviewSaved(entry) },
                                    enabled = !busy,
                                ) {
                                    Text(when {
                                        busy -> getString(R.string.downloading)
                                        status?.problem == true -> getString(R.string.new_copy)
                                        entry.documentUri == null -> getString(R.string.download)
                                        else -> getString(R.string.download_again)
                                    })
                                }
                                ToolButton(if (more) getString(R.string.show_less) else if (entry.results.isEmpty()) getString(R.string.show_more) else if (entry.results.size == 1) getString(R.string.more_one_test) else getString(R.string.more_tests, entry.results.size),
                                    if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, more) { more = !more }
                            }
                            if (more) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (hasFile) {
                                    ToolButton(getString(R.string.open_file), Icons.AutoMirrored.Outlined.OpenInNew) { openDriver(entry, share = false) }
                                    ToolButton(getString(R.string.share_file), Icons.Outlined.Share) { openDriver(entry, share = true) }
                                    if (current == null) ToolButton(getString(R.string.download_again), Icons.Outlined.Refresh, enabled = !busy) {
                                        reviewSaved(entry)
                                    }
                                }
                                if (hasFile && !entry.relinked && entry.checksum != null) {
                                    TextButton(onClick = { remove = entry }, enabled = !entry.pinned && !busy,
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(getString(R.string.delete_file)) }
                                }
                                if (hasFile && entry.checksum == null) Text(getString(R.string.old_unverified), color = Warning, style = type.bodySmall)
                                TextButton(onClick = { forget = entry }, enabled = !entry.pinned && !busy) { Text(getString(R.string.forget)) }
                                if(entry.pinned) Text(if (hasFile && !entry.relinked) getString(R.string.unpin_delete) else getString(R.string.unpin_forget),color=Muted,fontSize=12.sp)
                            }
                        }
                    }
                }
            }
            VisibleScrollIndicator(scroll, Modifier.align(Alignment.CenterEnd))
        }
    }

    @Composable
    private fun DriverNotesDialog(entry: SavedDriver, onDismiss: () -> Unit, onSave: (SavedDriver) -> Job) {
        var saving by remember(entry) { mutableStateOf(false) }
        var game by rememberSaveable(entry.asset.archiveKey) { mutableStateOf(entry.game) }
        var emulator by rememberSaveable(entry.asset.archiveKey) { mutableStateOf(entry.emulator) }
        var notes by rememberSaveable(entry.asset.archiveKey) { mutableStateOf(entry.notes) }
        var verdict by rememberSaveable(entry.asset.archiveKey) { mutableStateOf(entry.verdict) }
        AlertDialog(onDismissRequest = onDismiss, title = { Text(getString(R.string.game_notes)) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(entry.asset.name, fontSize = 12.sp)
                OutlinedTextField(game, { game = it.take(200) }, label = { Text(getString(R.string.game_title)) })
                OutlinedTextField(emulator, { emulator = it.take(200) }, label = { Text(getString(R.string.emulator_version)) })
                DriverVerdict.entries.forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { verdict = option }) {
                        RadioButton(verdict == option, { verdict = option }); Text(getString(option.label))
                    }
                }
                OutlinedTextField(notes, { notes = it.take(4000) }, label = { Text(getString(R.string.notes_hint)) }, minLines = 3)
            }
        }, confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                val result = GameResult(game, emulator, detectedDeviceProfile.label, verdict, notes, Instant.now().toString())
                onSave(entry.copy(game = game, emulator = emulator, notes = notes, verdict = verdict,
                    results = entry.results + result)).invokeOnCompletion { saving = false }
            }) { Text(if (saving) getString(R.string.saving) else getString(R.string.save)) }
        },
            dismissButton = { TextButton(onClick = onDismiss) { Text(getString(R.string.cancel)) } })
    }

    @Composable
    private fun StudioCredit() {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = ::openStudio).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(getString(R.string.built_by), color = Muted, style = type.labelSmall)
                Text("Chosen Man Studio", color = OnSurface, style = type.titleMedium)
                Text("chosenman.studio", color = Accent, fontSize = 12.sp)
            }
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, getString(R.string.open_studio), tint = Muted, modifier = Modifier.size(18.dp))
        }
    }
}

private fun formatStars(value: Int): String = when {
    value >= 1000 -> DecimalFormat("0.#k").format(value / 1000.0)
    else -> value.toString()
}

internal fun formatBytes(value: Long): String = when {
    value >= 1024L * 1024 -> String.format(java.util.Locale.getDefault(), "%.1f MB", value / (1024.0 * 1024.0))
    value >= 1024 -> String.format(java.util.Locale.getDefault(), "%.0f KB", value / 1024.0)
    else -> "$value B"
}

internal fun formatDate(value: String): String = try {
    DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(value))
} catch (_: Exception) { value.take(10) }
