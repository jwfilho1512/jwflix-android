package com.jwflix.mobile.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferências do aparelho, iguais para qualquer conta. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val mutableTheme = MutableStateFlow(prefs.getString("theme", null) ?: "azul")
    private val mutableAdult = MutableStateFlow(prefs.getBoolean("adult", false))

    val theme: StateFlow<String> = mutableTheme.asStateFlow()
    val showAdult: StateFlow<Boolean> = mutableAdult.asStateFlow()

    fun setTheme(id: String) {
        mutableTheme.value = id
        prefs.edit { putString("theme", id) }
    }

    fun setShowAdult(show: Boolean) {
        mutableAdult.value = show
        prefs.edit { putBoolean("adult", show) }
    }
}
