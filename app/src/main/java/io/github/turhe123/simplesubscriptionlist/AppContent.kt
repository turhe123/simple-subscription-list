package io.github.turhe123.simplesubscriptionlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.launch

private const val LIST = 0
private const val FORM = 1
private const val SETTINGS = 2

@Composable
fun AppContent(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    val store = remember { Store(appContext) }
    val scope = rememberCoroutineScope()
    val subsState = store.subs.collectAsState(initial = null)
    val symbolState = store.symbol.collectAsState(initial = "$")
    val subs = subsState.value ?: return
    val symbol = symbolState.value
    var screen by rememberSaveable { mutableStateOf(LIST) }
    var editingId by rememberSaveable { mutableLongStateOf(-1L) }
    val today = remember { LocalDate.now().toEpochDay() }

    fun save(list: List<Subscription>) {
        scope.launch { store.saveSubs(list) }
    }

    when (screen) {
        FORM -> {
            BackHandler { screen = LIST }
            val existing = subs.firstOrNull { it.id == editingId }
            SubscriptionForm(
                modifier = modifier,
                existing = existing,
                today = today,
                onSave = { name, cents, period, day ->
                    val updated = if (existing != null) {
                        subs.map { if (it.id == existing.id) it.copy(name = name, priceCents = cents, period = period, nextDay = day) else it }
                    } else {
                        val id = (subs.maxOfOrNull { it.id } ?: 0L) + 1
                        subs + Subscription(id, name, cents, period, day)
                    }
                    save(updated)
                    screen = LIST
                },
                onDelete = {
                    save(subs.filter { it.id != editingId })
                    screen = LIST
                },
                onCancel = { screen = LIST },
            )
        }
        SETTINGS -> {
            BackHandler { screen = LIST }
            SettingsScreen(
                modifier = modifier,
                symbol = symbol,
                onSymbol = { scope.launch { store.saveSymbol(it.take(4)) } },
                onDone = { screen = LIST },
            )
        }
        else -> SubscriptionListScreen(
            modifier = modifier,
            subs = subs,
            symbol = symbol,
            today = today,
            onAdd = { editingId = -1L; screen = FORM },
            onEdit = { editingId = it; screen = FORM },
            onSettings = { screen = SETTINGS },
        )
    }
}

@Composable
private fun SubscriptionListScreen(
    modifier: Modifier,
    subs: List<Subscription>,
    symbol: String,
    today: Long,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onSettings: () -> Unit,
) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TotalLine("Monthly total", SubLogic.formatMoney(SubLogic.monthlyTotal(subs), symbol))
                TotalLine("Yearly total", SubLogic.formatMoney(SubLogic.yearlyTotal(subs), symbol))
            }
        }
        if (subs.isEmpty()) {
            Text(
                "No subscriptions yet. Tap Add Subscription to list your first one.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SubLogic.sortedByNext(subs, today), key = { it.id }) { sub ->
                    SubscriptionRow(sub, symbol, today) { onEdit(sub.id) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onSettings) { Text("Settings") }
            Button(onClick = onAdd, Modifier.weight(1f)) { Text("Add Subscription") }
        }
    }
}

@Composable
private fun TotalLine(label: String, amount: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(amount, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun SubscriptionRow(sub: Subscription, symbol: String, today: Long, onClick: () -> Unit) {
    val next = SubLogic.rollForward(sub.nextDay, sub.period, today)
    Card(onClick = onClick, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(sub.name, style = MaterialTheme.typography.titleMedium)
            Text("${SubLogic.formatCents(sub.priceCents, symbol)} per ${sub.period.unit}", style = MaterialTheme.typography.bodyLarge)
            Text(SubLogic.renewsText(next, today), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
