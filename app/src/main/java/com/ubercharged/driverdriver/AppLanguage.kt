package com.ubercharged.driverdriver

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import java.util.Locale

// Language names are shown in their own language, even when the current one is unfamiliar.
internal val supportedLanguages = linkedMapOf(
    "en" to "English", "es" to "Español", "pt-BR" to "Português (Brasil)", "fr" to "Français",
    "de" to "Deutsch", "it" to "Italiano", "ja" to "日本語", "zh-Hans" to "简体中文",
    "ko" to "한국어", "id" to "Bahasa Indonesia", "ru" to "Русский",
)

internal fun languageTag(locale: Locale?): String {
    if (locale == null) return ""
    return supportedLanguages.keys.firstOrNull {
        Locale.forLanguageTag(it).language == locale.language
    }.orEmpty()
}

@Composable
internal fun LanguagePicker(compact: Boolean = false) {
    var show by rememberSaveable { mutableStateOf(false) }
    val active = languageTag(AppCompatDelegate.getApplicationLocales()[0])
    val default = stringResource(R.string.language_system)
    val title = stringResource(R.string.language)
    val label = supportedLanguages[active] ?: default
    if (compact) {
        ToolButton(if (active.isBlank()) title else label, Icons.Outlined.Language) { show = true }
    } else {
        Row(Modifier.fillMaxWidth().focusOutline().clip(MaterialTheme.shapes.medium).background(Surface)
            .clickable(role = Role.Button) { show = true }.heightIn(min = 56.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Language, null, tint = Accent)
            Column(Modifier.weight(1f)) {
                Text(title, style = type.titleMedium, color = OnSurface)
                Text(label, style = type.bodySmall, color = Muted)
            }
            Icon(Icons.Outlined.ExpandMore, null, tint = Muted)
        }
    }
    if (show) AlertDialog(onDismissRequest = { show = false }, title = { Text(title) }, text = {
        val choices = remember { listOf("") + supportedLanguages.keys }
        val list = rememberLazyListState(initialFirstVisibleItemIndex = choices.indexOf(active).coerceAtLeast(0))
        val current = remember { FocusRequester() }
        var needsFocus by remember { mutableStateOf(true) }
        Box {
            LazyColumn(Modifier.selectableGroup().padding(end = 8.dp), state = list) {
                items(choices, key = { it }) { tag ->
                    val selected = tag == active
                    val target = if (selected) Modifier.focusRequester(current) else Modifier
                    Row(target.fillMaxWidth().focusOutline().selectable(selected, role = Role.RadioButton) {
                        show = false
                        if (!selected) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                    }.heightIn(min = 52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RadioButton(selected, onClick = null)
                        Text(supportedLanguages[tag] ?: default, style = type.bodyLarge, color = OnSurface)
                    }
                    if (selected && needsFocus) LaunchedEffect(Unit) {
                        current.requestFocus()
                        needsFocus = false
                    }
                }
            }
            VisibleScrollIndicator(list, Modifier.align(Alignment.CenterEnd))
        }
    }, confirmButton = {
        TextButton(modifier = Modifier.focusOutline(), onClick = { show = false }) {
            Text(stringResource(R.string.cancel))
        }
    })
}
