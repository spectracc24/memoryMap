package com.memorymap.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.memorymap.app.BuildConfig
import com.memorymap.app.R
import com.memorymap.app.Services
import com.memorymap.app.data.Prefs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onDoc: (String) -> Unit) {
    val ctx = LocalContext.current
    var lang by remember { mutableStateOf(Prefs.currentLanguage()) }
    var theme by remember { mutableIntStateOf(Services.prefs.themeMode) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Header(stringResource(R.string.settings_language))
            Choice(stringResource(R.string.lang_system), lang == "") { lang = ""; Prefs.setLanguage("") }
            Choice("English", lang == "en") { lang = "en"; Prefs.setLanguage("en") }
            Choice("Bahasa Indonesia", lang == "id") { lang = "id"; Prefs.setLanguage("id") }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Header(stringResource(R.string.settings_theme))
            Choice(stringResource(R.string.theme_system), theme == 0) { theme = 0; Services.prefs.themeMode = 0 }
            Choice(stringResource(R.string.theme_light), theme == 1) { theme = 1; Services.prefs.themeMode = 1 }
            Choice(stringResource(R.string.theme_dark), theme == 2) { theme = 2; Services.prefs.themeMode = 2 }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Header(stringResource(R.string.settings_about))
            Link(stringResource(R.string.doc_help)) { onDoc("help") }
            Link(stringResource(R.string.doc_privacy)) { onDoc("privacy") }
            Link(stringResource(R.string.doc_permissions)) { onDoc("permissions") }
            Link(stringResource(R.string.doc_terms)) { onDoc("terms") }
            Link(stringResource(R.string.doc_licenses)) { onDoc("licenses") }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Link(stringResource(R.string.settings_delete_all)) { confirmDelete = true }
            Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.settings_delete_all)) },
            text = { Text(stringResource(R.string.settings_delete_all_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Services.repo.deleteAll()
                    Toast.makeText(ctx, R.string.settings_deleted, Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun Header(text: String) =
    Text(text, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun Link(label: String, onClick: () -> Unit) {
    Text(label, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocScreen(kind: String, onBack: () -> Unit) {
    val (titleRes, bodyRes) = when (kind) {
        "privacy" -> R.string.doc_privacy to R.string.privacy_body
        "terms" -> R.string.doc_terms to R.string.terms_body
        "permissions" -> R.string.doc_permissions to R.string.permissions_body
        "licenses" -> R.string.doc_licenses to R.string.licenses_body
        else -> R.string.doc_help to R.string.help_body
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(titleRes)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            // Paragraphs are separated by blank lines; a paragraph starting with "# " is a heading.
            stringResource(bodyRes).split("\n\n").forEach { para ->
                if (para.startsWith("# ")) {
                    Text(para.removePrefix("# "), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                } else {
                    Text(para, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
    }
}
