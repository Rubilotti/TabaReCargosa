package com.example.tabarecargosa

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.util.Log
import coil.compose.AsyncImage
import com.google.common.reflect.TypeToken
import com.google.gson.Gson
import androidx.compose.material.icons.filled.Edit // Nuevo Import

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    noticias: List<String> = listOf(
        "Ensayo general este viernes 20hs",
        "Próxima actuación: Festival Murguero - 15 de Octubre",
        "Nuevo arreglo musical disponible para 'Los olvidados'",
        "Se abren inscripciones para nuevos integrantes",
        "Taller de percusión el sábado en el galpón",
        "Preparando el show de fin de año",
        "Sorteo de canasta murguera, ¡participa!",
        "Nueva canción 'El Murguero' disponible",
        "Show a beneficio el 25 de noviembre",
        "Práctica semanal, ¡no faltes!"
    ),
    onAgregarNoticia: (String) -> Unit = {}
) {
    var nuevaNoticia by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val backgroundColor = MaterialTheme.colorScheme.background

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                nuevaNoticia = "Nueva noticia ingresada"
                onAgregarNoticia(nuevaNoticia)
            }) {
                Icon(Icons.Default.Add, contentDescription = "Agregar noticia")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        // Use a Box to stack the background and the content on top
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Layer 1: The background image, fixed at the top
            Image(
                painter = painterResource(id = R.drawable.cargosa),
                contentDescription = "Fondo de la pantalla principal",
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter), // Align to the top of the Box
                contentScale = ContentScale.FillWidth // Your preferred content scale
            )

            // Layer 2: The scrollable news content
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                backgroundColor
                            ),
                            startY = 0f,
                            endY = 700f
                        )
                    ),
                contentPadding = PaddingValues(top = 250.dp) // ✨ The magic happens here!
            ) {
                // The header of the news section, now a scrollable item
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(color = backgroundColor)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(color = backgroundColor)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically // ✨ Alinea los elementos verticalmente al centro
                        ) {
                            Text(
                                "TabaReCargosa",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Image(
                                painter = painterResource(id = R.drawable.logocargosa),
                                contentDescription = "Logo de la murga TabaReCargosa",
                                modifier = Modifier
                                    .height(50.dp) // Ajusta la altura a tu gusto
                                    .fillMaxWidth()
                                    .weight(1f), // ✨ Permite que la imagen ocupe el espacio restante
                                contentScale = ContentScale.Fit
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Últimas noticias",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // The list of news cards that will scroll
                items(noticias) { noticia ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        elevation = CardDefaults.cardElevation(6.dp)
                    ) {
                        Text(
                            noticia,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun HistoriaScreen() {
    Column(Modifier.padding(16.dp)) {
        Text("Historia de la murga", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text("Aquí puedes contar cómo nació la murga, años, estilo, logros, etc.")
    }
}
// Reemplaza tu función IntegrantesScreen actual con esta:

@Composable
fun IntegrantesScreen() {
    val context = LocalContext.current

    // 1. Cargar datos persistentes o usar la lista inicial
    var integrantes by remember {
        mutableStateOf(cargarIntegrantes(context) ?: getIntegrantesDeLaMurga())
    }

    // 2. Guardar al salir de la pantalla
    DisposableEffect(Unit) {
        onDispose {
            guardarIntegrantes(context, integrantes)
        }
    }

    // Estado temporal para saber qué DNI está esperando una foto
    var integranteDNIwaitingForPhoto by remember { mutableStateOf<String?>(null) }

    // Lanzador de actividad para seleccionar la imagen
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && integranteDNIwaitingForPhoto != null) {

            // 🚨 CORRECCIÓN 1: El objeto Uri tiene la propiedad 'scheme'
            if (uri.scheme == "content") {
                val takeFlags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            }

            // 🚨 CORRECCIÓN 2: Guardamos la URI como String en el modelo.
            // Para actualizar el modelo Inmutable, usamos copy().
            integrantes = integrantes.map { integrante ->
                if (integrante.dni == integranteDNIwaitingForPhoto) {
                    // Usamos uri.toString() para obtener el String de la URI
                    integrante.copy(fotoUriString = uri.toString())
                } else {
                    integrante
                }
            }
        }
        integranteDNIwaitingForPhoto = null
    }

    // Callback para iniciar la selección de foto
    val onAgregarFotoClick: (String) -> Unit = { dni ->
        integranteDNIwaitingForPhoto = dni
        imagePickerLauncher.launch("image/*") // Inicia el selector de imágenes
    }

    // ... (El resto del Column y LazyColumn sin cambios) ...
    Column(Modifier.fillMaxSize()) {
        Text(
            "👥 Padrón de Integrantes",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        Divider()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp)
        ) {
            items(integrantes, key = { it.dni }) { integrante ->
                CarnetIntegrantes(
                    integrante = integrante,
                    onAgregarFotoClick = onAgregarFotoClick
                )
            }
        }
    }
}







enum class Comision(val label: String) {
    DIRECCION("Dirección"),
    MUSICAL("Comisión Musical"),
    VESTUARIO("Comisión Vestuario"),
    FINANZAS("Comisión Finanzas"),
    UTILERIA("Comisión Utilería"),
    LETRAS("Comisión Letras"),
    COMUNICACION("Comisión Comunicación"),
    GENERAL("General") // Para roles sin comisión específica (ej. Cuerda)
}
// Usa esta clase para guardar los datos en el archivo
data class IntegranteSerializable(
    val nombreCompleto: String,
    val dni: String,
    val fechaNacimiento: String,
    val rolPrincipal: String,
    val esVozLider: Boolean = false,
    val cuerdas: List<String> = emptyList(),
    val comisiones: List<Comision> = emptyList(),
    // Guarda la Uri como String
    val fotoUriString: String? = null
)
// Define esta lista de datos iniciales en el mismo archivo donde defines IntegrantesScreen
fun getIntegrantesDeLaMurga(): List<IntegranteSerializable> {
    return listOf(
        IntegranteSerializable(
            nombreCompleto = "Ruben Ricardo Rivalotti",
            dni = "32.425.015",
            fechaNacimiento = "30/05/86",
            rolPrincipal = "Director General",
            esVozLider = true,
            cuerdas = listOf("Primo Alto", "Sobreprimo"),
            comisiones = listOf(Comision.DIRECCION, Comision.MUSICAL, Comision.FINANZAS)
        ),
        IntegranteSerializable(
            nombreCompleto = "Ezequiel Najot",
            dni = "35.897.700",
            fechaNacimiento = "30/12/92",
            rolPrincipal = "Cantante y Arreglador",
            cuerdas = listOf("Primo", "Bajo"),
            comisiones = listOf(Comision.MUSICAL, Comision.LETRAS)
        ),
        IntegranteSerializable(
            nombreCompleto = "Rodolfo Hector Cabrera",
            dni = "12.063.351",
            fechaNacimiento = "21/02/58",
            rolPrincipal = "Percusionista (Bombo)",
            cuerdas = listOf(),
            comisiones = listOf(Comision.UTILERIA)
        ),
        IntegranteSerializable(
            nombreCompleto = "Estefania Najot",
            dni = "32.932.273",
            fechaNacimiento = "21/07/87",
            rolPrincipal = "Cuerda de Bajos",
            cuerdas = listOf("Bajo"),
            comisiones = listOf(Comision.VESTUARIO)
        ),
        IntegranteSerializable(
            nombreCompleto = "Mariana Guevara",
            dni = "29.319.944",
            fechaNacimiento = "16/02/82",
            rolPrincipal = "Cantante (Segundo)",
            cuerdas = listOf("Segundo"),
            comisiones = listOf(Comision.COMUNICACION)
        ),
        IntegranteSerializable(
            nombreCompleto = "Juan Matin Rosso",
            dni = "35.774.488",
            fechaNacimiento = "14/01/91",
            rolPrincipal = "Sobreprimo",
            cuerdas = listOf("Sobreprimo"),
            comisiones = listOf(Comision.GENERAL)
        ),
        IntegranteSerializable(
            nombreCompleto = "Maximiliano Najot",
            dni = "33.924.575",
            fechaNacimiento = "08/01/89",
            rolPrincipal = "Primo",
            cuerdas = listOf("Primo"),
            comisiones = listOf(Comision.GENERAL)
        ),
        // ... (Agrega el resto de los integrantes siguiendo este patrón)
        IntegranteSerializable(nombreCompleto = "Walter Alejandro Rios", dni = "17.933.210", fechaNacimiento = "06/01/66", rolPrincipal = "Cantante (Bajo)", cuerdas = listOf("Bajo"), comisiones = listOf(Comision.UTILERIA)),
        IntegranteSerializable(nombreCompleto = "Juan Ignacio Roche", dni = "28.020.326", fechaNacimiento = "07/07/80", rolPrincipal = "Primo Alto", cuerdas = listOf("Primo Alto"), comisiones = listOf(Comision.MUSICAL)),
        IntegranteSerializable(nombreCompleto = "Joaquin Gallinal Cassarotti", dni = "39.550.740", fechaNacimiento = "16/05/96", rolPrincipal = "Sobreprimo", cuerdas = listOf("Sobreprimo"), comisiones = listOf(Comision.COMUNICACION)),
        IntegranteSerializable(nombreCompleto = "Fermin Gomez Sorochar", dni = "41.050.989", fechaNacimiento = "10/09/98", rolPrincipal = "Segundo", cuerdas = listOf("Segundo"), comisiones = listOf(Comision.LETRAS)),
        IntegranteSerializable(nombreCompleto = "Julio ignacio Federico Angelieri", dni = "37.237.499", fechaNacimiento = "01/07/92", rolPrincipal = "Primo", cuerdas = listOf("Primo"), comisiones = listOf(Comision.GENERAL)),
        IntegranteSerializable(nombreCompleto = "Simón Mario Angelieri", dni = "33.788.979", fechaNacimiento = "17/05/88", rolPrincipal = "Bajo", cuerdas = listOf("Bajo"), comisiones = listOf(Comision.GENERAL)),
        IntegranteSerializable(nombreCompleto = "Raul Fernando Calvar", dni = "14.825.688", fechaNacimiento = "25/10/61", rolPrincipal = "Percusionista (Redoblante)", cuerdas = listOf(), comisiones = listOf(Comision.UTILERIA)),
        IntegranteSerializable(nombreCompleto = "Casal Federico Nicolas", dni = "38.824.289", fechaNacimiento = "12/06/95", rolPrincipal = "Sobreprimo Alto", cuerdas = listOf("Sobreprimo Alto"), comisiones = listOf(Comision.GENERAL)),
        IntegranteSerializable(nombreCompleto = "Lourdes Laura Heredia", dni = "37.344.085", fechaNacimiento = "09/04/94", rolPrincipal = "Segundo", cuerdas = listOf("Segundo"), comisiones = listOf(Comision.VESTUARIO)),
        IntegranteSerializable(nombreCompleto = "Maria Noel Cabrera", dni = "26.937.874", fechaNacimiento = "28/12/78", rolPrincipal = "Primo", cuerdas = listOf("Primo"), comisiones = listOf(Comision.VESTUARIO)),
        IntegranteSerializable(nombreCompleto = "Pablo Luis Ardiles", dni = "31.227.313", fechaNacimiento = "19/12/83", rolPrincipal = "Bajo", cuerdas = listOf("Bajo"), comisiones = listOf(Comision.FINANZAS)),
        IntegranteSerializable(nombreCompleto = "De la Canal Gisela", dni = "33.425.052", fechaNacimiento = "13/06/86", rolPrincipal = "Primo Alto", cuerdas = listOf("Primo Alto"), comisiones = listOf(Comision.LETRAS))
    )
}

// 🚨 CarnetIntegrantes modificado para reubicar el botón de cambio 🚨
@Composable
fun CarnetIntegrantes(
    integrante: IntegranteSerializable,
    onAgregarFotoClick: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
        ),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {

            // --- 1. Espacio de la Imagen (SOLO muestra la imagen o un placeholder) ---
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                if (integrante.fotoUriString != null) {
                    // Si hay foto, la mostramos
                    AsyncImage(
                        model = Uri.parse(integrante.fotoUriString),
                        contentDescription = "Foto de perfil de ${integrante.nombreCompleto}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Si no hay foto, mostramos un ícono de persona (placeholder)
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "No hay foto de perfil",
                        modifier = Modifier.size(70.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            // --- 2. Contenido del Carnet (Texto y BOTÓN DE ACCIÓN) ---
            Column(modifier = Modifier.weight(1f)) {

                // Título y Rol
                Text(
                    integrante.nombreCompleto.uppercase(),
                    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onPrimaryContainer),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    "Rol: ${integrante.rolPrincipal}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.primary)
                )

                // 🚨 NUEVO: Botón para añadir/cambiar foto, ubicado aquí 🚨
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onAgregarFotoClick(integrante.dni) },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (integrante.fotoUriString != null) Icons.Default.Edit else Icons.Default.Add,
                            contentDescription = if (integrante.fotoUriString != null) "Cambiar Foto" else "Añadir Foto",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (integrante.fotoUriString != null) "Cambiar Foto" else "Añadir Foto")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp)) // Espacio después del botón

                Divider(Modifier.padding(vertical = 8.dp))

                // Datos Personales
                FilaDato("DNI", integrante.dni)
                FilaDato("Nacimiento", integrante.fechaNacimiento)

                // Cuerdas
                if (integrante.cuerdas.isNotEmpty()) {
                    FilaDato("Cuerdas", integrante.cuerdas.joinToString(", "))
                }

                // Comisiones
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Comisiones: ${integrante.comisiones.joinToString { it.label }}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )

                // Etiqueta de voz líder si aplica
                if (integrante.esVozLider) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "¡Voz Líder del Bloque!",
                        style = MaterialTheme.typography.labelMedium.copy(color = Color.Red, fontStyle = FontStyle.Italic)
                    )
                }
            }
        }
    }
}
@Composable
fun FilaDato(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Light))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

// Nombre del archivo donde se guardarán los datos
private const val FILENAME = "integrantes.json"

fun guardarIntegrantes(context: Context, integrantes: List<IntegranteSerializable>) {
    val gson = Gson()

    // 1. Mapear a la versión Serializable
    val serializableList = integrantes.map { integrante ->
        IntegranteSerializable(
            nombreCompleto = integrante.nombreCompleto,
            dni = integrante.dni,
            fechaNacimiento = integrante.fechaNacimiento,
            rolPrincipal = integrante.rolPrincipal,
            esVozLider = integrante.esVozLider,
            cuerdas = integrante.cuerdas,
            comisiones = integrante.comisiones,
            fotoUriString = integrante.fotoUriString?.toString() // Convertir Uri a String
        )
    }

    val json = gson.toJson(integrantes) // Usa directamente la lista que recibes
    try {
        context.openFileOutput(FILENAME, Context.MODE_PRIVATE).use {
            it.write(json.toByteArray())
        }
    } catch (e: Exception) {
        Log.e("Guardar", "Error al guardar integrantes", e)
    }
}

fun cargarIntegrantes(context: Context): List<IntegranteSerializable>? {
    val gson = Gson()
    return try {
        val json = context.openFileInput(FILENAME).bufferedReader().use { it.readText() }

        // Cargar el tipo Serializable
        val type = object : TypeToken<List<IntegranteSerializable>>() {}.type
        val loadedSerializable: List<IntegranteSerializable> = gson.fromJson(json, type)

        // Reconstruir la lista de Integrante
        // Reconstruir la lista de IntegranteSerializable
        loadedSerializable.map { serial ->
            // 🚨 CORRECCIÓN: No es necesario remapear todo.
            // Usaremos el objeto original 'serial' y solo operamos sobre la URI si existe.
            val uri = serial.fotoUriString?.let { Uri.parse(it) }

            // 🚨 CORRECCIÓN: Usar el objeto Uri temporal para verificar el esquema.
            if (uri != null && uri.scheme == "content") {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri, // Usar el objeto Uri, no el String
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    Log.w("Carga", "No se pudo renovar el permiso para la Uri: $uri")
                }
            }
            // Devolvemos el objeto serializable tal cual, ya que los permisos se manejaron
            // y la URI está guardada como String.
            serial
        }
    } catch (e: Exception) {
        // Si el archivo no existe o hay un error de parseo, retorna null para usar la lista por defecto
        null
    }
}