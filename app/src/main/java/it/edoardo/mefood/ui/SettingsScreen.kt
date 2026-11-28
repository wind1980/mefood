package it.edoardo.mefood.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: MainViewModel, contentPadding: PaddingValues) {
    val saved by vm.settings.collectAsStateWithLifecycle()
    var apiKey by remember(saved) { mutableStateOf(saved.apiKey) }
    var model by remember(saved) { mutableStateOf(saved.model) }
    var kcal by remember(saved) { mutableStateOf(saved.goalKcal.toString()) }
    var prot by remember(saved) { mutableStateOf(saved.goalProtein.toString()) }
    var carb by remember(saved) { mutableStateOf(saved.goalCarbs.toString()) }
    var fat by remember(saved) { mutableStateOf(saved.goalFat.toString()) }
    var fib by remember(saved) { mutableStateOf(saved.goalFiber.toString()) }
    var showKey by remember { mutableStateOf(false) }
    var models by remember { mutableStateOf<List<String>?>(null) }
    var loadingModels by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current

    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {
        it?.let(vm::exportBackup)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        it?.let(vm::exportCsv)
    }
    val importZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(vm::importBackup)
    }

    fun save() {
        vm.saveSettings(
            saved.copy(
                apiKey = apiKey,
                model = model,
                goalKcal = kcal.toIntOrNull() ?: saved.goalKcal,
                goalProtein = prot.toIntOrNull() ?: saved.goalProtein,
                goalCarbs = carb.toIntOrNull() ?: saved.goalCarbs,
                goalFat = fat.toIntOrNull() ?: saved.goalFat,
                goalFiber = fib.toIntOrNull() ?: saved.goalFiber,
            ),
        )
    }

    Column(
        Modifier
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Impostazioni", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp, start = 4.dp))

        Section(Icons.Rounded.AutoAwesome, "Intelligenza artificiale (Gemini)") {
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Chiave API") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Mostra chiave")
                    }
                },
                shape = MaterialTheme.shapes.small,
            )
            TextButton(onClick = { uri.openUri("https://aistudio.google.com/apikey") }) {
                Text("Crea o copia la chiave da Google AI Studio")
            }
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Modello") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            )
            OutlinedButton(
                onClick = {
                    loadingModels = true
                    modelError = null
                    scope.launch {
                        try {
                            models = vm.listModels(apiKey)
                        } catch (e: Exception) {
                            modelError = e.message
                        }
                        loadingModels = false
                    }
                },
                enabled = !loadingModels,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (loadingModels) CircularProgressIndicator(Modifier.width(18.dp), strokeWidth = 2.dp)
                else Text("Verifica la chiave e scegli il modello")
            }
            modelError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }

        Section(Icons.Rounded.Flag, "Obiettivi giornalieri") {
            GoalField("Calorie", "kcal", kcal) { kcal = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GoalField("Proteine", "g", prot, Modifier.weight(1f)) { prot = it }
                GoalField("Carboidrati", "g", carb, Modifier.weight(1f)) { carb = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GoalField("Grassi", "g", fat, Modifier.weight(1f)) { fat = it }
                GoalField("Fibre", "g", fib, Modifier.weight(1f)) { fib = it }
            }
        }

        Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Salva impostazioni") }

        Section(Icons.Rounded.CloudUpload, "Backup") {
            Text(
                "Il backup contiene tutti i pasti e le foto. Nella finestra di salvataggio puoi scegliere " +
                    "Google Drive o OneDrive (se le app sono installate sul telefono).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ActionRow(Icons.Rounded.CloudUpload, "Salva backup completo (.zip)") {
                exportZip.launch("MeFood-backup-${LocalDate.now()}.zip")
            }
            HorizontalDivider()
            ActionRow(Icons.Rounded.Restore, "Ripristina da un backup") { confirmRestore = true }
            HorizontalDivider()
            ActionRow(Icons.Rounded.TableChart, "Esporta in CSV (Excel, Fogli)") {
                exportCsv.launch("MeFood-${LocalDate.now()}.csv")
            }
        }

        Text(
            "MeFood 0.1.1 · le stime dell'AI sono indicative",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }

    models?.let { list ->
        AlertDialog(
            onDismissRequest = { models = null },
            title = { Text("Chiave valida: scegli il modello") },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    if (list.isEmpty()) Text("Nessun modello disponibile per questa chiave.")
                    list.forEach { name ->
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (name == model) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { model = name; models = null }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { models = null }) { Text("Chiudi") } },
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Ripristinare un backup?") },
            text = { Text("Tutti i pasti attuali verranno sostituiti con quelli del backup.") },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; importZip.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                    Text("Scegli il file")
                }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun Section(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun GoalField(label: String, unit: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(5)) },
        label = { Text(label) },
        suffix = { Text(unit) },
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = MaterialTheme.shapes.small,
    )
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
