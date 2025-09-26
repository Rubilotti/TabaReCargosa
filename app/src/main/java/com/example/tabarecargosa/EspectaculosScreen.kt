package com.example.tabarecargosa

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Main screen Composable
@Composable
fun EspectaculosScreen(
    onSelect: (String) -> Unit
) {
    val espectaculosPropios = listOf(
        Espectaculo("Zombies", R.drawable.zombies, "El show que te hará reír hasta morir."),
        Espectaculo("Los olvidados", R.drawable.losolvidados, "Una sátira social sobre los que nadie ve.")
    )

    val espectaculosExtras = listOf(
        Espectaculo("Los Monstruos", R.drawable.los_monstruos),
        Espectaculo("Los Faros", R.drawable.faros)
    )

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                "Espectáculos propios",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp)
            )
        }
        items(espectaculosPropios) { espectaculo ->
            EspectaculoCard(espectaculo = espectaculo, onSelect = onSelect)
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Espectáculos extras",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp)
            )
        }
        items(espectaculosExtras) { espectaculo ->
            EspectaculoCard(espectaculo = espectaculo, onSelect = onSelect)
        }
    }
}