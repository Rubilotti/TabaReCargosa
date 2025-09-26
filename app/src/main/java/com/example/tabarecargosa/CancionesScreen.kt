package com.example.tabarecargosa

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CancionesScreen(
    espectaculo: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit // ✨ Solution: Add the 'onBack' parameter
) {
    val canciones = cancionesPorEspectaculo[espectaculo] ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Espectáculo: $espectaculo") },
                navigationIcon = {
                    IconButton(onClick = onBack) { // ✨ Solution: Use the 'onBack' lambda
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            items(canciones) { cancion ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onSelect(cancion) },
                    elevation = CardDefaults.cardElevation(4.dp)
                ) {
                    Text(
                        cancion,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

