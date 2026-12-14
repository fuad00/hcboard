package net.matasar.keyboard.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.*
import net.matasar.keyboard.R
import net.matasar.keyboard.ime.*

@Composable
internal fun SpeechSettings(settings: Settings, prefs: Prefs) {
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var vocabulary by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(R.string.voice_language), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VoiceLanguage.entries.forEach { language ->
            FilterChip(selected = language == settings.voiceLanguage,
                onClick = { scope.launch { prefs.setVoiceLanguage(language) } },
                label = { Text(stringResource(when (language) {
                    VoiceLanguage.AUTOMATIC -> R.string.voice_auto
                    VoiceLanguage.RUSSIAN -> R.string.voice_ru
                    VoiceLanguage.ENGLISH -> R.string.voice_en
                })) })
        }
    }
    Text(stringResource(R.string.voice_auto_hint), style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { expanded = !expanded }) {
        Text(stringResource(if (expanded) R.string.voice_hide else R.string.voice_models))
    }
    if (expanded) VoiceModel.entries.forEach { ModelCard(it) }
    SwitchRow(stringResource(R.string.voice_developer), settings.developerTerms) {
        scope.launch { prefs.setDeveloperTerms(it) }
    }
    SwitchRow(stringResource(R.string.voice_help), settings.vocabularyHelp) {
        scope.launch { prefs.setVocabularyHelp(it) }
    }
    Text(stringResource(R.string.voice_bias_hint), style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { vocabulary = true }) { Text(stringResource(R.string.voice_terms)) }
    if (vocabulary) VocabularyDialog { vocabulary = false }
}

@Composable
private fun ModelCard(model: VoiceModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var generation by remember { mutableIntStateOf(0) }
    var installed by remember { mutableStateOf<VoiceAsset?>(null) }
    var status by remember { mutableIntStateOf(R.string.voice_check) }
    var deleting by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { generation++ }
    LaunchedEffect(generation) {
        status = R.string.voice_check
        val (exists, asset) = withContext(Dispatchers.IO) {
            val root = context.noBackupFilesDir
            model.file(root).exists() to try { ModelFiles(root).verify(model) } catch (_: java.io.IOException) { null }
        }
        installed = asset
        status = when {
            asset != null -> R.string.voice_verified
            exists -> R.string.voice_corrupt
            else -> R.string.voice_missing
        }
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (model == VoiceModel.EN) "Parakeet Unified English 0.6B" else "GigaAM-Dev v4",
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(status) + (installed?.let { " · " + it.quant } ?: ""),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            if (model == VoiceModel.EN) {
                Text(stringResource(R.string.voice_variants), style = MaterialTheme.typography.bodySmall)
            }
            for (asset in model.variants) {
                TextButton(onClick = { context.openDownload(asset) }) {
                    Text(stringResource(R.string.voice_asset, asset.quant, (asset.bytes + 500000) / 1000000))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    context.startActivity(VoiceSetupActivity.intent(context, model, needsFile = true))
                }) { Text(stringResource(if (installed == null) R.string.voice_import_button else R.string.voice_replace)) }
                if (installed != null || status == R.string.voice_corrupt) {
                    TextButton(onClick = { deleting = true }) { Text(stringResource(R.string.voice_delete)) }
                }
            }
        }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.voice_remove, model.label)) },
        confirmButton = { TextButton(onClick = {
            deleting = false
            scope.launch {
                val removed = withContext(Dispatchers.IO) { model.file(context.noBackupFilesDir).delete() }
                if (!removed) Toast.makeText(context, R.string.voice_io_error, Toast.LENGTH_SHORT).show()
                generation++
            }
        }) { Text(stringResource(R.string.voice_delete)) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(android.R.string.cancel)) } })
}

@Composable
private fun VocabularyDialog(close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<VoiceTerm>>(emptyList()) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(true) }
    var incoming by remember { mutableStateOf<List<VoiceTerm>?>(null) }
    fun error() = Toast.makeText(context, R.string.voice_io_error, Toast.LENGTH_LONG).show()
    fun save(next: List<VoiceTerm>) {
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { VoiceTerms.save(context.noBackupFilesDir, next) }
                entries = next
                editing = null
                incoming = null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error() }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) {
        try {
            entries = withContext(Dispatchers.IO) { VoiceTerms.load(context.noBackupFilesDir) }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error() }
        finally { busy = false }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    incoming = withContext(Dispatchers.IO) {
                        requireNotNull(context.contentResolver.openInputStream(uri)).use(VoiceTerms::read)
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { error() }
                finally { busy = false }
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    val bytes = VoiceTerms.encode(entries)
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                Toast.makeText(context, R.string.voice_saved, Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error() }
            finally { busy = false }
        }
    }
    AlertDialog(onDismissRequest = { if (!busy) close() },
        title = { Text(stringResource(R.string.voice_terms)) },
        text = {
            Column {
                Text(stringResource(R.string.voice_terms_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow {
                    TextButton(enabled = !busy, onClick = { importer.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.voice_import_button)) }
                    TextButton(enabled = !busy, onClick = { exporter.launch("ikeyboard-vocabulary.json") }) { Text(stringResource(R.string.voice_export)) }
                }
                if (busy) LinearProgressIndicator()
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    itemsIndexed(entries) { index, item ->
                        TextButton(onClick = { editing = index }, enabled = !busy) {
                            Text(item.term + if (item.aliases.isEmpty()) "" else " · " + item.aliases.joinToString())
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy && entries.size < 200, onClick = { editing = entries.size }) {
            Text(stringResource(R.string.voice_add)) } },
        dismissButton = { TextButton(enabled = !busy, onClick = close) { Text(stringResource(android.R.string.ok)) } })
    incoming?.let { next ->
        AlertDialog(onDismissRequest = { incoming = null },
            title = { Text(stringResource(R.string.voice_overwrite, next.size)) },
            confirmButton = { TextButton(enabled = !busy, onClick = { save(next) }) { Text(stringResource(R.string.voice_replace)) } },
            dismissButton = { TextButton(onClick = { incoming = null }) { Text(stringResource(android.R.string.cancel)) } })
    }
    editing?.let { index ->
        val old = entries.getOrNull(index)
        var name by remember(index) { mutableStateOf(old?.term.orEmpty()) }
        var aliases by remember(index) { mutableStateOf(old?.aliases?.joinToString("\n").orEmpty()) }
        var invalid by remember(index) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.voice_term)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.voice_spelling)) })
                    OutlinedTextField(aliases, { aliases = it }, minLines = 2, maxLines = 6, label = { Text(stringResource(R.string.voice_alias)) })
                    if (invalid) Text(stringResource(R.string.voice_invalid_terms), color = MaterialTheme.colorScheme.error)
                    if (old != null) TextButton(enabled = !busy, onClick = { save(entries.filterIndexed { i, _ -> i != index }) }) {
                        Text(stringResource(R.string.voice_delete))
                    }
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                val term = VoiceTerm(name.trim(), aliases.lines().map(String::trim).filter(String::isNotEmpty))
                val next = entries.toMutableList().apply { if (old == null) add(term) else set(index, term) }
                try { save(VoiceTerms.validate(next)) } catch (_: IllegalArgumentException) { invalid = true }
            }) { Text(stringResource(R.string.voice_save)) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) } })
    }
}
