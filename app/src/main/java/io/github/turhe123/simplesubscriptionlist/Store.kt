package io.github.turhe123.simplesubscriptionlist

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "subscriptions")

/** Saved state: the subscriptions and the display currency symbol. */
class Store(private val context: Context) {
    private val subsKey = stringPreferencesKey("subs")
    private val symbolKey = stringPreferencesKey("symbol")

    val subs: Flow<List<Subscription>> =
        context.dataStore.data.map { SubLogic.decode(it[subsKey].orEmpty()) }
    val symbol: Flow<String> =
        context.dataStore.data.map { SubLogic.cleanSymbol(it[symbolKey].orEmpty()) }

    suspend fun saveSubs(list: List<Subscription>) {
        context.dataStore.edit { it[subsKey] = SubLogic.encode(list) }
    }

    suspend fun saveSymbol(symbol: String) {
        context.dataStore.edit { it[symbolKey] = symbol }
    }
}
