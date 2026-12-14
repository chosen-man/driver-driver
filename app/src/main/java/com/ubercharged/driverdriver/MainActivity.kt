package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private lateinit var preferences: AppPreferences
    private lateinit var authStore: GitHubAuthStore
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var detectedDeviceProfile: DeviceProfile
    private var uiState by mutableStateOf(DriverUiState())
    private lateinit var library: DriverLibrary
    private val cancellations = ConcurrentHashMap<String, AtomicBoolean>()
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var authJob: Job? = null
    private var selectedTab by mutableStateOf("Drivers")
    private var editingDriver by mutableStateOf<SavedDriver?>(null)
    private var releaseDetails by mutableStateOf<DriverRelease?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = AppPreferences(this)
        library = DriverLibrary(this)
        preferences.enableNewCuratedSources()
        authStore = GitHubAuthStore(this)
        detectedDeviceProfile = DeviceProfile("Detecting device…", null)
        deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
        uiState = uiState.copy(
            destinationName = preferences.destinationName,
            autoUpdate = preferences.autoUpdate,
            downloadedUrls = preferences.downloadedUrls,
            recommendedOnly = preferences.recommendedOnly,
            mostRecentOnly = preferences.mostRecentOnly,
            deviceProfile = deviceProfile.label,
            githubUser = authStore.userName,
            themeMode = preferences.themeMode,
            accentColor = preferences.accentColor,
            ramboMode = preferences.ramboMode,
            stableOnly = preferences.stableOnly,
            wifiOnly = preferences.wifiOnly,
            library = library.all(),
            lastChecked = preferences.lastCatalogCheck,
            message = library.error(),
        )
        setContent {
            DriverDriverTheme(uiState.themeMode, uiState.accentColor, uiState.ramboMode) { DriverDriverScreen() }
        }
        activityScope.launch {
            detectedDeviceProfile = withContext(Dispatchers.Default) { DeviceAdvisor.detect() }
            deviceProfile = DeviceAdvisor.withOverride(detectedDeviceProfile, preferences.gpuGenerationOverride)
            uiState = uiState.copy(deviceProfile = deviceProfile.label)
        }
        refreshCatalog()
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
        return (DriverCatalog.curated + custom).distinctBy { it.repo }.map { it.copy(enabled = it.repo in enabled) }
    }

    private fun refreshCatalog() {
        if (uiState.loadingState == LoadingState.LOADING) return
        uiState = uiState.copy(loadingState = LoadingState.LOADING, message = null)
        activityScope.launch {
            val configured = allConfiguredSources()
            val enabledSources = DriverCatalog.enabledSources(configured)
            val requestRepos = enabledSources.map { it.repo }.toSet()
            try {
                val client = GitHubClient(authStore.token(), this@MainActivity)
                val saved = withContext(Dispatchers.IO) {
                    client.loadSavedCatalog(enabledSources)
                }
                if (saved.releases.isNotEmpty() && uiState.releases.isEmpty()) {
                    uiState = uiState.copy(
                        sources = mergeSources(configured, saved.sources),
                        releases = saved.releases,
                    )
                }
                val snapshot = withContext(Dispatchers.IO) {
                    client.loadCatalog(enabledSources)
                }
                if (snapshot.failures.isEmpty()) preferences.lastCatalogCheck = Instant.now().toString()
                uiState = uiState.copy(
                    loadingState = LoadingState.READY,
                    sources = mergeSources(configured, snapshot.sources),
                    releases = snapshot.releases,
                    rateLimitRemaining = snapshot.rateLimitRemaining,
                    sourceErrors = snapshot.failures,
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
                if (isActive) refreshIfEnabledSourcesChanged(requestRepos)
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
        }
    }

    private fun refreshIfEnabledSourcesChanged(requestRepos: Set<String>) {
        val currentRepos = DriverCatalog.enabledSources(allConfiguredSources()).map { it.repo }.toSet()
        if (currentRepos != requestRepos) refreshCatalog()
    }

    private fun useDestination(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            val name = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, uri)?.name ?: "Selected folder"
            if (preferences.destinationUri != uri) {
                preferences.downloadedUrls = emptySet()
                uiState = uiState.copy(downloadedUrls = emptySet())
            }
            preferences.destinationUri = uri
            preferences.destinationName = name
            uiState = uiState.copy(destinationName = name, message = "Downloads will be saved to $name")
        } catch (error: Exception) {
            uiState = uiState.copy(message = error.message ?: "That folder could not be used")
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
        )
        refreshCatalog()
    }

    private fun addCustomSource(repo: String): Boolean {
        val normalized = repo.trim().removePrefix("https://github.com/").removeSuffix("/")
        if (!DriverCatalog.isValidRepo(normalized)) {
            uiState = uiState.copy(message = "Use the GitHub format owner/repository.")
            return false
        }
        preferences.customRepos = preferences.customRepos + normalized
        preferences.enabledRepos = preferences.enabledRepos + normalized
        refreshCatalog()
        return true
    }

    private fun download(creator: String, asset: DriverAsset, releaseTitle: String = asset.name, releaseUrl: String = "") {
        val destination = preferences.destinationUri
        if (destination == null) {
            uiState = uiState.copy(message = if (uiState.ramboMode) "No extraction point. Choose a download folder first." else "Choose a download folder first.")
            return
        }
        if (asset.downloadUrl in uiState.downloadingUrls) return
        val cancel = AtomicBoolean(false)
        cancellations[asset.downloadUrl] = cancel
        uiState = uiState.copy(
            downloadingUrls = uiState.downloadingUrls + asset.downloadUrl,
            message = if (uiState.ramboMode) "Acquiring ${asset.name}… stay frosty." else "Downloading ${asset.name}…",
        )
        activityScope.launch {
            try {
                val savedName = withContext(Dispatchers.IO) {
                    DriverDownloader(this@MainActivity, GitHubClient(authStore.token()))
                    .download(
                        destination,
                        creator,
                        asset,
                        cancelled = { cancel.get() || !isActive },
                        progress = { bytes ->
                        runOnUiThread { uiState = uiState.copy(downloadProgress = uiState.downloadProgress + (asset.downloadUrl to bytes)) }
                        },
                    )
                }
                preferences.markDownloaded(asset.downloadUrl)
                library.save(SavedDriver(asset, creator, releaseTitle, releaseUrl, savedName.uri, Instant.now().toString()), keepNotes = true)
                uiState = uiState.copy(
                    downloadingUrls = uiState.downloadingUrls - asset.downloadUrl,
                    downloadedUrls = preferences.downloadedUrls,
                    library = library.all(),
                    downloadProgress = uiState.downloadProgress - asset.downloadUrl,
                    message = "${savedName.path} is ready. Find it in My drivers.",
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                uiState = uiState.copy(
                    downloadingUrls = uiState.downloadingUrls - asset.downloadUrl,
                    downloadProgress = uiState.downloadProgress - asset.downloadUrl,
                    message = error.message ?: "Download failed",
                )
            } finally {
                cancellations.remove(asset.downloadUrl)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::library.isInitialized) uiState = uiState.copy(library = library.all(), downloadedUrls = preferences.downloadedUrls)
    }

    override fun onDestroy() {
        cancellations.values.forEach { it.set(true) }
        activityScope.cancel()
        super.onDestroy()
    }

    private fun shareDriver(entry: SavedDriver) {
        val uri = entry.documentUri?.let(Uri::parse)
        try {
            check(uri != null && androidx.documentfile.provider.DocumentFile.fromSingleUri(this, uri)?.exists() == true) {
                "This file was moved or removed. Download it again to share it."
            }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(entry.asset.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Open driver with"))
        } catch (error: Exception) { uiState = uiState.copy(message = error.message ?: "Could not open file") }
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
        if (BuildConfig.GITHUB_CLIENT_ID.isBlank()) {
            uiState = uiState.copy(message = "GitHub sign-in is ready, but this build needs its public OAuth client ID.")
            return
        }
        if (uiState.githubAuthBusy) return
        uiState = uiState.copy(githubAuthBusy = true, message = "Requesting a GitHub sign-in code…")
        authJob = activityScope.launch {
            try {
                val auth = GitHubDeviceAuth(BuildConfig.GITHUB_CLIENT_ID)
                val code = withContext(Dispatchers.IO) { auth.begin() }
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("GitHub device code", code.userCode))
                uiState = uiState.copy(
                    githubDeviceCode = code,
                    message = "Code copied. Authorize Driver Driver in GitHub.",
                )
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.verificationUri)))
                val token = withContext(Dispatchers.IO) { auth.awaitToken(code) }
                val user = withContext(Dispatchers.IO) { auth.loadUser(token) }
                authStore.saveToken(token)
                authStore.userName = user
                uiState = uiState.copy(
                    githubUser = user,
                    githubAuthBusy = false,
                    githubDeviceCode = null,
                    message = "Signed in as @$user. GitHub API requests now use your authenticated allowance.",
                )
                authJob = null
                refreshCatalog()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                uiState = uiState.copy(
                    githubAuthBusy = false,
                    githubDeviceCode = null,
                    message = error.message ?: "GitHub sign-in failed.",
                )
                authJob = null
            }
        }
    }

    private fun cancelGitHubSignIn() {
        authJob?.cancel()
        authJob = null
        uiState = uiState.copy(
            githubAuthBusy = false,
            githubDeviceCode = null,
            message = "GitHub sign-in cancelled.",
        )
    }

    private fun signOutGitHub() {
        authStore.clear()
        uiState = uiState.copy(githubUser = null, message = "Signed out of GitHub.")
        refreshCatalog()
    }

    private fun openDonation() {
        if (BuildConfig.DONATION_URL.isBlank()) {
            uiState = uiState.copy(message = "The Buy me a coffee button needs your donation URL before release.")
            return
        }
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.DONATION_URL)))
    }

    private fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        uiState = uiState.copy(themeMode = mode)
    }

    private fun setAccentColor(color: AccentColor) {
        preferences.accentColor = color
        uiState = uiState.copy(accentColor = color)
    }

    private fun setRamboMode(enabled: Boolean) {
        preferences.ramboMode = enabled
        uiState = uiState.copy(
            ramboMode = enabled,
            message = if (enabled) "“They drew first blood, not me.”" else "Rambo Mode stood down.",
        )
    }

    private fun openStudio() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chosenman.studio")))
    }

    private fun saveLibraryEntry(entry: SavedDriver, keepNotes: Boolean = false): Boolean {
        try {
            library.save(entry, keepNotes)
            uiState = uiState.copy(library = library.all(), message = "Saved to My drivers")
            return true
        } catch (error: Exception) {
            uiState = uiState.copy(message = error.message ?: "Could not update My drivers")
            return false
        }
    }

    @Composable
    private fun DriverDriverScreen() {
        var showAddSource by remember { mutableStateOf(false) }
        var showAddSourceGuide by remember { mutableStateOf(false) }
        var showHelp by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        val requestAddSource: () -> Unit = {
            if (preferences.skipAddSourceGuide) showAddSource = true else showAddSourceGuide = true
        }
        val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) useDestination(uri)
        }
        val exportLibrary = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) try {
                contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(library.exportJson()) }
                    ?: error("Could not open the selected export file")
                uiState = uiState.copy(message = "My drivers exported.")
            } catch (error: Exception) {
                uiState = uiState.copy(message = error.message ?: "Could not export My drivers")
            }
        }
        val importLibrary = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) try {
                val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not open the selected library file")
                val recovered = library.importJson(json)
                uiState = uiState.copy(
                    library = library.all(),
                    message = if (recovered) "Saved library recovered from the import."
                    else "My drivers imported and merged.",
                )
            } catch (error: Exception) {
                uiState = uiState.copy(message = error.message ?: "Could not import My drivers")
            }
        }

        Scaffold(containerColor = Ink, topBar = {
            Column(Modifier.background(Panel).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Wordmark(Modifier.weight(1f))
                    IconButton(onClick = ::openDonation) { Icon(Icons.Outlined.Coffee, "Buy me a coffee", tint = Muted) }
                    IconButton(onClick = { showHelp = true }) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, "Help", tint = Muted) }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Outlined.Settings, "Settings", tint = Muted) }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("Drivers", "My drivers", "Games").forEach { tab ->
                        TextButton(onClick = { selectedTab = tab }, modifier = Modifier.weight(1f)) {
                            Text(tab, color = if (selectedTab == tab) Accent else Muted, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                uiState.message?.let { message ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(message, modifier = Modifier.weight(1f), color = OnSurface, fontSize = 12.sp, maxLines = 3)
                        TextButton(onClick = { uiState = uiState.copy(message = null) }) { Text("Dismiss") }
                    }
                }
                if (uiState.downloadingUrls.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val total = uiState.downloadProgress.values.sum()
                        Text("${uiState.downloadingUrls.size} downloads • ${formatBytes(total)} received", Modifier.weight(1f), color = Accent, fontSize = 12.sp)
                        TextButton(onClick = { cancellations.values.forEach { it.set(true) } }) { Text("Cancel all") }
                    }
                }
            }
        }) { padding ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                if (uiState.ramboMode) RamboBackdrop(Modifier.matchParentSize())
                val wide = maxWidth >= 840.dp
                if (selectedTab == "My drivers") {
                    LibraryScreen(
                        onExport = { exportLibrary.launch("driver-driver-library.json") },
                        onImport = { importLibrary.launch(arrayOf("application/json", "text/json")) },
                    )
                } else if (selectedTab == "Games") {
                    GameReportsScreen(deviceProfile.label, uiState.releases, onDownload = { release, asset ->
                        download(release.sourceRepo.substringBefore('/'), asset, release.title, release.htmlUrl)
                    })
                } else if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        SidePanel(
                            modifier = Modifier.width(330.dp).fillMaxHeight(),
                            onChooseFolder = { folderPicker.launch(null) },
                            onAddSource = requestAddSource,
                            onHelp = { showHelp = true },
                            onSettings = { showSettings = true },
                        )
                        DriverFeed(
                            Modifier.weight(1f),
                            onChooseFolder = { folderPicker.launch(null) },
                            onHelp = { showHelp = true },
                            onSettings = { showSettings = true },
                        )
                    }
                } else {
                    DriverFeed(
                        modifier = Modifier.fillMaxSize(),
                        onChooseFolder = { folderPicker.launch(null) },
                        compactHeader = true,
                        onAddSource = requestAddSource,
                        onHelp = { showHelp = true },
                        onSettings = { showSettings = true },
                    )
                }
            }
        }

        editingDriver?.let { entry ->
            DriverNotesDialog(entry, onDismiss = { editingDriver = null }, onSave = {
                if (saveLibraryEntry(it)) editingDriver = null
            })
        }
        releaseDetails?.let { release ->
            AlertDialog(onDismissRequest = { releaseDetails = null }, title = { Text(release.title) },
                text = { Text(release.notes.ifBlank { "No release notes supplied by this creator." }, modifier = Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))) }) { Text("View on GitHub") } },
                dismissButton = { TextButton(onClick = { releaseDetails = null }) { Text("Close") } })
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

        uiState.githubDeviceCode?.let { code ->
            GitHubCodeDialog(code, onDismiss = ::cancelGitHubSignIn)
        }


        if (showHelp) {
            DriverHelpDialog(onDismiss = { showHelp = false })
        }

        if (showSettings) {
            SettingsDialog(
                onDismiss = { showSettings = false },
                onAddSource = {
                    showSettings = false
                    requestAddSource()
                },
            )
        }
    }

    @Composable
    private fun SidePanel(
        modifier: Modifier,
        onChooseFolder: () -> Unit,
        onAddSource: () -> Unit,
        onHelp: () -> Unit,
        onSettings: () -> Unit,
    ) {
        Column(
            modifier.background(Panel).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Wordmark(Modifier.weight(1f))
                IconButton(onClick = ::openDonation) { Icon(Icons.Outlined.Coffee, "Buy me a coffee", tint = Muted) }
                IconButton(onClick = onHelp) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, "Help", tint = Muted) }
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "Settings", tint = Muted) }
            }
            Text(
                if (uiState.ramboMode) "Fresh graphics drivers,\nmission-ready." else "Fresh graphics drivers,\nwithout the scavenger hunt.",
                color = OnSurface,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
            )
            DestinationCard(onChooseFolder)
            AutoUpdateRow()
            FilterControls()
            GitHubAccountCard()
            HorizontalDivider(color = Line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (uiState.ramboMode) "SQUAD ROSTER" else "CREATORS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onAddSource) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Add own")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.sources.forEach { SourceToggle(it) }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (uiState.ramboMode) "Field rule: test one driver at a time. Friendly fire still counts."
                else "Driver Driver downloads published archives as-is. Compatibility still depends on your GPU and emulator.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            StudioCredit()
        }
    }

    @Composable
    private fun DriverFeed(
        modifier: Modifier,
        onChooseFolder: () -> Unit,
        compactHeader: Boolean = false,
        onAddSource: () -> Unit = {},
        onHelp: () -> Unit = {},
        onSettings: () -> Unit = {},
    ) {
        val enabledRepos = uiState.sources.filter { it.enabled }.map { it.repo }.toSet()
        val filteredReleases = uiState.releases.filter { release ->
            release.sourceRepo in enabledRepos &&
                (!uiState.stableOnly || !release.prerelease) &&
                (!uiState.recommendedOnly || DeviceAdvisor.isRecommended(release, deviceProfile)) &&
                (uiState.searchQuery.isBlank() ||
                    release.title.contains(uiState.searchQuery, true) ||
                    release.sourceName.contains(uiState.searchQuery, true) ||
                    release.assets.any { it.name.contains(uiState.searchQuery, true) })
        }
        val visibleReleases = if (uiState.mostRecentOnly) {
            filteredReleases.distinctBy { it.sourceRepo }
        } else {
            filteredReleases
        }
        val listState = rememberLazyListState()
        var showSetup by rememberSaveable { mutableStateOf(uiState.destinationName == null) }

        Box(modifier) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    start = if (compactHeader) 18.dp else 34.dp,
                    end = if (compactHeader) 28.dp else 42.dp,
                    top = 24.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            item {
                if (compactHeader) {
                    TextButton(onClick = { showSetup = !showSetup }) { Text(if (showSetup) "Hide download setup" else "Folder, filters & GitHub") }
                    if (showSetup) {
                    DestinationCard(onChooseFolder)
                    Spacer(Modifier.height(12.dp))
                    AutoUpdateRow()
                    Spacer(Modifier.height(12.dp))
                    FilterControls()
                    Spacer(Modifier.height(12.dp))
                    GitHubAccountCard()
                    Spacer(Modifier.height(22.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (uiState.ramboMode) "FIELD INTELLIGENCE" else "LATEST DRIVERS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(if (uiState.ramboMode) "Mission briefing" else "Release feed", color = OnSurface, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = ::refreshCatalog, enabled = uiState.loadingState != LoadingState.LOADING) {
                        if (uiState.loadingState == LoadingState.LOADING) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, "Refresh", tint = Accent)
                        }
                    }
                }
            }
            if (uiState.ramboMode) {
                item { RamboMissionBanner() }
            }
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { uiState = uiState.copy(searchQuery = it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (uiState.ramboMode) "Recon creators, releases, or supplies" else "Search creators, releases, or file names") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
            }
            if (uiState.sourceErrors.isNotEmpty()) {
                item { StatusStrip(uiState.sourceErrors.entries.joinToString("\n") { "${it.key}: ${it.value}" }) }
            }
            if (compactHeader) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (uiState.ramboMode) "POPULAR COMMANDOS" else "POPULAR CREATORS",
                            color = Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onAddSource) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Add own")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.sources.forEach { SourceToggle(it, compact = true) }
                    }
                }
            }
            if (uiState.loadingState == LoadingState.LOADING && uiState.releases.isEmpty()) {
                item { LoadingCard() }
            } else if (visibleReleases.isEmpty()) {
                item { EmptyCard() }
            } else {
                items(visibleReleases, key = { "${it.sourceRepo}:${it.tag}" }) { release -> ReleaseCard(release) }
            }
            item {
                uiState.lastChecked?.let { Text("Last complete refresh: ${formatDate(it)}", color = Muted, fontSize = 11.sp) }
                val limit = uiState.rateLimitRemaining?.let { "$it GitHub API requests remaining this hour" }
                    ?: "Public GitHub releases • no account required"
                Text(limit, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 12.dp))
                StudioCredit()
            }
            }
            VisibleScrollIndicator(
                listState = listState,
                modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 24.dp, horizontal = 7.dp),
            )
        }
    }

    @Composable
    private fun RamboMissionBanner() {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF373D24))
                .border(1.dp, Color(0xFF6D7046), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.rambo_explosion),
                contentDescription = null,
                modifier = Modifier.size(46.dp),
            )
            Spacer(Modifier.width(11.dp))
            Column {
                Text("WELCOME TO THE DRIVER JUNGLE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("Pick the right loadout. Test it. If it misbehaves, retreat and redeploy.", color = OnSurface, fontSize = 11.sp)
            }
        }
    }

    @Composable
    private fun VisibleScrollIndicator(
        listState: androidx.compose.foundation.lazy.LazyListState,
        modifier: Modifier = Modifier,
    ) {
        val trackColor = Line.copy(alpha = .7f)
        val thumbColor = Accent
        Canvas(modifier.width(5.dp).fillMaxHeight()) {
            val layout = listState.layoutInfo
            val totalItems = layout.totalItemsCount
            val visibleItems = layout.visibleItemsInfo
            if (totalItems == 0 || visibleItems.size >= totalItems) return@Canvas

            val visibleFraction = (visibleItems.size.toFloat() / totalItems).coerceIn(.12f, .72f)
            val thumbHeight = (size.height * visibleFraction).coerceAtLeast(42.dp.toPx())
            val firstItem = visibleItems.firstOrNull()
            val itemProgress = if (firstItem == null || firstItem.size == 0) 0f
                else (-firstItem.offset.toFloat() / firstItem.size).coerceIn(0f, 1f)
            val maxFirstIndex = (totalItems - visibleItems.size).coerceAtLeast(1)
            val progress = ((listState.firstVisibleItemIndex + itemProgress) / maxFirstIndex).coerceIn(0f, 1f)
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
    private fun Wordmark(modifier: Modifier = Modifier) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Ink),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.driver_mark),
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(40.dp),
                )
                if (uiState.ramboMode) {
                    Image(
                        painter = painterResource(R.drawable.rambo_bullet_impact),
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.TopStart).size(18.dp),
                    )
                    Image(
                        painter = painterResource(R.drawable.rambo_bullet_impact),
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(13.dp),
                        alpha = .85f,
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column {
                Text("DRIVER", color = OnSurface, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp, lineHeight = 15.sp)
                Text("DRIVER", color = Accent, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp, lineHeight = 15.sp)
            }
        }
    }

    @Composable
    private fun RamboBackdrop(modifier: Modifier = Modifier) {
        Box(modifier) {
            Image(
                painter = painterResource(R.drawable.rambo_camo),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alpha = .34f,
            )
            Box(Modifier.matchParentSize().background(Color(0x9910140C)))
            Image(
                painter = painterResource(R.drawable.rambo_bullet_impact),
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 145.dp, end = 92.dp).size(58.dp),
                alpha = .68f,
            )
            Image(
                painter = painterResource(R.drawable.rambo_bullet_impact),
                contentDescription = null,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 58.dp, bottom = 155.dp).size(45.dp),
                alpha = .62f,
            )
            Image(
                painter = painterResource(R.drawable.rambo_bullet_impact),
                contentDescription = null,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 185.dp, bottom = 70.dp).size(34.dp),
                alpha = .52f,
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
                    Text(if (uiState.ramboMode) "EXTRACTION POINT" else "DOWNLOAD FOLDER", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (uiState.ramboMode) "Auto-deploy updates" else "Automatic updates", color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(if (uiState.ramboMode) "Call for reinforcements every 12 hours" else "Check selected creators every 12 hours", color = Muted, fontSize = 11.sp)
            }
            Switch(checked = uiState.autoUpdate, onCheckedChange = ::setAutoUpdate)
        }
    }

    @Composable
    private fun FilterControls() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleSetting("Stable releases only", "Hide previews in the feed and automatic downloads", uiState.stableOnly) { enabled ->
                preferences.stableOnly = enabled
                uiState = uiState.copy(stableOnly = enabled)
            }
            ToggleSetting(
                title = if (uiState.ramboMode) "Recommended loadout" else "Recommended for your device",
                detail = if (deviceProfile.adrenoGeneration == null) {
                    "${uiState.deviceProfile} • GPU unknown; showing all"
                } else uiState.deviceProfile,
                checked = uiState.recommendedOnly,
                onCheckedChange = ::setRecommendedOnly,
            )
            ToggleSetting(
                title = if (uiState.ramboMode) "Newest intel only" else "Show most recent only",
                detail = if (uiState.ramboMode) "One field report per creator" else "One release per creator",
                checked = uiState.mostRecentOnly,
                onCheckedChange = ::setMostRecentOnly,
            )
        }
    }

    @Composable
    private fun ToggleSetting(
        title: String,
        detail: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(detail, color = Muted, fontSize = 10.sp)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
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
                        fontSize = 10.sp,
                    )
                }
                TextButton(
                    onClick = { if (uiState.githubUser == null) beginGitHubSignIn() else signOutGitHub() },
                    enabled = !uiState.githubAuthBusy,
                ) { Text(if (uiState.githubUser == null) "Sign in" else "Sign out") }
            }
        }
    }

    @Composable
    private fun SourceToggle(source: DriverSource, compact: Boolean = false) {
        val border = if (source.enabled) Accent.copy(alpha = .6f) else Line
        Row(
            Modifier.clip(RoundedCornerShape(12.dp))
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .background(if (source.enabled) AccentDim else Color.Transparent)
                .clickable { toggleSource(source) }
                .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(if (compact) 7.dp else 9.dp).clip(CircleShape)
                    .background(if (source.enabled) Accent else Muted),
            )
            Spacer(Modifier.width(9.dp))
            Column(if (compact) Modifier else Modifier.weight(1f)) {
                Text(source.displayName, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                if (!compact) Text("★ ${formatStars(source.stars)}", color = Muted, fontSize = 10.sp)
            }
        }
    }

    @Composable
    private fun ReleaseCard(release: DriverRelease) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(20.dp)),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(release.sourceName.uppercase(), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            if (release.prerelease) {
                                Text("  •  PRE-RELEASE", color = Warning, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(release.title, color = OnSurface, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(
                            "${formatDate(release.publishedAt)}  •  ${deviceProfile.label} • Check creator compatibility notes",
                            color = Muted,
                            fontSize = 11.sp,
                        )
                    }
                    Text(release.tag, color = Muted, fontSize = 11.sp, modifier = Modifier.background(Surface, RoundedCornerShape(8.dp)).padding(8.dp))
                }
                HorizontalDivider(color = Line)
                TextButton(onClick = { releaseDetails = release }) { Text("Release notes & source") }
                release.assets.filter { !uiState.recommendedOnly || DeviceAdvisor.isAssetRecommended(release, it, deviceProfile) }.forEach { asset -> AssetRow(release, asset) }
            }
        }
    }

    @Composable
    private fun AssetRow(release: DriverRelease, asset: DriverAsset) {
        val downloading = asset.downloadUrl in uiState.downloadingUrls
        val downloaded = asset.downloadUrl in uiState.downloadedUrls
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (downloaded) Icons.Outlined.CheckCircle else Icons.Outlined.CloudDownload,
                null,
                tint = if (downloaded) Accent else Muted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(asset.name, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                Text("${formatBytes(asset.sizeBytes)}  •  ${asset.downloadCount} downloads", color = Muted, fontSize = 10.sp)
                if (downloading) {
                    val bytes = uiState.downloadProgress[asset.downloadUrl] ?: 0L
                    Text(if (bytes == 0L) "Queued / connecting…" else "${formatBytes(bytes)} / ${formatBytes(asset.sizeBytes)}", color = Accent, fontSize = 11.sp)
                    TextButton(onClick = { cancellations[asset.downloadUrl]?.set(true) }) { Text("Cancel") }
                }
                TextButton(onClick = {
                    saveLibraryEntry(
                        SavedDriver(
                            asset,
                            release.sourceRepo.substringBefore('/'),
                            release.title,
                            release.htmlUrl,
                            savedAt = Instant.now().toString(),
                        ),
                        keepNotes = true,
                    )
                }) { Text(if (uiState.library.any { it.asset.downloadUrl == asset.downloadUrl }) "Saved" else "Save for later") }
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = { download(release.sourceRepo.substringBefore('/'), asset, release.title, release.htmlUrl) },
                enabled = !downloading,
                colors = ButtonDefaults.buttonColors(containerColor = if (downloaded) Surface else Accent, contentColor = if (downloaded) OnSurface else Ink),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                if (downloading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text(
                    if (uiState.ramboMode) if (downloaded) "Reload" else "Deploy" else if (downloaded) "Again" else "Get",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
        }
    }

    @Composable
    private fun StatusStrip(message: String) {
        AnimatedVisibility(visible = true) {
            Text(
                message,
                color = OnSurface,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().background(AccentDim, RoundedCornerShape(12.dp)).padding(13.dp),
            )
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
    private fun EmptyCard() {
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (uiState.ramboMode) "No drivers survived the filter" else "No matching drivers", color = OnSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(if (uiState.ramboMode) "Recruit a creator or clear the recon field." else "Enable a creator or clear your search.", color = Muted, fontSize = 12.sp)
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
    private fun GitHubCodeDialog(code: GitHubDeviceCode, onDismiss: () -> Unit) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Finish signing in") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Enter this code on GitHub. It has also been copied to your clipboard.")
                    Text(code.userCode, color = Accent, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Text("Driver Driver is waiting securely; no GitHub password is entered in the app.")
                }
            },
            confirmButton = {
                TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.verificationUri))) }) {
                    Text("Open GitHub")
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Hide") } },
        )
    }

    @Composable
    private fun DriverHelpDialog(onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Driver help") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        HelpSection(
                            "Why would I use another driver?",
                            "Android emulators can load a user-space graphics driver instead of the phone's system Vulkan driver. A newer Turnip driver can fix rendering, improve compatibility, or improve performance—but the system driver may still be best for some games.",
                        )
                    }
                    item {
                        HelpSection(
                            "Where do I start?",
                            "Leave Recommended for your device enabled. Choose one current stable release from a trusted creator, download its ZIP or adpkg archive, then use your emulator's Install driver or GPU driver menu to select that untouched file.",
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
        )
    }

    @Composable
    private fun HelpSection(title: String, body: String) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = OnSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }

    @Composable
    private fun SettingsDialog(onDismiss: () -> Unit, onAddSource: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Settings") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text("DOWNLOADS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        ToggleSetting("Unmetered network only", "Automatic downloads wait for an unmetered connection", uiState.wifiOnly) { enabled ->
                            preferences.wifiOnly = enabled
                            uiState = uiState.copy(wifiOnly = enabled)
                            if (preferences.autoUpdate) UpdateScheduler.schedule(this@MainActivity)
                        }
                        Text(preferences.lastUpdateSummary ?: "No background update has run yet.", color = Muted, fontSize = 12.sp)
                    }
                    item {
                        Text("DEVICE MATCHING", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Override automatic GPU detection when it is incorrect. Unknown GPUs show all archives.",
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
                                    .clickable { setGpuGenerationOverride(generation) }
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = preferences.gpuGenerationOverride == generation,
                                    onClick = { setGpuGenerationOverride(generation) },
                                )
                                Text(label, color = OnSurface)
                            }
                        }
                    }
                    item {
                        Text("CUSTOM SOURCES", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                    item {
                        Text("APPEARANCE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        ThemeMode.entries.forEach { mode ->
                            Row(
                                Modifier.fillMaxWidth().clickable { setThemeMode(mode) }.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = uiState.themeMode == mode, onClick = { setThemeMode(mode) })
                                Text(
                                    when (mode) {
                                        ThemeMode.AUTO -> "Auto (follow device)"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    },
                                    color = OnSurface,
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Surface)
                                .clickable { setRamboMode(!uiState.ramboMode) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("RAMBO MODE", color = if (uiState.ramboMode) Accent else OnSurface, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                Text(
                                    "“They drew first blood, not me.”",
                                    color = Muted,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = uiState.ramboMode, onCheckedChange = ::setRamboMode)
                        }
                    }
                    item {
                        Text("HIGHLIGHT COLOR", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AccentColor.entries.forEach { accent ->
                                val color = Color(accent.argb)
                                Column(
                                    Modifier.clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (uiState.accentColor == accent) 2.dp else 1.dp,
                                            color = if (uiState.accentColor == accent) color else Line,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { setAccentColor(accent) }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.size(28.dp).clip(CircleShape).background(color))
                                    Spacer(Modifier.height(5.dp))
                                    Text(accent.label, color = OnSurface, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                    item {
                        HorizontalDivider(color = Line)
                        TextButton(onClick = onAddSource) {
                            Icon(Icons.Outlined.Add, null)
                            Spacer(Modifier.width(7.dp))
                            Text("Add a GitHub source")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        )
    }

    @Composable
    private fun LibraryScreen(onExport: () -> Unit, onImport: () -> Unit) {
        var query by rememberSaveable { mutableStateOf("") }
        var knownGoodOnly by rememberSaveable { mutableStateOf(false) }
        val entries = uiState.library.filter {
            (!knownGoodOnly || it.verdict == DriverVerdict.WORKS) &&
                listOf(it.asset.name, it.game, it.emulator, it.notes, it.creator).any { text -> text.contains(query, true) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text("My drivers", color = OnSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Keep the drivers that work, and remember which games you tested. Notes stay on this device.", color = Muted)
                library.error()?.let { Text(it, color = Warning, fontSize = 12.sp) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExport, enabled = library.error() == null) { Text("Export library") }
                    OutlinedButton(onClick = onImport) { Text("Import / merge") }
                }
            }
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search drivers, games or notes") }, singleLine = true)
                ToggleSetting("Known good only", "Your own tested drivers", knownGoodOnly) { knownGoodOnly = it }
            }
            if (entries.isEmpty()) item {
                Text("No saved drivers match. Download a driver or choose Save for later in the Drivers tab.", color = Muted)
            }
            items(entries, key = { it.asset.downloadUrl }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(entry.asset.name, color = OnSurface, fontWeight = FontWeight.Bold)
                        Text("${entry.creator} • ${entry.verdict.label}", color = Accent)
                        Text(if (entry.documentUri != null) "Downloaded • ${formatBytes(entry.asset.sizeBytes)}" else "Saved for later", color = Muted, fontSize = 12.sp)
                        if (entry.game.isNotBlank()) Text(entry.game, color = OnSurface)
                        if (entry.emulator.isNotBlank()) Text(entry.emulator, color = Muted)
                        if (entry.notes.isNotBlank()) Text(entry.notes, color = Muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editingDriver = entry }) { Text("Game notes") }
                            if (entry.documentUri != null) TextButton(onClick = { shareDriver(entry) }) { Text("Open / share") }
                            TextButton(onClick = { download(entry.creator, entry.asset, entry.releaseTitle, entry.releaseUrl) }, enabled = entry.asset.downloadUrl !in uiState.downloadingUrls) {
                                Text(if (entry.asset.downloadUrl in uiState.downloadingUrls) "Downloading…" else if (entry.documentUri == null) "Download" else "Download again")
                            }
                            TextButton(onClick = {
                                library.forget(entry.asset.downloadUrl)
                                uiState = uiState.copy(library = library.all(), message = "Removed from library. The downloaded file is still in your folder.")
                            }) { Text("Forget") }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DriverNotesDialog(entry: SavedDriver, onDismiss: () -> Unit, onSave: (SavedDriver) -> Unit) {
        var game by remember { mutableStateOf(entry.game) }
        var emulator by remember { mutableStateOf(entry.emulator) }
        var notes by remember { mutableStateOf(entry.notes) }
        var verdict by remember { mutableStateOf(entry.verdict) }
        AlertDialog(onDismissRequest = onDismiss, title = { Text("Game notes") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(entry.asset.name, fontSize = 12.sp)
                OutlinedTextField(game, { game = it.take(200) }, label = { Text("Games tested") })
                OutlinedTextField(emulator, { emulator = it.take(200) }, label = { Text("Emulator and version") })
                DriverVerdict.entries.forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { verdict = option }) {
                        RadioButton(verdict == option, { verdict = option }); Text(option.label)
                    }
                }
                OutlinedTextField(notes, { notes = it.take(4000) }, label = { Text("Settings, results or problems") }, minLines = 3)
            }
        }, confirmButton = { TextButton(onClick = { onSave(entry.copy(game = game, emulator = emulator, notes = notes, verdict = verdict)) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
    }

    @Composable
    private fun StudioCredit() {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = ::openStudio).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("BUILT BY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("Chosen Man Studio", color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("chosenman.studio", color = Accent, fontSize = 10.sp)
            }
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open Chosen Man Studio", tint = Muted, modifier = Modifier.size(18.dp))
        }
    }
}

private data class DriverColors(
    val ink: Color,
    val panel: Color,
    val surface: Color,
    val line: Color,
    val accent: Color,
    val accentDim: Color,
    val muted: Color,
    val warning: Color,
    val onSurface: Color,
)

private val LocalDriverColors = compositionLocalOf {
    DriverColors(
        ink = Color(0xFF0B0D0F),
        panel = Color(0xFF12161A),
        surface = Color(0xFF1A2025),
        line = Color(0xFF293138),
        accent = Color(0xFFA6FF4D),
        accentDim = Color(0x1FA6FF4D),
        muted = Color(0xFF8E9AA3),
        warning = Color(0xFFFFB44D),
        onSurface = Color.White,
    )
}

private val Ink: Color @Composable get() = LocalDriverColors.current.ink
private val Panel: Color @Composable get() = LocalDriverColors.current.panel
private val Surface: Color @Composable get() = LocalDriverColors.current.surface
private val Line: Color @Composable get() = LocalDriverColors.current.line
private val Accent: Color @Composable get() = LocalDriverColors.current.accent
private val AccentDim: Color @Composable get() = LocalDriverColors.current.accentDim
private val Muted: Color @Composable get() = LocalDriverColors.current.muted
private val Warning: Color @Composable get() = LocalDriverColors.current.warning
private val OnSurface: Color @Composable get() = LocalDriverColors.current.onSurface

@Composable
private fun DriverDriverTheme(
    themeMode: ThemeMode,
    accentChoice: AccentColor,
    ramboMode: Boolean,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = if (ramboMode) Color(0xFFC8B36A) else Color(accentChoice.argb)
    val colors = if (ramboMode) {
        DriverColors(
            ink = Color(0xFF11140E),
            panel = Color(0xFF24281B),
            surface = Color(0xFF343923),
            line = Color(0xFF626448),
            accent = accent,
            accentDim = Color(0x38C8B36A),
            muted = Color(0xFFA8A48C),
            warning = Color(0xFFB86838),
            onSurface = Color(0xFFE8E2CF),
        )
    } else if (dark) {
        DriverColors(
            ink = Color(0xFF0B0D0F),
            panel = Color(0xFF12161A),
            surface = Color(0xFF1A2025),
            line = Color(0xFF293138),
            accent = accent,
            accentDim = accent.copy(alpha = .12f),
            muted = Color(0xFF8E9AA3),
            warning = Color(0xFFFFB44D),
            onSurface = Color(0xFFF7F8F8),
        )
    } else {
        DriverColors(
            ink = Color(0xFFF4F6F3),
            panel = Color(0xFFFFFFFF),
            surface = Color(0xFFE9EDE7),
            line = Color(0xFFD2D8CF),
            accent = accent,
            accentDim = accent.copy(alpha = .16f),
            muted = Color(0xFF5F6B62),
            warning = Color(0xFF9A5A00),
            onSurface = Color(0xFF111511),
        )
    }
    val scheme = if (dark || ramboMode) {
        androidx.compose.material3.darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF0B0D0F),
            background = colors.ink,
            surface = colors.panel,
            surfaceVariant = colors.surface,
            surfaceContainer = colors.panel,
            surfaceContainerHigh = colors.surface,
            onSurface = colors.onSurface,
            onSurfaceVariant = colors.muted,
            outline = colors.line,
        )
    } else {
        androidx.compose.material3.lightColorScheme(
            primary = accent,
            onPrimary = Color(0xFF101510),
            background = colors.ink,
            surface = colors.panel,
            surfaceVariant = colors.surface,
            surfaceContainer = colors.panel,
            surfaceContainerHigh = colors.surface,
            onSurface = colors.onSurface,
            onSurfaceVariant = colors.muted,
            outline = colors.line,
        )
    }
    CompositionLocalProvider(LocalDriverColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

private fun formatStars(value: Int): String = when {
    value >= 1000 -> DecimalFormat("0.#k").format(value / 1000.0)
    else -> value.toString()
}

private fun formatBytes(value: Long): String = when {
    value >= 1024L * 1024 -> String.format("%.1f MB", value / (1024.0 * 1024.0))
    value >= 1024 -> String.format("%.0f KB", value / 1024.0)
    else -> "$value B"
}

private fun formatDate(value: String): String = try {
    DateTimeFormatter.ofPattern("MMM d, yyyy")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(value))
} catch (_: Exception) { value.take(10) }
