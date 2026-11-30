package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.printerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "printer_preferences"
)

data class SavedPrinterInfo(
    val name: String,
    val address: String
)

class PrinterPreferences(private val context: Context) {
    private val keyLastPrinterName = stringPreferencesKey("last_printer_name")
    private val keyLastPrinterAddress = stringPreferencesKey("last_printer_address")

    val lastSavedPrinter: Flow<SavedPrinterInfo?> = context.printerDataStore.data.map { prefs ->
        val address = prefs[keyLastPrinterAddress]
        val name = prefs[keyLastPrinterName]
        if (!address.isNullOrBlank()) {
            SavedPrinterInfo(name = name ?: "Pencetak Termal", address = address)
        } else {
            null
        }
    }

    suspend fun saveLastPrinter(name: String, address: String) {
        context.printerDataStore.edit { prefs ->
            prefs[keyLastPrinterName] = name
            prefs[keyLastPrinterAddress] = address
        }
    }

    suspend fun clearLastPrinter() {
        context.printerDataStore.edit { prefs ->
            prefs.remove(keyLastPrinterName)
            prefs.remove(keyLastPrinterAddress)
        }
    }
}
