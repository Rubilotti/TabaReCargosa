package com.example.tabarecargosa


data class LetraData(
    val estrofas: List<String>,
    // Mapa que asocia cada cuerda (voz) a su audio
    val audios: Map<String, Int> // Ejemplo: "Bajo" -> R.raw.bajo_audio
)
