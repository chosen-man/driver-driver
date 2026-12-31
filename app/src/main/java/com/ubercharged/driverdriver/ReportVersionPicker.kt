package com.ubercharged.driverdriver

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun ReportVersionPicker(
    label: String, active: String?, versions: List<Pair<String, Int>>, choose: (String?) -> Unit,
) {
    // Keep a way out even when a report correction removes the last matching version.
    if (active == null && versions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, modifier = Modifier.focusOutline(),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.textButtonColors(
                containerColor = if (active == null) Panel else AccentDim,
                contentColor = if (active == null) OnSurface else Accent),
            contentPadding = PaddingValues(horizontal = 11.dp)) {
            Text(if (active == null) label else "$label · $active", style = type.labelLarge,
                modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 350.dp)) {
            val all = stringResource(R.string.all_versions)
            @Composable
            fun Entry(version: String?, count: Int? = null) {
                DropdownMenuItem(
                    text = { Text(version ?: all) },
                    trailingIcon = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (count != null) Text(count.toString(), style = type.labelLarge)
                            if (active == version) Icon(Icons.Outlined.Check, null, tint = Accent)
                        }
                    },
                    modifier = Modifier.semantics { selected = active == version },
                    onClick = { choose(version); expanded = false },
                )
            }
            Entry(null)
            for ((version, count) in versions) Entry(version, count)
        }
    }
}
