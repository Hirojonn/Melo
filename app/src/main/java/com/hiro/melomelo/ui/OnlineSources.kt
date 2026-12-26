package com.hiro.melomelo.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.hiro.melomelo.AddonManifest
import com.hiro.melomelo.AddonClient
import com.hiro.melomelo.AddonConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings card that lists, toggles, adds, imports and removes online sources. */
@Composable
internal fun OnlineSourcesCard() {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var configs by remember { mutableStateOf<List<AddonConfig>>(emptyList()) }
    var editing by remember { mutableStateOf<AddonConfig?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        configs = withContext(Dispatchers.IO) { AddonClient.loadConfigs(context) }
    }
    fun save(next: List<AddonConfig>) {
        configs = next
        AddonClient.saveConfigs(context, next)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || importing) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            message = "Importing…"
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                }.getOrNull()
            }
            message = if (text == null) {
                "Couldn't read that file."
            } else {
                val result = importSources(context, text)
                configs = AddonClient.loadConfigs(context)
                result
            }
            importing = false
        }
    }

    MeloCard {
        if (configs.isEmpty()) {
            TitleAndSubtitle("No sources yet", "Add a BitChord addon to stream lossless music.")
        }
        configs.forEachIndexed { index, config ->
            if (index > 0) MeloDivider(Modifier.padding(vertical = MeloSpacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SwitchRow(
                    title = config.name,
                    subtitle = "${config.quality} · ${android.net.Uri.parse(config.baseUrl).host.orEmpty()}",
                    checked = config.enabled,
                    onCheckedChange = { enabled ->
                        save(configs.map { if (it.id == config.id) it.copy(enabled = enabled) else it })
                    },
                    modifier = Modifier.weight(1f),
                    subtitleMaxLines = 1,
                )
                if (!config.id.startsWith("builtin:")) {
                    ActionIcon(IconType.Settings, "Check ${config.name} and set quality", {
                        editing = config
                        showAdd = true
                    }, iconColor = palette.muted)
                }
                ActionIcon(
                    IconType.Close,
                    "Remove ${config.name}",
                    { save(configs.filterNot { it.id == config.id }) },
                    iconColor = palette.muted,
                )
            }
        }
        message?.let {
            Text(it, Modifier.padding(top = MeloSpacing.sm), color = palette.muted, style = MeloType.Body)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
        ) {
            MeloPrimaryButton("Add source", { editing = null; showAdd = true }, Modifier.weight(1f), enabled = !importing)
            MeloGhostButton(
                "Import file",
                { importLauncher.launch(arrayOf("*/*")) },
                Modifier.weight(1f),
                enabled = !importing,
            )
        }
    }

    if (showAdd) {
        MeloSheet(if (editing == null) "Add online source" else "Source quality", onDismiss = { showAdd = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AddSourceForm(editing) { config ->
                    message = if (editing == null) "Added ${config.name}." else "Updated ${config.name}."
                    showAdd = false
                    configs = AddonClient.loadConfigs(context)
                }
            }
        }
    }
}

/** The same manifest check and quality selection is used from both entry points. */
@Composable
internal fun AddSourceForm(editing: AddonConfig? = null, onAdded: (AddonConfig) -> Unit) {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember(editing) { mutableStateOf(editing?.baseUrl.orEmpty()) }
    var checked by remember(editing) { mutableStateOf<Pair<String, AddonManifest>?>(null) }
    var quality by remember(editing) { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun checkSource() {
        checking = true
        error = null
        scope.launch {
            AddonClient.inspectSource(url).onSuccess { result ->
                val options = result.second.qualityOptions
                quality = options.firstOrNull { it.first == editing?.quality }?.first ?: result.second.defaultQuality
                checked = result
            }.onFailure { error = it.message ?: "Couldn’t check this source." }
            checking = false
        }
    }
    LaunchedEffect(editing) { if (editing != null) checkSource() }

    Column(Modifier.fillMaxWidth()) {
        if (editing == null) {
            Text("Paste a BitChord-compatible HTTPS address or manifest.json link. Use a source you trust with your searches.",
                color = palette.muted, style = MeloType.Body)
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; checked = null; error = null },
                modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.md),
                enabled = !checking,
                singleLine = true,
                label = { Text("Source URL") },
                placeholder = { Text("https://…/manifest.json") },
                isError = error != null,
            )
        }
        val ready = checked
        if (ready != null) {
            val manifest = ready.second
            TitleAndSubtitle(manifest.name, "Requested quality · actual playback depends on the track",
                Modifier.padding(vertical = MeloSpacing.md))
            manifest.qualityOptions.forEach { (value, label) ->
                OptionRow(label, null, quality == value) { quality = value }
            }
        }
        error?.let { Text(it, color = palette.error, style = MeloType.Body, modifier = Modifier.padding(top = MeloSpacing.sm)) }
        MeloPrimaryButton(
            text = when {
                checking -> "Checking…"
                ready == null -> "Check source"
                editing != null -> "Save quality"
                else -> "Add source"
            },
            onClick = {
                if (ready == null) checkSource() else {
                    runCatching {
                        AddonClient.saveSource(context, ready.first, ready.second, quality, editingId = editing?.id)
                    }.onSuccess(onAdded).onFailure { error = it.message }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.md),
            enabled = !checking && url.isNotBlank(),
        )
    }
}

private suspend fun importSources(context: android.content.Context, text: String): String {
    val candidates = AddonClient.parseImport(text)
    if (candidates.isEmpty()) return "No source links found in this file."
    var added = 0
    var skipped = 0
    var failed = 0
    for (candidate in candidates) {
        if (AddonClient.loadConfigs(context).any { AddonClient.normalizeBase(it.baseUrl) == candidate.baseUrl }) {
            skipped++
            continue
        }
        AddonClient.inspectSource(candidate.baseUrl).mapCatching { (base, manifest) ->
            AddonClient.saveSource(context, base, manifest, candidate.quality ?: manifest.defaultQuality, candidate.name)
        }.onSuccess { added++ }.onFailure {
            if (it is kotlinx.coroutines.CancellationException) throw it
            failed++
        }
    }
    return listOfNotNull("Added ${counted(added, "source")}.",
        "$skipped already added.".takeIf { skipped > 0 },
        "$failed invalid or unreachable.".takeIf { failed > 0 }).joinToString(" ")
}
