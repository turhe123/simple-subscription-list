package io.github.turhe123.simplesubscriptionlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionForm(
    modifier: Modifier,
    existing: Subscription?,
    today: Long,
    onSave: (String, Long, Period, Long) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var price by rememberSaveable {
        mutableStateOf(existing?.let { SubLogic.formatCents(it.priceCents, "") }.orEmpty())
    }
    var period by rememberSaveable { mutableStateOf(existing?.period ?: Period.MONTHLY) }
    var day by rememberSaveable {
        mutableLongStateOf(existing?.let { SubLogic.rollForward(it.nextDay, it.period, today) } ?: today)
    }
    var tried by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val cleanName = SubLogic.cleanName(name)
    val cents = SubLogic.parsePrice(price)

    Column(modifier.imePadding().padding(16.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (existing == null) "New subscription" else "Edit subscription", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Name") },
                singleLine = true,
                isError = tried && cleanName == null,
                supportingText = { if (tried && cleanName == null) Text("Enter a name of 1 to 40 characters") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = price,
                onValueChange = { price = it.take(12) },
                label = { Text("Price") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = tried && cents == null,
                supportingText = { if (tried && cents == null) Text("Enter a valid price") },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("How often you are billed", style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.values().forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            OutlinedButton(onClick = { showPicker = true }) { Text("Next Billing Date") }
            Text(
                "Next billing: " + LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (existing != null) {
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel, Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    tried = true
                    if (cleanName != null && cents != null) onSave(cleanName, cents, period, day)
                },
                Modifier.weight(1f),
            ) { Text("Save") }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { day = Math.floorDiv(it, 86_400_000L) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Close") } },
        ) { DatePicker(state = state) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text("Delete this subscription?") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("No") } },
        )
    }
}

@Composable
fun SettingsScreen(modifier: Modifier, symbol: String, onSymbol: (String) -> Unit, onDone: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(symbol) }
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(4); onSymbol(text) },
            label = { Text("Currency symbol") },
            singleLine = true,
            supportingText = { Text("Shown next to amounts. It does not convert prices. Empty means $.") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = onDone) { Text("Done") }
    }
}
