package com.example.tabarecargosa
import android.content.Context
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import androidx.compose.ui.graphics.toArgb

// --- Modelos de Datos para Persistencia ---

// Data class para un estilo guardado (usado en SharedPreferences)
data class EstiloGuardado(
    val nombre: String,
    val fontSizeLetra: Float,
    val colorLetraHex: String, // Usamos Hex para guardar el Color
    val fontSizeAcordes: Float,
    val colorAcordesHex: String
)

// --- Constantes y Helpers ---

const val PREFS_NAME = "EstilosMurgaPrefs"
const val KEY_ACTIVE_STYLE = "active_style"
const val KEY_PRESETS = "style_presets"

// Helper: Convierte Color de Compose a String Hex (Ej: #000000)
fun Color.toHexString(): String = String.format("#%08X", this.toArgb()).substring(2)

// Helper: Convierte String Hex a Color de Compose
fun String.toColor(): Color = Color(android.graphics.Color.parseColor(this))

private fun getSharedPreferences(context: Context) =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

// --- Persistencia del Estilo Activo ---

fun guardarEstilos(context: Context, estilo: EstiloGuardado) {
    try {
        val gson = Gson()
        val json = gson.toJson(estilo)
        context.openFileOutput("active_style.json", Context.MODE_PRIVATE).use {
            it.write(json.toByteArray())
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun cargarEstilos(context: Context): EstiloGuardado? {
    return try {
        val file = File(context.filesDir, "active_style.json")
        if (!file.exists()) return null
        val json = file.readText()
        val gson = Gson()
        gson.fromJson(json, EstiloGuardado::class.java)
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
// --- Persistencia de Presets (Lista) ---

fun guardarPresets(context: Context, presets: List<EstiloGuardado>) {
    try {
        val gson = Gson()
        val json = gson.toJson(presets)
        context.openFileOutput("style_presets.json", Context.MODE_PRIVATE).use {
            it.write(json.toByteArray())
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
fun cargarPresets(context: Context): List<EstiloGuardado> {
    return try {
        val file = File(context.filesDir, "style_presets.json")
        if (!file.exists()) return emptyList()
        val json = file.readText()
        val gson = Gson()
        val listType = object : TypeToken<List<EstiloGuardado>>() {}.type
        gson.fromJson(json, listType)
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }
}
