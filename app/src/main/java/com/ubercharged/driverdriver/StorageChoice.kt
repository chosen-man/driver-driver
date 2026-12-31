package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// Some Android TV images resolve to a stub which immediately returns RESULT_CANCELED.
internal fun Context.hasDocumentPicker(): Boolean {
    val picker = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).resolveActivity(packageManager)
    return picker != null && !picker.packageName.endsWith(".frameworkpackagestubs")
}

internal fun Context.folderDisplayName(name: String): String =
    if (name == DOWNLOADS_LABEL) getString(R.string.downloads) + " → " + downloadsDirectory.replaceFirst(" ", "\u00a0") else name

@Composable
internal fun StorageChoice(hasPicker: Boolean, useDownloads: () -> Unit, browse: () -> Unit, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.where_drivers), style = type.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (Build.VERSION.SDK_INT >= 29) {
                    FolderOption(Icons.Outlined.Download, androidx.compose.ui.platform.LocalContext.current.folderDisplayName(DOWNLOADS_LABEL),
                        stringResource(R.string.folder_by_creator), useDownloads)
                }
                if (hasPicker) FolderOption(Icons.Outlined.CreateNewFolder, stringResource(R.string.another_folder),
                    stringResource(R.string.device_or_sd), browse)
                if (!hasPicker) Text(
                    if (Build.VERSION.SDK_INT >= 29) stringResource(R.string.no_picker)
                    else stringResource(R.string.need_picker),
                    style = type.bodyMedium, color = Muted)
                Text(stringResource(R.string.files_stay), style = type.bodySmall, color = Muted)
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun FolderOption(icon: ImageVector, name: String, detail: String, select: () -> Unit) {
    Row(Modifier.fillMaxWidth().focusOutline().clip(MaterialTheme.shapes.medium).background(Surface)
        .clickable(role = Role.Button, onClick = select).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = type.titleMedium, color = OnSurface)
            Text(detail, style = type.bodySmall, color = Muted)
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(20.dp), tint = Accent)
    }
}
