package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Login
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var preferences: AppPreferences
    private var mode by mutableStateOf<AppMode?>(null)
    private var replayTour by mutableStateOf(false)
    private var guideRun by mutableStateOf(0)
    private var completedTours by mutableStateOf(emptySet<String>())
    private var sharedGame by mutableStateOf(false)
    private var guideEntry by mutableStateOf<SavedDriver?>(null)

    private fun chooseMode(choice: AppMode) {
        preferences.chooseMode(choice)
        mode = choice
        replayTour = choice.name in completedTours && preferences.tourStep(choice) != null
        sharedGame = false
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
    private var depth by mutableStateOf(1)
    private var compare by mutableStateOf<DriverRelease?>(null)
    private var undo by mutableStateOf<SavedDriver?>(null)
    private var pendingImport by mutableStateOf<String?>(null)
    private var pendingCount by mutableStateOf(0)
    private var pendingDuplicates by mutableStateOf(0)
    private var savedByKey by mutableStateOf<Map<String, SavedDriver>>(emptyMap())
    private var savedUrls by mutableStateOf<Set<String>>(emptySet())
    private var checks by mutableStateOf<Map<String, FileCheck>>(emptyMap())
    private var deepScan by mutableStateOf(false)
    private var libraryReady by mutableStateOf(false)
    private var transfersReady by mutableStateOf(false)
    private var folderReady by mutableStateOf<Boolean?>(null)
    private var folderCheck: Job? = null

    private fun writableFolder(uri: Uri): String {
        val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, uri)
        check(root != null && root.isDirectory && root.canRead() && root.canWrite()) { "Choose a writable download folder." }
        return root.name ?: "Selected folder"
    }

    private fun checkGuideFolder() {
        folderCheck?.cancel()
        val folder = preferences.destinationUri
        if (folder == null) { folderReady = false; return }
        folderReady = null
        folderCheck = activityScope.launch {
            val valid = withContext(Dispatchers.IO) { runCatching { writableFolder(folder) }.isSuccess }
            if (isActive && folder == preferences.destinationUri) folderReady = valid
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
                ?: error("This record changed. Select it again in My drivers.")
            check(entry.checksum != null) { "No saved checksum. Download a new copy instead." }
            check(uri.scheme == "content" && checkArchive(this, entry.copy(documentUri = uri.toString())).verified()) {
                "That file doesn’t match the original download. Your saved driver is unchanged."
            }
            check(entry.documentUri != uri.toString()) { "This file is already linked." }
            val alreadyGranted = contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                library.relink(entry, uri.toString())
            } catch (error: Exception) {
                if (!alreadyGranted) releaseReadGrant(uri)
                throw error
            }
            if (entry.relinked) entry.documentUri?.let { releaseReadGrant(it.toUri()) }
        }) {
            uiState = uiState.copy(message = "File verified and linked. Your tests and notes are unchanged.")
        }
    }

    private fun releaseReadGrant(uri: Uri) {
        runCatching { contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private fun <T> runTask(action: () -> T, success: (T) -> Unit): Job =
        activityScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action() }
                success(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                uiState = uiState.copy(message = failure.message ?: "Operation failed")
            }
        }

    private fun io(action: () -> String) = runTask(action) { message ->
        uiState = uiState.copy(message = message)
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("tab", selectedTab)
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
    private var selectedTab by mutableStateOf("Drivers")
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
        sharedGame = savedInstanceState?.getBoolean("sharedGame") == true
        library = (application as DriverDriverApp).library
        authStore = GitHubAuthStore(this)
        detectedDeviceProfile = DeviceProfile("Detecting device…", null)
        deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
        uiState = uiState.copy(
            destinationName = preferences.destinationName,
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
            message = library.error(),
        )
        pinnedOnly = savedInstanceState?.getBoolean("pinnedOnly") ?: false
        selectedTab=savedInstanceState?.getString("tab") ?: "Drivers"
        uiState=uiState.copy(searchQuery=savedInstanceState?.getString("search").orEmpty())
        activityScope.launch {
            withContext(Dispatchers.IO) { library.all() }
            library.entries.collect { rows ->
                savedByKey = rows.associateBy { it.asset.archiveKey }
                savedUrls = rows.map { it.asset.downloadUrl }.toSet()
                val current = rows.mapNotNull { entry -> entry.documentUri?.let { entry.asset.archiveKey to it } }.toMap()
                if (links != current) {
                    checks = checks.filterKeys { links[it] != null && links[it] == current[it] }
                    links = current
                    inspectFiles(rows, false)
                }
                uiState = uiState.copy(library = rows, message = library.error() ?: uiState.message)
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
            if(!initial && finished.isNotEmpty()) io { finished.last().outputData.getString("message") ?: "Transfer cancelled" }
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
                        githubDeviceCode=null,message=status.message)
                    showLogin=status.failed
                    if(status.user!=null) {
                        login.acknowledge()
                        if(uiState.loadingState==LoadingState.LOADING) refreshAfterLogin=true else refreshCatalog()
                    }
                }
            }
        }
        setContent {
            DriverDriverTheme(uiState.themeMode, uiState.accentColor, uiState.ramboMode, uiState.console) { DriverDriverScreen() }
        }
        activityScope.launch {
            detectedDeviceProfile = withContext(Dispatchers.Default) { DeviceAdvisor.detect() }
            deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
            preferences.configureCreators(detectedDeviceProfile)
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
                description = "Custom GitHub driver source",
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
                if (token==null && uiState.githubUser!=null) uiState=uiState.copy(githubUser=null,message="Sign in again to use your GitHub allowance.")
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
                if (!refreshAfterLogin && snapshot.failures.values.any { it.contains("sign-in expired") }) uiState=uiState.copy(githubUser=null)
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
                    message = error.message ?: "Could not reach GitHub",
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
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            writableFolder(uri)
        }) { name ->
            folderCheck?.cancel()
            folderReady = true
            preferences.selectDestination(uri, name)
            uiState = uiState.copy(
                destinationName = name,
                message = if (mode == AppMode.SIMPLE || mode?.showTour(completedTours, replayTour) == true) null else "Downloads will be saved to $name",
            )
            if (!deepScan) inspectFiles(uiState.library, false)
        }
    }

    private fun setAutoUpdate(enabled: Boolean) {
        if (enabled && preferences.destinationUri == null) {
            uiState = uiState.copy(message = "Choose a download folder before enabling automatic updates.")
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
        uiState = uiState.copy(
            sources = uiState.sources.map { if (it.repo == source.repo) it.copy(enabled = it.repo in enabled) else it },
            sourceErrors = uiState.sourceErrors.filterKeys { it in enabled },
        )
        if(source.repo in enabled) refreshCatalog(setOf(source.repo))
    }

    private fun addCustomSource(repo: String): Boolean {
        val normalized = repo.trim().removePrefix("https://github.com/").removeSuffix("/")
        if (!DriverCatalog.isValidRepo(normalized)) {
            uiState = uiState.copy(message = "Use the GitHub format owner/repository.")
            return false
        }
        if (allConfiguredSources().any { it.repo.equals(normalized,true) }) {
            uiState=uiState.copy(message="Creator already listed. Enable it under Creators.")
            return true
        }
        preferences.rule(normalized, "Notify")
        preferences.customRepos = preferences.customRepos + normalized
        preferences.enabledRepos = preferences.enabledRepos + normalized
        refreshCatalog(setOf(normalized))
        return true
    }

    private fun download(creator: String, asset: DriverAsset, releaseTitle: String = asset.name, releaseUrl: String = "", force:Boolean=false) {
        val destination = preferences.destinationUri
        if (destination == null) {
            uiState = uiState.copy(message = if (uiState.ramboMode) "No extraction point. Choose a download folder first." else "Choose a download folder first.")
            return
        }
        if (asset.downloadUrl in uiState.downloadingUrls) return
        val entry=SavedDriver(asset,creator,releaseTitle,releaseUrl)
        val payload = DriverLibrary.encode(entry).toString()
        if (payload.toByteArray().size + destination.toString().toByteArray().size > 4000) {
            uiState=uiState.copy(message="This archive reference is too long to queue.")
            return
        }
        val request=OneTimeWorkRequestBuilder<ArchiveWorker>()
            .setInputData(workDataOf("folder" to destination.toString(),"entry" to payload,"force" to force))
            .addTag("archives").addTag(asset.downloadUrl).build()
        work.enqueueUniqueWork(asset.downloadUrl,ExistingWorkPolicy.KEEP,request)
    }

    override fun onResume() {
        super.onResume()
        appUpdates.refresh()
        login.resume()
        if (mode?.showTour(completedTours, replayTour) == true) checkGuideFolder()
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
                uiState = uiState.copy(message = "${result.label}. Open My drivers to relink or download a new copy.")
                return@runTask
            }
            val uri = entry.documentUri?.toUri() ?: return@runTask
            if (!share) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/zip")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                    .onFailure { uiState = uiState.copy(message = "No compatible opener. Select the archive inside your emulator.") }
                return@runTask
            }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(entry.asset.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Open driver with"))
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
        uiState = uiState.copy(githubUser = null, message = "Signed out of GitHub.")
        if (uiState.loadingState == LoadingState.LOADING) refreshAfterLogin = true else refreshCatalog()
    }

    private fun openNotificationSettings() {
        runCatching {
            startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
        }.onFailure { uiState = uiState.copy(message = "Manage alerts in Android Settings → Notifications.") }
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
            uiState = uiState.copy(message = "Saved to My drivers")
        }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun DriverDriverScreen() {
        var choosingMode by rememberSaveable { mutableStateOf(false) }
        if (mode == null || choosingMode) {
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
        androidx.activity.compose.BackHandler(simple && sharedGame) { sharedGame = false }
        var incoming by rememberSaveable { mutableStateOf(if(intent.action==Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(1024) else null) }
        incoming?.let { url ->
            val release = Regex("""https://github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)/releases/tag/([A-Za-z0-9_.+-]{1,160})/?""").matchEntire(url)
            val report = Regex("""https://(?:www\.)?emuready\.com/listings/([a-fA-F0-9-]{36})/?""").matchEntire(url)
            val valid = release!=null || report!=null
            AlertDialog(onDismissRequest={ incoming=null },title={Text(if(valid) "Review shared link?" else "Unsupported link")},
                text={Text(if(valid) url else "Share a GitHub release tag or an EmuReady listing URL.")},
                confirmButton={ if(valid) TextButton(onClick={
                    incoming=null
                    if (release != null) runTask({
                        GitHubClient().release(release.groupValues[1], release.groupValues[2])
                    }) { details ->
                        releaseDetails = details
                        uiState = uiState.copy(message = "Review the release and source on GitHub before use.")
                    } else if (report != null) runTask({ EmuReadyClient().detail(report.groupValues[1]) }) { row ->
                        session.selected.value=CommunityGame("", "Shared report","",1)
                        session.reports.value=listOf(row)
                        session.details.value=mapOf(row.id to row)
                        session.more.value=false
                        session.total.value=1
                        if (simple) sharedGame = true else selectedTab = "Games"
                        uiState = uiState.copy(message = "Shared EmuReady report loaded")
                    }
                }) { Text("Review") } }, dismissButton={TextButton(onClick={incoming=null}) {Text("Close")}})
        }
        var showAddSource by remember { mutableStateOf(false) }
        var showAddSourceGuide by remember { mutableStateOf(false) }
        var showHelp by remember { mutableStateOf(false) }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var showTips by rememberSaveable { mutableStateOf(false) }
        val openTips = { showTips = true }
        val requestAddSource: () -> Unit = {
            if (preferences.skipAddSourceGuide) showAddSource = true else showAddSourceGuide = true
        }
        val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            appUpdates.refresh()
            if (!granted) uiState = uiState.copy(message = "Android alerts are off. You can still check for app updates in Settings.")
        }
        val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) useDestination(uri)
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
            if (uri != null) io {
                val backup = data ?: library.exportJson()
                contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(backup) }
                    ?: error("Cannot write backup")
                "Library exported"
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
                            require(length + n <= DriverLibrary.MAX_BACKUP_CHARS) { "Backup exceeds 4 million characters" }
                            append(buf,0,n)
                        }
                    }
                } ?: error("Cannot read backup")
                val rows = try { DriverLibrary.importRows(data) } catch (_: org.json.JSONException) {
                    error("Choose a Driver Driver library backup (.json).")
                }
                require(rows.isNotEmpty()) { "No valid GitHub archives found in this backup" }
                val known=library.all().map { it.asset.archiveKey }.toSet()
                val count = rows.count { it.asset.archiveKey !in known }
                Triple(data, count, org.json.JSONObject(data).getJSONArray("entries").length() - count)
            }) { (data, count, skipped) ->
                pendingCount = count
                pendingDuplicates = skipped
                pendingImport = data
            }
        }
        pendingImport?.let { data ->
            AlertDialog(onDismissRequest={pendingImport=null},title={Text("Import library?")},
                text = { Text("New drivers  $pendingCount\nDuplicates or invalid entries skipped  $pendingDuplicates\n\nExisting notes stay. Relink files or download them again. Unreadable records are backed up before recovery.") },
                confirmButton={ TextButton(onClick={pendingImport=null; io { library.importJson(data); "Library restored" }}) { Text("Merge") } },
                dismissButton={ TextButton(onClick={pendingImport=null}) { Text("Cancel") } })
        }

        val pages = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        val downloadPick: (SimplePick) -> Unit = { pick ->
            uiState = uiState.copy(message = null)
            val release = pick.release
            download(release.sourceRepo.substringBefore('/'), pick.asset, release.title, release.htmlUrl)
        }
        val guide = if (tour) androidx.compose.runtime.key(activeMode, guideRun) {
            androidx.compose.runtime.LaunchedEffect(activeMode) { checkGuideFolder() }
            rememberLiveGuide(activeMode, preferences, uiState, detectedDeviceProfile, checks,
                folderReady = folderReady, observersReady = libraryReady && transfersReady,
                onFinish = {
                    preferences.finishTour(activeMode)
                    completedTours = preferences.completedTours
                    replayTour = false
                    if (uiState.message?.startsWith("Saved ") == true) uiState = uiState.copy(message = null)
                },
                onRetry = { refreshCatalog() },
                onNotes = { editingDriver = it },
                onDownload = downloadPick,
                onDrivers = { guideLibrary = false },
            )
        } else null
        val live = guide?.takeUnless { guidePaused }
        val currentTab = when {
            live == null -> selectedTab
            live.needsLibrary && guideLibrary -> "My drivers"
            else -> "Drivers"
        }
        val guideTab = if (live?.action == GuideAction.INSTALL && !guideLibrary) "My drivers" else null
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val insets = WindowInsets.safeDrawing.asPaddingValues()
            val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
            val usableWidth = maxWidth - insets.calculateStartPadding(direction) - insets.calculateEndPadding(direction)
            val inline = usableWidth >= 508.dp + 305.dp * LocalDensity.current.fontScale
            val fieldRail = usableWidth >= 680.dp && maxWidth > maxHeight
            val selectTab: (String) -> Unit = {
                selectedTab = it
                if (live != null) {
                    if (it == "Games" || it == "My drivers" && !live.needsLibrary) guidePaused = true
                    else guideLibrary = it == "My drivers"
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
                                sharedGame && live == null, { sharedGame = false }, openTips, { showHelp = true }, { showSettings = true },
                                { refreshCatalog() }, uiState.loadingState == LoadingState.LOADING,
                            ) else DriverHeader(currentTab, inline, selectTab, guideTab = guideTab,
                                star = { openProjectOnGitHub() }, coffee = openTips,
                                help = { showHelp = true }, settings = { showSettings = true })
                            if (live == null) AppUpdateBanner(appUpdates)
                            uiState.message?.takeUnless { live != null && it.startsWith("Saved ") }?.let { message ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(message, modifier = Modifier.weight(1f), color = OnSurface, style = type.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    if(loginStatus.busy) TextButton(onClick={showLogin=true}) { Text("View code") }
                                    undo?.let { old -> TextButton(onClick={ undo=null; saveLibraryEntry(old) }) { Text("Undo") } }
                                    TextButton(onClick = { undo=null; uiState = uiState.copy(message = null) }) { Text("Dismiss") }
                                }
                            }
                        }
                        if (live != null) GuideBar(live, activeMode, currentTab, detectedDeviceProfile.label, uiState.ramboMode)
                        else if (guide != null) Row(
                            Modifier.fillMaxWidth().background(AccentDim).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Guide paused", Modifier.weight(1f), style = type.labelLarge, color = OnSurface)
                            TextButton(onClick = { guidePaused = false }) { Text("Resume") }
                            TextButton(onClick = guide.skip) { Text("Skip") }
                        }
                        ConsoleHeaderStripe()
                    }
                },
                bottomBar = {
                    Column(Modifier.background(Panel).navigationBarsPadding().imePadding()) {
                        if (uiState.downloadingUrls.isNotEmpty()) {
                            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                val total = uiState.downloadProgress.values.sum()
                                Text((if(uiState.downloadingUrls.size==1) uiState.downloadingUrls.first().substringAfterLast('/').take(42) else "${uiState.downloadingUrls.size} downloads")+" • ${formatBytes(total)} received", Modifier.weight(1f), color = Accent, fontSize = 12.sp)
                                TextButton(onClick = { work.cancelAllWorkByTag("archives") }) { Text("Cancel all") }
                            }
                        }
                        if (!simple && !inline && !WindowInsets.isImeVisible) CompactDestinations(currentTab, selectTab, guideTab)
                    }
                },
            ) { padding ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) content@{
                    if (simple && (!sharedGame || live != null)) {
                        SimpleHome(uiState, live, detectedDeviceProfile, checks,
                            onFolder = { folderPicker.launch(null) },
                            onRefresh = { refreshCatalog() },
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
                    val showPins: () -> Unit = { selectedTab = "My drivers"; pinnedOnly = pins > 0 }
                    Row(Modifier.fillMaxSize()) {
                        if (rail) FieldPoster(Modifier.width((this@content.maxWidth * .28f).coerceIn(168.dp, 290.dp)).fillMaxHeight(), false, pins, showPins)
                        Column(Modifier.weight(1f)) {
                            if (field && !rail && this@content.maxHeight > 520.dp)
                                FieldPoster(Modifier.fillMaxWidth().height(158.dp), true, pins, showPins)
                            Box(Modifier.weight(1f)) {
                                val tab = if (simple) "Games" else currentTab
                                pages.SaveableStateProvider(tab) {
                                    if (tab == "My drivers") {
                                        LibraryScreen(
                                            live = live,
                                            onRelink = { entry ->
                                                pendingLink = entry.asset.archiveKey
                                                linkPicker.launch(arrayOf("*/*"))
                                            },
                                            onExport = {
                                                runTask({ library.exportJson() }) { data ->
                                                    session.backup = data
                                                    exportLibrary.launch("driver-driver-library.json")
                                                }
                                            },
                                            // Some Android 8 document providers return a generic MIME type for .json.
                                            onImport = { importLibrary.launch(arrayOf("*/*")) },
                                        )
                                    } else if (tab == "Games") {
                                        val gameReleases = remember(uiState.releases, uiState.sources, uiState.deviceProfile,
                                            uiState.stableOnly, uiState.recommendedOnly) {
                                            val active = uiState.sources.filter { it.enabled }.map { it.repo }.toSet()
                                            DeviceAdvisor.eligible(uiState.releases.filter { it.sourceRepo in active }, deviceProfile,
                                                uiState.stableOnly, uiState.recommendedOnly, false)
                                        }
                                        GameReportsScreen(session, uiState.library, { entry ->
                                            if(entry.documentUri!=null) openDriver(entry, share = true)
                                            else download(entry.creator,entry.asset,entry.releaseTitle,entry.releaseUrl)
                                        }, detectedDeviceProfile.label, gameReleases,
                                            onSave={ game,emulator,r,a ->
                                                val old = savedByKey[a.archiveKey]
                                                editingDriver=(old ?: SavedDriver(a,r.sourceRepo.substringBefore('/'),r.title,r.htmlUrl,savedAt=Instant.now().toString())).copy(
                                                    game=game,emulator=emulator,notes="",verdict=DriverVerdict.UNTESTED)
                                            },onDownload = { release, asset ->
                                            download(release.sourceRepo.substringBefore('/'), asset, release.title, release.htmlUrl)
                                        })
                                    } else {
                                        DriverFeed(
                                            live = live,
                                            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 1000.dp).fillMaxSize(),
                                            onChooseFolder = { folderPicker.launch(null) },
                                            onAddSource = requestAddSource,
                                            pauseGuide = { selectedTab = "Drivers"; guidePaused = true },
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
            CatalogDialog(if (comparing) "Compare releases" else "Driver details", { releaseDetails = null }, guide = live) {
                if (!simple && !tour) {
                    ToolButton(if (first == null) "Compare with another release" else "Clear comparison",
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
                    row.assets.filter { DeviceAdvisor.match(row, it, deviceProfile) != DeviceAdvisor.Match.OTHER }.forEach {
                        Text("${it.name}  ·  ${formatBytes(it.sizeBytes)}", color = OnSurface, style = type.bodyMedium)
                    }
                    FlowRow {
                        ToolButton("View on GitHub", Icons.AutoMirrored.Outlined.OpenInNew) { openWebLink(row.htmlUrl) }
                        uiState.sources.firstOrNull { it.repo.equals(row.sourceRepo, true) }?.let {
                            CreatorProfileButton(it, uiState)
                        }
                    }
                    HorizontalDivider(color = Line)
                }
                rows.forEach { row ->
                    Text("${row.sourceName} · Release notes", style = type.titleSmall, color = OnSurface)
                    Text(row.notes.ifBlank { "No release notes" }, color = Muted, style = type.bodyMedium)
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
                uiState=uiState.copy(message="GitHub sign-in pending. Waiting for approval.")
            }
        }


        if (showHelp) {
            val replay = { showHelp = false; startWalkthrough() }
            if (simple) SimpleHelp({ showHelp = false }, replay)
            else DriverHelpDialog({ showHelp = false }, replay)
        }

        if (showSettings) {
            SettingsDialog(
                onSupport = openTips,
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
        if (showTips) TipJar(onDismiss = { showTips = false })
    }

    @Composable
    private fun DriverFeed(
        live: LiveGuide?,
        pauseGuide: () -> Unit,
        modifier: Modifier,
        onChooseFolder: () -> Unit,
        onAddSource: () -> Unit,
    ) {
        val enabledRepos = remember(uiState.sources) { uiState.sources.filter { it.enabled }.map { it.repo }.toSet() }
        var filter by rememberSaveable { mutableStateOf<DeviceAdvisor.Match?>(null) }
        val visibleReleases = remember(uiState.releases,enabledRepos,uiState.deviceProfile,uiState.searchQuery,uiState.stableOnly,uiState.recommendedOnly,uiState.mostRecentOnly,filter) {
            DeviceAdvisor.eligible(uiState.releases.filter { it.sourceRepo in enabledRepos },deviceProfile,
                uiState.stableOnly,uiState.recommendedOnly,uiState.mostRecentOnly,uiState.searchQuery.trim(), filter = filter)
        }
        var creators by rememberSaveable { mutableStateOf(false) }
        val listState = rememberLazyListState()
        val choosing = live?.action == GuideAction.CREATORS
        val folder = live?.action == GuideAction.FOLDER
        val focused = live?.pick?.takeIf { live.needsDownload || live.needsLibrary }
        androidx.compose.runtime.LaunchedEffect(live?.action, focused?.asset?.archiveKey) {
            if (live != null) listState.scrollToItem(0)
        }
        var showSetup by rememberSaveable { mutableStateOf(false) }
        val count = remember(visibleReleases) { visibleReleases.sumOf { it.assets.size } }
        if (creators) CatalogDialog(if (uiState.ramboMode) "Crew" else "Creators", { creators = false },
            guide = live, highlightDone = choosing, onDone = { creators = false; live?.creatorsDone?.invoke() }) {
            if (choosing) Text("Keep the suggested creators or choose your own. Tap Done when you’re ready.",
                color = Accent, style = type.bodyMedium)
            else ToolButton("Add own", Icons.Outlined.Add, action = onAddSource)
            CreatorDirectory()
        }
        if (showSetup) CatalogDialog("Filters & folder", { showSetup = false }, guide = live) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(uiState.deviceProfile, Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
                MatchSelector(filter) { filter = it }
            }
            FilterControls()
            HorizontalDivider(color = Line)
            DestinationCard(onChooseFolder)
            AutoUpdateRow()
            GitHubAccountCard()
            OlderReleases()
        }

        Box(modifier) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val stacked = maxWidth < 285.dp + 260.dp * LocalDensity.current.fontScale
                            @Composable fun Search(modifier: Modifier) {
                                SearchField(uiState.searchQuery, {
                                    if (live != null) pauseGuide()
                                    uiState = uiState.copy(searchQuery = it)
                                }, "Search drivers", modifier)
                            }
                            @Composable fun Refresh() {
                                IconButton(onClick = { refreshCatalog() }, enabled = uiState.loadingState != LoadingState.LOADING) {
                                    Icon(Icons.Outlined.Refresh, "Refresh", tint = if (uiState.loadingState == LoadingState.LOADING) Muted.copy(.45f) else Muted)
                                }
                            }
                            @Composable fun Tools() {
                                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                                    ToolButton(if (uiState.ramboMode) "Crew" else "Creators",
                                        Icons.Outlined.Group, guided = choosing) { creators = true }
                                    ToolButton("Filters", Icons.Outlined.Tune,
                                        filter != null || uiState.mostRecentOnly || !uiState.recommendedOnly || !uiState.stableOnly) {
                                        if (live != null) pauseGuide()
                                        showSetup = true
                                    }
                                }
                            }
                            if (stacked) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Search(Modifier.weight(1f)); Refresh() }
                                    Tools()
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Search(Modifier.weight(1f))
                                    Tools()
                                    Refresh()
                                }
                            }
                        }
                        if (folder || uiState.destinationName == null && live == null) {
                            Row(Modifier.fillMaxWidth().guideTarget(folder).clip(MaterialTheme.shapes.medium).background(AccentDim)
                                .clickable(onClick = onChooseFolder).padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.FolderOpen, null, tint = Accent)
                                Column(Modifier.weight(1f)) {
                                    Text(if (uiState.ramboMode && !folder) "Choose a landing zone" else "Choose a folder", style = type.labelLarge, color = Accent)
                                    Text(if (folder && uiState.destinationName != null) "Choose your folder again to restore access." else "Downloads are organized by creator.", style = type.bodySmall, color = OnSurface)
                                }
                                Icon(Icons.Outlined.ChevronRight, null, tint = Accent)
                            }
                        }
                        if (uiState.loadingState == LoadingState.LOADING) LinearProgressIndicator(Modifier.fillMaxWidth())
                        val label = when {
                            focused != null -> detectedDeviceProfile.label
                            enabledRepos.isEmpty() -> "Choose creators to see releases"
                            !uiState.recommendedOnly -> "All Android drivers"
                            deviceProfile.adrenoGeneration == null -> "All GPUs"
                            else -> uiState.deviceProfile
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Memory, null, Modifier.size(18.dp), tint = Accent)
                            val summary = if (focused != null) "$label  ·  Walkthrough suggestion"
                            else listOfNotNull(label, filter?.filter, if (count == 1) "1 file" else "$count files",
                                if (uiState.mostRecentOnly) "Latest only" else null).joinToString("  ·  ")
                            Text(summary, Modifier.weight(1f), style = type.labelMedium, color = Muted)
                            if (filter != null && focused == null) TextButton(onClick = { filter = null }) { Text("Clear match") }
                        }
                        compare?.takeIf { live == null }?.let { first ->
                            Row(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("Comparing ${first.sourceName} · Tap Compare on another release", Modifier.weight(1f), color = OnSurface, style = type.bodySmall)
                                TextButton(onClick = { compare = null }) { Text("Clear") }
                            }
                        }
                        if (uiState.sourceErrors.isNotEmpty()) SourceFailures()
                    }
                }
                if (focused != null) {
                    item(key = focused.asset.archiveKey) {
                        ReleaseCard(focused.release, live)
                        if (live.action != GuideAction.TRANSFER) {
                            ToolButton("Try another", Icons.Outlined.Refresh, action = live.another)
                        }
                    }
                } else if (live?.action == GuideAction.NO_MATCH) {
                    item { ToolButton("Check again", Icons.Outlined.Refresh, action = live.retry) }
                } else if (live?.action == GuideAction.CHECKING || uiState.loadingState == LoadingState.LOADING && uiState.releases.isEmpty()) {
                    item { LoadingCard() }
                } else if (visibleReleases.isEmpty()) {
                    if (uiState.sourceErrors.isEmpty() || uiState.releases.isNotEmpty()) item { EmptyCard(filter != null) { filter = null } }
                } else {
                    items(visibleReleases, key = { "${it.sourceRepo}:${it.tag}" }) { release -> ReleaseCard(release, live) }
                }
                if (focused == null) item {
                    OlderReleases()
                    uiState.lastChecked?.let { Text("Last complete refresh: ${formatDate(it)}", color = Muted, fontSize = 12.sp) }
                    val limit = uiState.rateLimitRemaining?.let { "$it GitHub API requests remaining this hour" }
                        ?: "Public GitHub releases • no account required"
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

    @Composable
    private fun OlderReleases() {
        val enabled = depth < 16 && uiState.loadingState != LoadingState.LOADING
        val label = if (depth == 16) "96 per source" else "Older releases"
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
                        if (guide != null) TextButton(onClick = { dismiss(); guide.skip() }) { Text("Skip") }
                        TextButton(onClick = onDone, modifier = Modifier.guideTarget(highlightDone)) { Text("Done") }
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
    private fun VisibleScrollIndicator(
        listState: androidx.compose.foundation.lazy.LazyListState,
        modifier: Modifier = Modifier,
    ) {
        val trackColor = Line.copy(alpha = .7f)
        val thumbColor = Muted.copy(alpha = .75f)
        Canvas(modifier.width(3.dp).fillMaxHeight()) {
            val layout = listState.layoutInfo
            val totalItems = layout.totalItemsCount
            val visibleItems = layout.visibleItemsInfo
            if (visibleItems.isEmpty() || totalItems == 0 || (!listState.canScrollForward && !listState.canScrollBackward)) return@Canvas

            val visibleFraction = if (totalItems == 1) {
                (layout.viewportSize.height.toFloat() / visibleItems.single().size.coerceAtLeast(1)).coerceIn(.1f, 1f)
            } else (visibleItems.size.toFloat() / totalItems).coerceIn(.12f, .72f)
            val thumbHeight = (size.height * visibleFraction).coerceAtLeast(32.dp.toPx()).coerceAtMost(size.height)
            val firstItem = visibleItems.firstOrNull()
            val itemProgress = if (firstItem == null || firstItem.size == 0) 0f
                else (-firstItem.offset.toFloat() / firstItem.size).coerceIn(0f, 1f)
            val maxFirstIndex = (totalItems - visibleItems.size).coerceAtLeast(1)
            val progress = if (totalItems == 1 && firstItem != null) {
                (-firstItem.offset.toFloat() / (firstItem.size - layout.viewportSize.height).coerceAtLeast(1)).coerceIn(0f, 1f)
            } else ((listState.firstVisibleItemIndex + itemProgress) / maxFirstIndex).coerceIn(0f, 1f)
            val thumbTop = (size.height - thumbHeight) * progress

            drawRoundRect(color = trackColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f))
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(0f, thumbTop),
                size = Size(size.width, thumbHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f),
            )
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
                    Text(if (uiState.ramboMode) "EXTRACTION POINT" else "DOWNLOAD FOLDER", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        uiState.destinationName ?: if (uiState.ramboMode) "Choose a landing zone" else "Choose a folder",
                        color = OnSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    @Composable
    private fun AutoUpdateRow() {
        CheckRow(if (uiState.ramboMode) "Auto-deploy updates" else "Automatic updates",
            if (uiState.ramboMode) "Call for reinforcements every 12 hours" else "Check selected creators every 12 hours",
            uiState.autoUpdate, ::setAutoUpdate)
    }

    @Composable
    private fun FilterControls() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckRow("Hide GitHub prereleases", "Use the creator’s release label for browsing and updates", uiState.stableOnly) { enabled ->
                preferences.stableOnly = enabled
                uiState = uiState.copy(stableOnly = enabled)
            }
            CheckRow(
                title = if (uiState.ramboMode) "Recommended loadout" else "Recommended for your device",
                detail = if (deviceProfile.adrenoGeneration == null) {
                    "${uiState.deviceProfile} • GPU unknown, check each file"
                } else "${uiState.deviceProfile} • hides known mismatches",
                checked = uiState.recommendedOnly,
                change = ::setRecommendedOnly,
            )
            CheckRow(
                title = if (uiState.ramboMode) "Newest intel only" else "Show most recent only",
                detail = if (uiState.ramboMode) "One field report per creator" else "One release per creator",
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
                        uiState.githubUser?.let { "@$it" } ?: if (uiState.ramboMode) "GitHub civilian" else "GitHub guest",
                        color = OnSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (uiState.githubUser != null) {
                            if (uiState.ramboMode) "Authenticated and carrying 5,000 requests per hour." else "Authenticated requests normally receive a 5,000-per-hour allowance."
                        } else {
                            if (uiState.ramboMode) "Sign in for more ammo: 60 becomes 5,000 requests per hour."
                            else "Sign in to raise the usual public limit from 60 to 5,000 API requests per hour."
                        },
                        color = Muted,
                        fontSize = 12.sp,
                    )
                }
                TextButton(
                    onClick = { if (uiState.githubUser == null) beginGitHubSignIn() else signOutGitHub() },
                ) { Text(if(loginStatus.busy) "View code" else if (uiState.githubUser == null) "Sign in" else "Sign out") }
            }
            HorizontalDivider(color = Line)
            TextButton(onClick = { openProjectOnGitHub() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.StarOutline, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Star Driver Driver on GitHub", style = type.labelLarge, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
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
                ToolButton("Recommended", Icons.Outlined.AutoAwesome, !all && picks.isNotEmpty(), picks.isNotEmpty()) { all = false }
                ToolButton("All creators", Icons.Outlined.Group, all || picks.isEmpty()) { all = true }
                ToolButton("Suggest a creator", Icons.Outlined.AddComment) { suggest = true }
            }
            Text("Tap a name to follow or unfollow. The profile icon opens project details.", color = Muted, style = type.bodySmall)
            sources.forEach { source -> androidx.compose.runtime.key(source.repo) { SourceToggle(source) } }
        }
        if(suggest) {
            var repo by rememberSaveable { mutableStateOf("") }
            val name=repo.trim().removePrefix("https://github.com/").removeSuffix("/")
            AlertDialog(onDismissRequest={suggest=false},title={Text("Suggest a creator")},
                text={Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Review a public issue on GitHub before submitting. Only the repository is filled in.")
                    OutlinedTextField(repo,{repo=it.take(170)},singleLine=true,label={Text("owner/repository")})
                }},
                confirmButton={TextButton(enabled=DriverCatalog.isValidRepo(name),onClick={
                    val url="$DRIVER_DRIVER_GITHUB/issues/new".toUri().buildUpon()
                        .appendQueryParameter("title","Creator suggestion • $name")
                        .appendQueryParameter("body","Please review https://github.com/$name/releases for the creator list.").build()
                    suggest=false
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW,url)) }.onFailure { uiState=uiState.copy(message="Could not open GitHub.") }
                }) {Text("Review on GitHub")}},
                dismissButton={TextButton(onClick={suggest=false}) {Text("Cancel")}})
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
                            Icon(Icons.Outlined.StarOutline, "GitHub stars", Modifier.size(16.dp), tint = Muted)
                            Text(formatStars(source.stars), color = Muted, style = type.labelSmall)
                        }
                    }
                    Text(source.repo, color = Muted, style = type.bodySmall)
                    DriverCatalog.curated.find { it.repo == source.repo }?.let { Text(it.description, color = Muted, style = type.bodySmall) }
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
            Row(Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClickLabel = "Driver details") {
                releaseDetails = release
            }.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CreatorMark(release.sourceName)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(release.title, color = OnSurface, style = type.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${release.sourceName}  ·  ${formatDate(release.publishedAt)}" + if (release.prerelease) "  ·  Prerelease" else "",
                        style = type.bodySmall, color = if (release.prerelease) Warning else Muted)
                }
                Text(if (live != null || compare == null || selected) "Details" else "Compare", color = Accent, style = type.labelLarge)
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
        val advice = remember(release, asset, profile) { DeviceAdvisor.advice(release, asset, profile) }
        var explain by remember(asset.archiveKey) { mutableStateOf(false) }
        if (explain) AlertDialog(onDismissRequest = { explain = false },
            title = { Text(advice.match.label) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(profile.label, style = type.titleMedium, color = OnSurface)
                Text(asset.name)
                Text(live?.pick?.takeIf { it.asset == asset }?.reason ?: advice.reason)
                Text("This is a guide. Test with your game and emulator before replacing a working driver.")
            } },
            confirmButton = { TextButton(onClick = { explain = false }) { Text("Got it") } },
        )
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 240.dp + 220.dp * LocalDensity.current.fontScale
                @Composable fun Tools() {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        if (live != null && !live.needsLibrary && !live.needsDownload) return@FlowRow
                        val label = if (saved == null) "Save for later" else "Saved"
                        if (live == null) IconButton(onClick = {
                            if (saved != null) {
                                selectedTab = "My drivers"
                            } else {
                                saveLibraryEntry(SavedDriver(asset, release.sourceRepo.substringBefore('/'),
                                    release.title, release.htmlUrl, savedAt = Instant.now().toString()), keepNotes = true)
                            }
                        }) {
                            Icon(if (saved == null) Icons.Outlined.BookmarkBorder else Icons.Filled.Bookmark, label,
                                tint = if (saved == null) Muted else Accent, modifier = Modifier.size(22.dp))
                        }
                        if (downloading) TextButton(onClick = { work.cancelUniqueWork(asset.downloadUrl) }) { Text("Cancel") }
                        else if (live?.needsLibrary == true) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = Accent)
                            Text("Saved", color = Accent, style = type.labelLarge)
                        } else Button(
                            modifier = Modifier.guideTarget(live != null),
                            shape = MaterialTheme.shapes.small,
                            onClick = {
                                if (live != null) live.pick?.let(live.download)
                                else download(release.sourceRepo.substringBefore('/'), asset, release.title, release.htmlUrl, downloaded || replacement)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (downloaded) Surface else Accent,
                                contentColor = if (downloaded) OnSurface else MaterialTheme.colorScheme.onPrimary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(if (downloaded) Icons.Outlined.Refresh else Icons.Outlined.Download, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (live != null) "Download" else if (uiState.ramboMode) if (downloaded) "Reload" else "Deploy" else if (downloaded) "Again" else "Download")
                        }
                    }
                }
                Column {
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                            .clickable(role = Role.Button, onClickLabel = "Explain GPU match") { explain = true }
                            .heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                            Text(asset.name, color = OnSurface, style = type.labelLarge)
                            val tone = when (advice.match) {
                                DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.Match.MISMATCH -> Warning
                                DeviceAdvisor.Match.EXACT, DeviceAdvisor.Match.FAMILY -> Accent
                                else -> Muted
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                if (downloaded) Icon(Icons.Outlined.CheckCircle, "Downloaded", Modifier.size(17.dp), tint = Accent)
                                Text(formatBytes(asset.sizeBytes), color = Muted, style = type.bodySmall)
                                Text(if (live?.pick?.asset == asset && advice.match == DeviceAdvisor.Match.UNKNOWN) "Unified build" else advice.match.label, color = tone, style = type.bodySmall)
                                Icon(Icons.Outlined.Info, "Why this match?", Modifier.size(16.dp), tint = tone)
                            }
                        }
                        if (!stacked) Tools()
                    }
                    if (stacked) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { Tools() }
                }
            }
            if (replacement) Text("New file at the same link. Your old copy and tests stay separate.", color = Warning, style = type.bodySmall)
            if (status?.problem == true && live == null) TextButton(onClick = { selectedTab = "My drivers" }) { Text("Repair in My drivers") }
            if (downloading) {
                val bytes = uiState.downloadProgress[asset.downloadUrl] ?: 0L
                if (bytes == 0L) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { (bytes.toFloat() / asset.sizeBytes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
                Text(if (bytes == 0L) "Connecting…" else "${formatBytes(bytes)} / ${formatBytes(asset.sizeBytes)}", color = Accent, style = type.bodySmall)
            }
        }
    }

    @Composable
    private fun SourceFailures() {
        val errors = uiState.sourceErrors
        var expanded by rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().background(AccentDim, RoundedCornerShape(12.dp)).padding(12.dp)) {
            val affected = if (errors.size == 1) "1 creator" else "${errors.size} creators"
            Text("Couldn’t refresh $affected. Saved results may be out of date.", color = OnSurface, fontSize = 13.sp)
            if (expanded) errors.forEach { (repo, failure) ->
                Text("$repo • $failure", fontSize = 12.sp, color = OnSurface)
            }
            FlowRow {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide details" else "Details") }
                TextButton(
                    onClick = { refreshCatalog(errors.keys) },
                    enabled = uiState.loadingState != LoadingState.LOADING,
                ) { Text("Retry failed") }
            }
        }
    }

    @Composable
    private fun LoadingCard() {
        Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Accent)
                Spacer(Modifier.height(14.dp))
                Text(if (uiState.ramboMode) "Calling in driver support…" else "Reading the latest GitHub releases…", color = Muted)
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
                    Text(selected?.filter ?: "GPU match", style = type.labelLarge)
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(19.dp))
                }
                androidx.compose.material3.DropdownMenu(expanded, { expanded = false }) {
                    val filters = listOf(null, DeviceAdvisor.Match.EXACT, DeviceAdvisor.Match.FAMILY,
                        DeviceAdvisor.Match.UNIVERSAL, DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.Match.UNKNOWN)
                    filters.forEach { option ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(option?.filter ?: "All matches") },
                            trailingIcon = { if (option == selected) Icon(Icons.Outlined.Check, null, tint = Accent) },
                            onClick = { change(option); expanded = false },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun EmptyCard(filtered: Boolean, clear: () -> Unit) {
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (uiState.ramboMode) "No drivers survived the filter" else "No matching drivers", color = OnSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (filtered) TextButton(onClick = clear) { Text("Clear GPU filter") }
            else Text(if (uiState.ramboMode) "Recruit a creator or clear the recon field." else "Enable a creator or clear your search.", color = Muted, fontSize = 12.sp)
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
            title = { Text("Add your own creator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Open the creator's public GitHub repository.")
                    Text("2. Copy the part after github.com — for example owner/repository.")
                    Text("3. The repository must publish driver archives under Releases. Driver Driver will list them and save downloads inside that creator's own folder.")
                }
            },
            confirmButton = { TextButton(onClick = onContinue) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDoNotShowAgain) { Text("Don't show again") } },
        )
    }

    @Composable
    private fun AddSourceDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Add a GitHub creator") },
            text = {
                Column {
                    Text("Driver Driver will read public releases and list ZIP/adpkg assets.")
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text("owner/repository") },
                        placeholder = { Text("creator/Driver-Releases") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onAdd(value) }),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { onAdd(value) }) { Text("Add source") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }

    @Composable
    private fun GitHubCodeDialog() {
        val status=loginStatus
        val hide = { showLogin=false; login.acknowledge() }
        AlertDialog(onDismissRequest=hide, title={Text("GitHub sign-in")},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    status.code?.let { code ->
                        Text("Open GitHub and enter this code. Return here after approval.")
                        Text(code.userCode,color=Accent,fontSize=23.sp,fontWeight=FontWeight.Bold)
                        Button(onClick={
                            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("GitHub code",code.userCode))
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW,"https://github.com/login/device".toUri())) }
                                .onFailure { uiState=uiState.copy(message="Open github.com/login/device in your browser.") }
                        }) { Text("Copy code & open GitHub") }
                        TextButton(onClick={ login.checkApproval() }) { Text("I've authorized") }
                    }
                    if(status.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(status.message.orEmpty())
                }
            },
            confirmButton={TextButton(onClick=hide) { Text(if(status.failed) "Close" else "Hide") }},
            dismissButton={TextButton(onClick={ if(status.failed) login.start() else login.cancel() }) {
                Text(if(status.failed) "Retry" else "Cancel sign-in")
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
    private fun DriverHelpDialog(onDismiss: () -> Unit, replay: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Driver help") },
            text = {
                DialogList(14.dp) {
                    item {
                        HelpSection(
                            "Why would I use another driver?",
                            "Android emulators can load a user-space graphics driver instead of the phone's system Vulkan driver. A newer Turnip driver can fix rendering, improve compatibility, or improve performance—but the system driver may still be best for some games.",
                        )
                    }
                    item {
                        HelpSection(
                            "Where do I start?",
                            "Switch to Simple in Settings for a guided download. In Advanced, choose a folder in Filters, open Details to read the release notes and download one archive. Find the Install guide in My drivers.",
                        )
                    }
                    item {
                        HelpSection(
                            "How do I keep track of a driver?",
                            "Tap the bookmark beside Download to save the file for later. In My drivers, tap the pin to keep a favorite at the top. Use Log test to record which game and emulator you tried.",
                        )
                    }
                    item {
                        HelpSection(
                            "How can I tell if a file fits my GPU?",
                            "On Drivers, open Filters → GPU match. Exact GPU means the model is named. Family covers a range such as 7xx. Unified covers several models. Tap the filename or match label for details. Check the creator’s notes before trying an experimental or unclear build.",
                        )
                    }
                    item {
                        HelpSection(
                            "What if a file moved or changed?",
                            "Open My drivers and tap Show problems only. Relink a moved file if you have the original. Driver Driver checks it before linking. Download a new copy keeps the old file. If a creator replaced the upload, download it separately and test it again.",
                        )
                    }
                    item {
                        HelpSection(
                            "Does Driver Driver install it?",
                            "No. Driver Driver safely organizes downloads by creator. Your emulator installs and selects the driver. This keeps one app from changing another app's files behind your back.",
                        )
                    }
                    item {
                        HelpSection(
                            "What if it crashes or looks wrong?",
                            "Switch that game back to the system driver or your last known-good driver, restart the emulator, and clear only that game's shader cache if the emulator provides that option. Then test one different driver. Do not clear the emulator's app data, saves, or global folders.",
                        )
                    }
                    item {
                        HelpSection(
                            "How do I update Driver Driver?",
                            "Open Settings → App updates and tap Check now. Tap the new version to read the GitHub release, download its APK and choose Update. Enable Android alerts here if you want a notification while the app is closed. Driver downloads have their own switch.",
                        )
                    }
                    item {
                        HelpSection(
                            "One driver is not best for everything",
                            "Driver compatibility depends on the GPU, Android version, emulator, and game. Pre-release, A8xx-only, GMEM, sysmem, and experimental packages can behave differently. Keep a known-good package and change only one variable at a time.",
                        )
                    }
                    item {
                        Text(
                            "Driver Driver downloads emulator packages only. It does not flash system, Magisk, or recovery drivers.",
                            color = Warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
            dismissButton = { TextButton(onClick = replay) { Text("Start walkthrough") } },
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
    ) {
        var directory by rememberSaveable { mutableStateOf(false) }
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        )) {
            if (directory) CatalogDialog("Creators", { directory = false }) { CreatorDirectory(startWithAll = true) }
            SettingsPages(onDismiss) { page ->
                val scroll = rememberLazyListState()
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        when (page) {
                            SettingsPage.LOOK -> {
                                item {
                                    ModeSetting(requireNotNull(mode)) { choice ->
                                        chooseMode(choice)
                                        onDismiss()
                                    }
                                }
                                item {
                                    ToolButton("Replay ${requireNotNull(mode).label} walkthrough", Icons.AutoMirrored.Outlined.MenuBook) {
                                        onDismiss()
                                        startWalkthrough()
                                    }
                                }
                                item { AppearanceOptions(uiState.themeMode, uiState.accentColor, uiState.ramboMode,
                                    ::setThemeMode, ::setAccentColor, ::setRamboMode, uiState.console, ::setConsole) }
                                item {
                                    ToolButton("Buy me a coffee", Icons.Outlined.Coffee, action = onSupport)
                                    StudioCredit()
                                }
                            }
                            SettingsPage.UPDATES -> item { AppUpdateSettings(appUpdates, requestNotifications) }
                            SettingsPage.FILES -> {
                                item { AutoUpdateRow() }
                                item { GitHubAccountCard() }
                                item {
                                    SectionTitle("Automatic downloads", Icons.Outlined.CloudDownload)
                                    CheckRow("Unmetered network only", "Automatic downloads wait for an unmetered connection", uiState.wifiOnly) { enabled ->
                                        preferences.wifiOnly = enabled
                                        uiState = uiState.copy(wifiOnly = enabled)
                                        if (preferences.autoUpdate) UpdateScheduler.schedule(this@MainActivity)
                                    }
                                    Text(downloadSummary(preferences.lastUpdateSummary), color = Muted, style = type.bodySmall)
                                }
                                item {
                                    SectionTitle("Device matching", Icons.Outlined.Memory)
                                    Text(
                                        "Choose an Adreno series for Advanced and automatic downloads. Simple and the walkthrough always use the detected GPU.",
                                        color = Muted,
                                        fontSize = 12.sp,
                                    )
                                    (listOf(null, 6, 7, 8)).forEach { generation ->
                                        val label = when (generation) {
                                            null -> "Automatic (${detectedDeviceProfile.label})"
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
                                    SectionTitle("Creator updates", Icons.Outlined.Group)
                                    Text("Choose who to follow. Turn on automatic updates in Downloads to check for new releases.",
                                        color = Muted, style = type.bodyMedium)
                                    FlowRow {
                                        ToolButton("All creators", Icons.Outlined.Group) { directory = true }
                                        ToolButton("Add GitHub source", Icons.Outlined.Add, action = onAddSource)
                                        ToolButton("Allow release notifications", Icons.Outlined.Notifications, action = requestNotifications)
                                    }
                                }
                                items(uiState.sources.filter { it.enabled }, key = { it.repo }) { source ->
                                    CreatorRules(source, requestNotifications)
                                }
                                if (uiState.sources.any { it.custom }) item {
                                    SectionTitle("Custom sources", Icons.Outlined.Link)
                                    uiState.sources.filter { it.custom }.forEach { source ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(source.repo, Modifier.weight(1f), color = OnSurface, fontSize = 12.sp)
                                            TextButton(onClick = {
                                                preferences.customRepos = preferences.customRepos - source.repo
                                                preferences.enabledRepos = preferences.enabledRepos - source.repo
                                                uiState = uiState.copy(sources = allConfiguredSources())
                                                refreshCatalog()
                                            }) { Text("Remove") }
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
        var limit by remember(source.repo) { mutableStateOf(preferences.limit(source.repo)) }
        Column(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreatorMark(source.displayName)
                Column(Modifier.weight(1f)) {
                    Text(source.displayName, color = OnSurface, style = type.titleMedium)
                    Text(source.repo, color = Muted, style = type.bodySmall)
                }
                CreatorProfileButton(source, uiState)
            }
            Text(creatorSummary(source), color = Muted, style = type.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                choices.forEach { option ->
                    FilterChip(selected = shownRule == option, label = { Text(option) }, onClick = {
                        rule = option
                        preferences.rule(source.repo, option)
                        if (option == "Notify" && !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) {
                            requestNotifications()
                        }
                    })
                }
            }
            if (!uiState.wifiOnly) CheckRow("Unmetered only", "Skip this creator on metered networks", unmetered) {
                unmetered = it
                preferences.unmetered(source.repo, it)
            }
            if (manual) Text("Manual downloads only. Check the GPU and Android version on each release.", style = type.bodySmall, color = Muted)
            else ToolButton(if (limit == 0) "Size limit · None" else "Size limit · $limit MiB", Icons.Outlined.SwapVert) {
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
            AlertDialog(onDismissRequest={forget=null},title={Text("Forget this driver?")},
                text={Text(entry.asset.name+"\nRemoves the library entry and test history. Any downloaded file stays in your folder.")},
                confirmButton={TextButton(onClick={
                    forget=null
                    runTask({ library.forget(entry) }) {
                        undo = entry
                        uiState = uiState.copy(message = "Entry forgotten. Files left untouched.")
                    }
                }) {Text("Forget")}},dismissButton={TextButton(onClick={forget=null}) {Text("Cancel")}})
        }
        remove?.let { entry ->
            AlertDialog(onDismissRequest={remove=null},title={Text("Delete downloaded archive?")},
                text={Text(entry.creator+"/"+entry.asset.name+"\nPermanently deletes this file. Keeps your library entry and game history." + if(entry.checksum==null) "\nNo checksum available. Only the folder, file name and size can be checked." else "")},
                confirmButton={ TextButton(onClick={
                    remove=null
                    io {
                        val uri=requireNotNull(entry.documentUri)
                        val folder = requireNotNull(preferences.destinationUri)
                        val archive = uri.toUri()
                        check(folder.authority==archive.authority && android.provider.DocumentsContract.getTreeDocumentId(folder)==android.provider.DocumentsContract.getTreeDocumentId(archive)) { "Relink the original folder first" }
                        val references = library.all().filter { it.documentUri==uri }
                        check(references.size==1 && references.single()==entry && !entry.pinned) { "File shared, pinned or changed. Refresh the library." }
                        val directory=androidx.documentfile.provider.DocumentFile.fromTreeUri(this@MainActivity,folder)
                            ?.findFile(DriverCatalog.safeFileName(entry.creator))
                        val doc=directory?.listFiles()?.singleOrNull { it.uri==archive }
                        check(doc!=null && doc.isFile && validArchiveName(doc.name.orEmpty(),entry.asset) &&
                            entry.asset.sizeBytes>0 && doc.length()==entry.asset.sizeBytes) { "Archive missing or changed. No file deleted." }
                        check(entry.checksum==null || DriverDownloader(this@MainActivity).verify(doc,entry.asset.copy(sha256 = entry.checksum))) { "Checksum changed. No file deleted." }
                        library.deleteArchive(entry) {
                            if (!doc.delete()) return@deleteArchive false
                            preferences.unmarkDownloaded(entry.asset, folder)
                            true
                        }
                        "Archive removed"
                    }
                }) { Text("Delete file") } }, dismissButton={TextButton(onClick={remove=null}) { Text("Cancel") }})
        }
        setup?.let { preview ->
            AlertDialog(onDismissRequest={setup=null},title={Text("Share setup")},text={Text(preview)},
                confirmButton={TextButton(onClick={
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain";putExtra(Intent.EXTRA_TEXT,preview) },"Share setup"))
                    setup=null
                }) {Text("Share")}},dismissButton={TextButton(onClick={setup=null}){Text("Cancel")}})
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
                    entry.matchesSearch(query, if (knownGoodOnly) successes[entry.asset.archiveKey].orEmpty() else null)
            }
        }
        val scroll = rememberLazyListState()
        androidx.compose.runtime.LaunchedEffect(live?.file?.asset?.archiveKey) {
            if (live != null) scroll.scrollToItem(0)
        }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(if (uiState.ramboMode) "Loadout" else "My drivers", color = OnSurface, style = type.headlineSmall)
                            Text("${linked.size} linked  ·  ${uiState.library.size - linked.size} saved for later",
                                color = Muted, style = type.bodySmall)
                        }
                        ToolButton("Storage & backup", Icons.Outlined.FolderOpen, tools || storage) { tools = !tools }
                    }
                    library.error()?.let { Text(it,color=Warning) }
                    if (tools) FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={storage=!storage; problemsOnly=false}) {Text(if (storage) "Show all entries" else "Storage")}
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
                        }) { Text(if (deepScan) "Stop check" else "Check all files (${linked.size})") }
                        OutlinedButton(onClick = onExport, enabled = library.error() == null) { Text("Export library") }
                        OutlinedButton(onClick = onImport) { Text("Import / merge") }
                    }
                }
                if (live == null) item {
                    if (deepScan) {
                        Text("Verifying ${linked.size} files…", color = Muted)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else if (checks.values.any { it.verified() || it == FileCheck.NO_HASH }) {
                        Text("${checks.values.count { it.verified() }} verified   •   ${checks.values.count { it == FileCheck.NO_HASH }} size only", color = OnSurface)
                    }
                    if (issues.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${issues.size} to review", Modifier.weight(1f), color = Warning, fontWeight = FontWeight.Bold)
                            TextButton(onClick = {
                                problemsOnly = !problemsOnly
                                if (problemsOnly) { pinnedOnly = false; storage = false; knownGoodOnly = false; query = "" }
                            }) { Text(if (problemsOnly) "Show all files" else "Show problems only") }
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val wide = maxWidth >= 390.dp + 260.dp * LocalDensity.current.fontScale
                        val filters = @Composable {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = pinnedOnly, onClick = { pinnedOnly = !pinnedOnly },
                                    label = { Text("Pins") }, leadingIcon = { Icon(Icons.Outlined.PushPin, null, Modifier.size(17.dp)) })
                                FilterChip(selected = knownGoodOnly, onClick = { knownGoodOnly = !knownGoodOnly },
                                    label = { Text("Known good only") }, leadingIcon = { Icon(Icons.Outlined.CheckCircle, null, Modifier.size(17.dp)) })
                                if (storage && !tools) ToolButton("Storage", Icons.Outlined.Close, true) { storage = false }
                            }
                        }
                        if (wide && (!storage || tools)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SearchField(query, { query = it }, "Search drivers, games or notes", Modifier.weight(1f))
                                filters()
                            }
                        } else {
                            Column {
                                SearchField(query, { query = it }, "Search drivers, games or notes", Modifier.fillMaxWidth())
                                filters()
                            }
                        }
                    }
                }
                if (entries.isEmpty()) item {
                    if (uiState.library.isEmpty()) {
                        Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Keep your drivers together", Icons.Outlined.Bookmarks)
                            Text("Download a driver or tap the bookmark in Drivers to save it here. Log your tests to remember what worked.", color = Muted)
                        }
                    } else {
                        Text("No saved drivers match the current filters.", color = Muted)
                        TextButton(onClick = {
                            pinnedOnly = false
                            knownGoodOnly = false
                            storage = false
                            problemsOnly = false
                            query = ""
                        }) { Text("Clear filters") }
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
                                    Text("${entry.creator}  ·  ${entry.verdict.label}", color = Muted, style = type.bodySmall)
                                }
                                IconButton(onClick = { saveLibraryEntry(entry.copy(pinned = !entry.pinned)) }) {
                                    if (entry.pinned) Icon(Icons.Filled.PushPin, "Unpin", tint = Accent)
                                    else Icon(Icons.Outlined.PushPin, "Pin", tint = Muted)
                                }
                            }
                            if (good != null) Text(listOf("Worked for ${good.game}", good.emulator, good.date.take(10))
                                .filter(String::isNotBlank).joinToString(" · "), color = Accent, style = type.labelLarge)
                            if (entry.releaseTitle.isNotBlank() && entry.releaseTitle != entry.asset.name) {
                                Text(entry.asset.name, color = OnSurface, style = type.bodyMedium)
                            }
                            val status = checks[entry.asset.archiveKey]
                            val current = changed[entry.asset.archiveKey]
                            val busy = entry.asset.downloadUrl in uiState.downloadingUrls
                            val hasFile = entry.documentUri != null && status?.problem != true
                            val description = when {
                                entry.documentUri == null -> "Saved for later"
                                status?.problem == true -> status.label
                                entry.relinked -> "Linked read-only"
                                else -> "File linked"
                            }
                            Text("$description  ·  ${formatBytes(entry.asset.sizeBytes)}", color = if (status?.problem == true) Warning else Muted, style = type.bodySmall)
                            if (status?.verified() == true || status == FileCheck.NO_HASH) Text(status.label, color = Accent)
                            if (current != null) {
                                val (release, replacement) = current
                                val newer = savedByKey[replacement.archiveKey]
                                Text("GitHub lists a different file at this link. These tests belong to the original.", color = Warning)
                                val change = if (entry.asset.id == replacement.id) "Size or checksum changed"
                                    else "Saved #${entry.asset.id}   •   Listed #${replacement.id}"
                                Text(change, color = Muted, fontSize = 12.sp)
                                if (newer?.documentUri == null) OutlinedButton(
                                    onClick = { download(release.sourceRepo.substringBefore('/'), replacement, release.title, release.htmlUrl, true) },
                                    enabled = !busy,
                                ) { Text("Download as separate driver") }
                                else Text("New file saved separately", color = Accent)
                            }
                            if (status?.problem == true && entry.checksum == null && current == null) {
                                Text("No checksum was saved for this file. Download a new copy to verify it.", color = Muted)
                            }
                            if (storage && entry.documentUri != null) {
                                TextButton(enabled = !deepScan, onClick = {
                                    runTask({ checkArchive(this@MainActivity, entry) }) { result ->
                                        if (savedByKey[entry.asset.archiveKey] == entry) checks = checks + (entry.asset.archiveKey to result)
                                    }
                                }) { Text("Check file") }
                                if ((copies[entry.checksum]?.map { it.documentUri }?.distinct()?.size ?: 0) > 1) Text("Matching checksum in library", color = Accent)
                            }
                            if (more) entry.results.asReversed().forEach { r ->
                                Text(listOf(r.game, r.emulator, r.gpu, r.verdict.label, r.date.take(10))
                                    .filter(String::isNotBlank).joinToString(" · "), color = OnSurface, style = type.bodyMedium)
                                if(r.notes.isNotBlank()) Text(r.notes,color=Muted)
                                TextButton(onClick={ setup="${r.game}\n${r.emulator} • ${r.gpu}\n${entry.creator} / ${entry.asset.name}\n${r.verdict.label}" }) { Text("Share setup") }
                            }
                            if (entry.results.isEmpty() && entry.game.isNotBlank()) Text(entry.game, color = OnSurface)
                            if (entry.results.isEmpty() && entry.emulator.isNotBlank()) Text(entry.emulator, color = Muted)
                            if (entry.results.isEmpty() && entry.notes.isNotBlank()) Text(entry.notes, color = Muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            HorizontalDivider(color = Line)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (hasFile) ToolButton("Install guide", Icons.AutoMirrored.Outlined.MenuBook, guided = live != null) {
                                    if (live != null) live.install() else guideEntry = entry
                                }
                                ToolButton("Log test", Icons.Outlined.EditNote) { editingDriver = entry }
                                if (entry.checksum != null && (!hasFile || storage)) {
                                    OutlinedButton(onClick = { onRelink(entry) }, enabled = !busy) { Text("Relink") }
                                }
                                if (current == null && !hasFile) TextButton(
                                    onClick = { download(entry.creator, entry.asset, entry.releaseTitle, entry.releaseUrl, true) },
                                    enabled = !busy,
                                ) {
                                    Text(when {
                                        busy -> "Downloading…"
                                        status?.problem == true -> "Download a new copy"
                                        entry.documentUri == null -> "Download"
                                        else -> "Download again"
                                    })
                                }
                                ToolButton(if (more) "Less" else if (entry.results.isEmpty()) "More" else if (entry.results.size == 1) "More · 1 test" else "More · ${entry.results.size} tests",
                                    if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, more) { more = !more }
                            }
                            if (more) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (hasFile) {
                                    ToolButton("Open", Icons.AutoMirrored.Outlined.OpenInNew) { openDriver(entry, share = false) }
                                    ToolButton("Share archive", Icons.Outlined.Share) { openDriver(entry, share = true) }
                                    if (current == null) ToolButton("Download again", Icons.Outlined.Refresh, enabled = !busy) {
                                        download(entry.creator, entry.asset, entry.releaseTitle, entry.releaseUrl, true)
                                    }
                                }
                                if (hasFile && !entry.relinked) {
                                    TextButton(onClick = { remove = entry }, enabled = !entry.pinned && !busy,
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete file") }
                                }
                                TextButton(onClick = { forget = entry }, enabled = !entry.pinned) { Text("Forget") }
                                if(entry.pinned) Text(if (hasFile && !entry.relinked) "Unpin to delete or forget" else "Unpin to forget",color=Muted,fontSize=12.sp)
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
        AlertDialog(onDismissRequest = onDismiss, title = { Text("Game notes") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(entry.asset.name, fontSize = 12.sp)
                OutlinedTextField(game, { game = it.take(200) }, label = { Text("Game") })
                OutlinedTextField(emulator, { emulator = it.take(200) }, label = { Text("Emulator and version") })
                DriverVerdict.entries.forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { verdict = option }) {
                        RadioButton(verdict == option, { verdict = option }); Text(option.label)
                    }
                }
                OutlinedTextField(notes, { notes = it.take(4000) }, label = { Text("Settings, results or problems") }, minLines = 3)
            }
        }, confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                val result = GameResult(game, emulator, detectedDeviceProfile.label, verdict, notes, Instant.now().toString())
                onSave(entry.copy(game = game, emulator = emulator, notes = notes, verdict = verdict,
                    results = entry.results + result)).invokeOnCompletion { saving = false }
            }) { Text(if (saving) "Saving…" else "Save") }
        },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
    }

    @Composable
    private fun StudioCredit() {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = ::openStudio).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Built by", color = Muted, style = type.labelSmall)
                Text("Chosen Man Studio", color = OnSurface, style = type.titleMedium)
                Text("chosenman.studio", color = Accent, fontSize = 12.sp)
            }
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open Chosen Man Studio", tint = Muted, modifier = Modifier.size(18.dp))
        }
    }
}

// Older installations stored an ISO timestamp and download count as a single line.
internal fun downloadSummary(value: String?): String {
    if (value == null) return "No background update has run yet."
    val legacy = Regex("""Checked (\S+); downloaded (\d+) new files\.""").matchEntire(value) ?: return value
    val time = runCatching { Instant.parse(legacy.groupValues[1]) }.getOrNull() ?: return value
    val count = legacy.groupValues[2]
    val whenChecked = DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault()).format(time)
    return "Checked $whenChecked · $count new " + if (count == "1") "download" else "downloads"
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
    DateTimeFormatter.ofPattern("MMM d, yyyy")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(value))
} catch (_: Exception) { value.take(10) }
