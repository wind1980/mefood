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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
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
import androidx.compose.material3.FilledTonalButton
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
import it.edoardo.mefood.ai.PlanValues
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: MainViewModel, contentPadding: PaddingValues, onOpenLibrary: () -> Unit) {
    val saved by vm.settings.collectAsStateWithLifecycle()
    var apiKey by remember(saved) { mutableStateOf(saved.apiKey) }
    var model by remember(saved) { mutableStateOf(saved.model) }
    var kcal by remember(saved) { mutableStateOf(saved.goalKcal.toString()) }
    var prot by remember(saved) { mutableStateOf(saved.goalProtein.toString()) }
    var carb by remember(saved) { mutableStateOf(saved.goalCarbs.toString()) }
    var fat by remember(saved) { mutableStateOf(saved.goalFat.toString()) }
    var fib by remember(saved) { mutableStateOf(saved.goalFiber.toString()) }
    var pB by remember(saved) { mutableStateOf(saved.pctBreakfast.toString()) }
    var pL by remember(saved) { mutableStateOf(saved.pctLunch.toString()) }
    var pS by remember(saved) { mutableStateOf(saved.pctSnack.toString()) }
    var pD by remember(saved) { mutableStateOf(saved.pctDinner.toString()) }
    var freeWeek by remember(saved) { mutableStateOf(saved.freeMealsPerWeek.toString()) }
    var planLoading by remember { mutableStateOf(false) }
    var planError by remember { mutableStateOf<String?>(null) }
    var planResult by remember { mutableStateOf<PlanValues?>(null) }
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
    val pickPlan = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            planLoading = true
            planError = null
            scope.launch {
                try {
                    planResult = vm.analyzePlan(uri)
                } catch (e: Exception) {
                    planError = e.message ?: "Analisi non riuscita"
                }
                planLoading = false
            }
        }
    }

    fun current() = saved.copy(
        apiKey = apiKey,
        model = model,
        goalKcal = kcal.toIntOrNull() ?: saved.goalKcal,
        goalProtein = prot.toIntOrNull() ?: saved.goalProtein,
        goalCarbs = carb.toIntOrNull() ?: saved.goalCarbs,
        goalFat = fat.toIntOrNull() ?: saved.goalFat,
        goalFiber = fib.toIntOrNull() ?: saved.goalFiber,
        pctBreakfast = pB.toIntOrNull() ?: saved.pctBreakfast,
        pctLunch = pL.toIntOrNull() ?: saved.pctLunch,
        pctSnack = pS.toIntOrNull() ?: saved.pctSnack,
        pctDinner = pD.toIntOrNull() ?: saved.pctDinner,
        freeMealsPerWeek = freeWeek.toIntOrNull() ?: saved.freeMealsPerWeek,
    )

    fun save() {
        vm.saveSettings(
            current(),
        )
    }

    Column(
        Modifier
            .statusBarsPadding()
            .imePadding()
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
            FilledTonalButton(
                onClick = { pickPlan.launch(arrayOf("application/pdf", "image/*")) },
                enabled = !planLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (planLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Leggo il piano…")
                } else {
                    Icon(Icons.Rounded.Description, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ricava dal piano alimentare (PDF o foto)")
                }
            }
            planError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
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

        Section(Icons.Rounded.PieChart, "Ripartizione per pasto") {
            Text(
                "Quota degli obiettivi giornalieri per ogni pasto. Gli inserimenti dello stesso tipo si sommano " +
                    "(es. tutti gli spuntini della giornata).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val dayKcal = kcal.toIntOrNull() ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PctField("Colazione", pB, dayKcal, Modifier.weight(1f)) { pB = it }
                PctField("Pranzo", pL, dayKcal, Modifier.weight(1f)) { pL = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PctField("Spuntini", pS, dayKcal, Modifier.weight(1f)) { pS = it }
                PctField("Cena", pD, dayKcal, Modifier.weight(1f)) { pD = it }
            }
            val sum = listOf(pB, pL, pS, pD).sumOf { it.toIntOrNull() ?: 0 }
            Text(
                if (sum == 100) "Totale 100% ✓" else "Totale $sum%: deve essere 100%",
                style = MaterialTheme.typography.labelLarge,
                color = if (sum == 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            GoalField("Pasti liberi concessi a settimana", "", freeWeek) { freeWeek = it.take(1) }
            Text(
                "Le calorie dei pasti liberi restano registrate, ma il saldo è calcolato al netto di questi pasti.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Salva impostazioni") }

        Section(Icons.Rounded.Inventory2, "Archivio alimenti") {
            val nFoods by vm.libraryFoods.collectAsStateWithLifecycle()
            val nMeals by vm.libraryMeals.collectAsStateWithLifecycle()
            Text(
                "${nFoods.size} alimenti e ${nMeals.size} pasti preferiti. Si riempie da solo con i pasti salvati.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ActionRow(Icons.Rounded.Inventory2, "Apri e gestisci l'archivio", onOpenLibrary)
        }

        Section(Icons.Rounded.CloudUpload, "Backup") {
            Text(
                "Il backup contiene pasti, foto, archivio alimenti, pasti preferiti. Nella finestra di salvataggio puoi scegliere " +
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
            "MeFood 0.3.1 · le stime dell'AI sono indicative",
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

    planResult?.let { plan ->
        PlanReviewDialog(
            plan = plan,
            onDismiss = { planResult = null },
            onConfirm = { v ->
                planResult = null
                vm.saveSettings(
                    current().copy(
                        goalKcal = v.kcal, goalProtein = v.protein, goalCarbs = v.carbs,
                        goalFat = v.fat, goalFiber = v.fiber,
                        pctBreakfast = v.pctBreakfast, pctLunch = v.pctLunch,
                        pctSnack = v.pctSnack, pctDinner = v.pctDinner,
                        freeMealsPerWeek = v.freeMealsPerWeek,
                    ),
                )
            },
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
        modifier = modifier.keepVisibleWhenFocused(),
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

@Composable
private fun PctField(label: String, value: String, dayKcal: Int, modifier: Modifier, onChange: (String) -> Unit) {
    val pct = value.toIntOrNull() ?: 0
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(3)) },
        label = { Text(label) },
        suffix = { Text("%") },
        supportingText = { Text("≈ ${dayKcal * pct / 100} kcal") },
        singleLine = true,
        modifier = modifier.keepVisibleWhenFocused(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = MaterialTheme.shapes.small,
    )
}

/** I valori letti dal piano si controllano e correggono qui: niente viene salvato senza conferma. */
@Composable
private fun PlanReviewDialog(plan: PlanValues, onDismiss: () -> Unit, onConfirm: (PlanValues) -> Unit) {
    var kcal by remember { mutableStateOf(plan.kcal.toString()) }
    var prot by remember { mutableStateOf(plan.protein.toString()) }
    var carb by remember { mutableStateOf(plan.carbs.toString()) }
    var fat by remember { mutableStateOf(plan.fat.toString()) }
    var fib by remember { mutableStateOf(plan.fiber.toString()) }
    var pB by remember { mutableStateOf(plan.pctBreakfast.toString()) }
    var pL by remember { mutableStateOf(plan.pctLunch.toString()) }
    var pS by remember { mutableStateOf(plan.pctSnack.toString()) }
    var pD by remember { mutableStateOf(plan.pctDinner.toString()) }
    var free by remember { mutableStateOf(plan.freeMealsPerWeek.toString()) }
    val sum = listOf(pB, pL, pS, pD).sumOf { it.toIntOrNull() ?: 0 }
    val valid = (kcal.toIntOrNull() ?: 0) > 0 && sum == 100

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Controlla i valori del piano") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (plan.notes.isNotBlank()) {
                    Text(plan.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Stime dell'AI: verificale e correggile prima di salvare.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                GoalField("Calorie", "kcal", kcal) { kcal = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalField("Proteine", "g", prot, Modifier.weight(1f)) { prot = it }
                    GoalField("Carbo", "g", carb, Modifier.weight(1f)) { carb = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalField("Grassi", "g", fat, Modifier.weight(1f)) { fat = it }
                    GoalField("Fibre", "g", fib, Modifier.weight(1f)) { fib = it }
                }
                Text("Ripartizione per pasto", style = MaterialTheme.typography.labelLarge)
                val k = kcal.toIntOrNull() ?: 0
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PctField("Colazione", pB, k, Modifier.weight(1f)) { pB = it }
                    PctField("Pranzo", pL, k, Modifier.weight(1f)) { pL = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PctField("Spuntini", pS, k, Modifier.weight(1f)) { pS = it }
                    PctField("Cena", pD, k, Modifier.weight(1f)) { pD = it }
                }
                Text(
                    if (sum == 100) "Totale 100% ✓" else "Totale $sum%: deve essere 100%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sum == 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                GoalField("Pasti liberi a settimana", "", free) { free = it.take(1) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    fun n(v: String) = v.toIntOrNull() ?: 0
                    onConfirm(
                        plan.copy(
                            kcal = n(kcal), protein = n(prot), carbs = n(carb), fat = n(fat), fiber = n(fib),
                            pctBreakfast = n(pB), pctLunch = n(pL), pctSnack = n(pS), pctDinner = n(pD),
                            freeMealsPerWeek = n(free),
                        ),
                    )
                },
            ) { Text("Conferma e salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
