package com.example.tabarecargosa

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate // <--- ¡AÑADE ESTA IMPORTACIÓN!
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import android.Manifest
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.IntOffset
import kotlin.collections.forEach
import kotlin.math.roundToInt
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay



data class AcordeMusicalSerializable(
    val notaBase: String,
    val esMenor: Boolean,
    val tensiones: List<String>,
    val bajo: String?,
    val lineIndex: Int,
    val charIndex: Int
)

// 👇 NUEVO: clase para guardar estilos aplicados
data class EstiloTexto(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val color: String = "#000000",
    val fontSize: Int = 16
)

// Serializable de canción completo
data class CancionConAudiosSerializable(
    val titulo: String,
    val letra: String,
    val fragmentos: List<FragmentoAudioSerializable>,
    val acordes: List<AcordeMusicalSerializable> = emptyList()
)
fun guardarCancion(context: Context, cancion: CancionConAudios) {
    val gson = Gson()

    val fragmentosSerializables = cancion.fragmentos.map { frag ->
        FragmentoAudioSerializable(
            startIndex = frag.startIndex,
            endIndex = frag.endIndex,
            audiosPorCuerda = frag.audiosPorCuerda.mapValues { it.value.toString() }
        )
    }

    val acordesSerializables = cancion.acordes.map { acorde ->
        AcordeMusicalSerializable(
            notaBase = acorde.notaBase,
            esMenor = acorde.esMenor,
            tensiones = acorde.tensiones,
            bajo = acorde.bajo,
            lineIndex = acorde.lineIndex,
            charIndex = acorde.charIndex
        )
    }

    val cancionSerializada = CancionConAudiosSerializable(
        titulo = cancion.titulo,
        letra = cancion.letra,
        fragmentos = fragmentosSerializables,
        acordes = acordesSerializables
    )

    val json = gson.toJson(cancionSerializada)
    // Usamos context.openFileOutput
    context.openFileOutput("${cancion.titulo}.json", Context.MODE_PRIVATE).use {
        it.write(json.toByteArray())
    }
}

data class CancionConAudios(
    val titulo: String,
    val letra: String,
    val fragmentos: MutableList<FragmentoAudio> = mutableListOf(),
    val acordes: MutableList<AcordeMusical> = mutableListOf(), // 👈 ahora usamos AcordeMusical
    val estilos: MutableList<EstiloTexto> = mutableListOf() // 👈 NUEVO: estilos guardados

)
data class AcordeMusical(
    val notaBase: String,
    val esMenor: Boolean = false,
    val tensiones: List<String> = emptyList(),
    val bajo: String? = null,
    val lineIndex: Int,               // línea de la letra
    var charIndex: Int                // posición dentro de la línea
) {
    val nombre: String
        get() {
            val base = notaBase + if (esMenor) "m" else ""
            val tensionesStr = if (tensiones.isEmpty()) "" else "(${tensiones.joinToString(",")})"
            val bajoStr = if (bajo != null) "/$bajo" else ""
            return base + tensionesStr + bajoStr
        }
}
// Enum para manejar el estado de los submenús activos
enum class StyleSubmenuType {
    NONE,
    SIZE,
    SCROLL,
    COLOR,
    BACKGROUND,
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetraEdicionView(
    cancion: CancionConAudios,
    onUpdateCancion: (CancionConAudios) -> Unit,
    // ✨ NUEVO CALLBACK: Permite al Composable padre cambiar el modo de vista
    onSwitchToVista: () -> Unit
) {
    val context = LocalContext.current

    var editingCancion by remember(cancion) {
        mutableStateOf(cancion.copy())
    }
    // ####################################################################
    // ## ESTADOS DE PANTALLA
    // ####################################################################

    // --- Audio Fragments (Fragmentación y Grabación) ---
    var seleccionInicioIndex by remember { mutableStateOf<Int?>(null) }
    var seleccionFinIndex by remember { mutableStateOf<Int?>(null) }
    var fragmentoSeleccionado by remember { mutableStateOf<FragmentoAudio?>(null) }
    var showSelector by remember { mutableStateOf<Pair<FragmentoAudio, Cuerda>?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var audioRecorder by remember { mutableStateOf<AudioRecorder?>(null) }
    var targetFragAndCuerda by remember { mutableStateOf<Pair<FragmentoAudio, Cuerda>?>(null) }

    // --- Acordes (Modal Sheet y Posición) ---
    var modoAcordes by remember { mutableStateOf(false) }
    var acordeSeleccionadoIndex by remember { mutableStateOf<Int?>(null) }
    var selectedLineIndex by remember { mutableStateOf<Int?>(null) }
    var showAcordeSheet by remember { mutableStateOf(false) }



    // 💡 IMPORTANTE: Ahora el callback de actualización usa el estado local 'editingCancion'
    val notifyUpdate = {
        // Notificamos al padre usando una copia del objeto editado
        onUpdateCancion(editingCancion.copy())

        // Guardamos el objeto editado
        guardarCancion(context, editingCancion)

    }

    // --- Lanzadores de Actividades y Permisos ---

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            targetFragAndCuerda?.let { (frag, cuerda) ->
                frag.audiosPorCuerda[cuerda] = uri
                notifyUpdate()
            }
        }
        showSelector = null
        targetFragAndCuerda = null
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            targetFragAndCuerda?.let {
                audioRecorder = AudioRecorder(context)
                audioRecorder?.startRecording()
                isRecording = true
            }
        } else {
            showSelector = null
            targetFragAndCuerda = null
        }
    }

    // --- Funciones de Flujo (Llamadas a Lanzadores) ---

    val startSelectFileFlow: () -> Unit = { audioPickerLauncher.launch("audio/*") }

    val startRecordFlow: () -> Unit = {
        when (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)) {
            PackageManager.PERMISSION_GRANTED -> {
                targetFragAndCuerda?.let {
                    audioRecorder = AudioRecorder(context)
                    audioRecorder?.startRecording()
                    isRecording = true
                }
            }
            else -> recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // ####################################################################
    // ## ANNOTATED STRING (Marcado Visual)
    // ####################################################################

    val annotated = buildAnnotatedString {
        append(editingCancion.letra) // Usar editingCancion

        // --- 1. Marcado de selección temporal (Amarillo/Cian) ---
        if (seleccionInicioIndex != null) {
            val start = seleccionInicioIndex!!
            val end = seleccionFinIndex ?: start
            val finalEnd = if (seleccionFinIndex == null) expandirAWordBounds(cancion.letra, start).second else end
            val selectionColor = if (seleccionFinIndex == null) Color.Yellow else Color.Cyan

            addStyle(
                style = SpanStyle(
                    background = selectionColor.copy(alpha = 0.5f),
                    color = Color.Black
                ),
                start = start,
                end = finalEnd
            )
        }

        // --- 2. Marcado de fragmentos permanentes ---
        cancion.fragmentos.forEachIndexed { index, frag ->
            val color = frag.audiosPorCuerda.keys.firstOrNull()?.color ?: Color(0xFFB3E5FC)
            addStyle(
                style = SpanStyle(
                    background = color.copy(alpha = 0.4f),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                start = frag.startIndex,
                end = frag.endIndex
            )
            addStringAnnotation("FRAGMENTO", index.toString(), frag.startIndex, frag.endIndex)
        }
        // aplicar estilos guardados
        cancion.estilos.forEach { estilo ->
            addStyle(
                style = SpanStyle(
                    fontWeight = if (estilo.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (estilo.italic) FontStyle.Italic else FontStyle.Normal,
                    color = Color(android.graphics.Color.parseColor(estilo.color)),
                    fontSize = estilo.fontSize.sp
                ),
                start = estilo.start,
                end = estilo.end
            )
        }
    }

    // ####################################################################
    // ## ESTRUCTURA DE LA PANTALLA (UI)
    // ####################################################################

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {

        // --- 1. Toggle Modo Acordes ---
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Modo Acordes", fontWeight = FontWeight.Bold)
            Switch(
                checked = modoAcordes,
                onCheckedChange = { modoAcordes = it }
            )
        }


        // --- 2. Render de la Letra y Acordes (Por Línea) ---
        Column {
            val lineas = cancion.letra.split("\n")
            lineas.forEachIndexed { lineaIndex, textoLinea ->
                val acordesEnLinea = cancion.acordes.filter { it.lineIndex == lineaIndex }
                val density = LocalDensity.current

                // 1. Prepara el AnnotatedString local con estilos de FRAGMENTOS (Amarillo/Cian/Permanentes)
                val annotatedLinea = buildAnnotatedString {
                    append(textoLinea)

                    val inicioGlobalLinea = lineas.take(lineaIndex).sumOf { it.length + 1 }
                    val finGlobalLinea = inicioGlobalLinea + textoLinea.length

                    // Lógica de Marcado Temporal (Amarillo/Cian)
                    if (seleccionInicioIndex != null) {
                        val startGlobal = seleccionInicioIndex!!
                        // Usamos el rango completo de la selección para el marcado temporal
                        val endGlobal = seleccionFinIndex ?: expandirAWordBounds(cancion.letra, startGlobal).second

                        // Calculamos la INTERSECCIÓN del marcado TEMPORAL con la LÍNEA actual
                        val interseccionStart = maxOf(startGlobal, inicioGlobalLinea)
                        val interseccionEnd = minOf(endGlobal, finGlobalLinea)

                        if (interseccionStart < interseccionEnd) {
                            val startLocal = interseccionStart - inicioGlobalLinea
                            val endLocal = interseccionEnd - inicioGlobalLinea
                            val selectionColor = if (seleccionFinIndex == null) Color.Yellow else Color.Cyan

                            addStyle(
                                style = SpanStyle(
                                    background = selectionColor.copy(alpha = 0.5f),
                                    color = Color.Black
                                ),
                                start = startLocal,
                                end = endLocal
                            )
                        }
                    }

                    // Lógica de Marcado Permanente (Colores de Fragmento)
                    cancion.fragmentos.forEach { frag ->
                        val fragStart = frag.startIndex
                        val fragEnd = frag.endIndex

                        // Calculamos la INTERSECCIÓN del fragmento PERMANENTE con la LÍNEA actual
                        val interseccionStart = maxOf(fragStart, inicioGlobalLinea)
                        val interseccionEnd = minOf(fragEnd, finGlobalLinea)

                        if (interseccionStart < interseccionEnd) {
                            val startLocal = interseccionStart - inicioGlobalLinea
                            val endLocal = interseccionEnd - inicioGlobalLinea

                            val color = frag.audiosPorCuerda.keys.firstOrNull()?.color ?: Color(0xFFB3E5FC)

                            addStyle(
                                style = SpanStyle(
                                    background = color.copy(alpha = 0.4f),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                start = startLocal,
                                end = endLocal
                            )
                        }
                    }
                }

                // 2. Columna de Renderizado para la línea actual (contiene Acordes y Letra)
                Column {
                    // Renderiza los Acordes (Arrastrables y Editables)
                    if (acordesEnLinea.isNotEmpty()) {
                        Row {
                            acordesEnLinea.forEach { acorde ->
                                var offsetX by remember { mutableStateOf(with(density) { (acorde.charIndex * 8).dp.toPx() }) }

                                Text(
                                    text = acorde.nombre,
                                    fontSize = 14.sp,
                                    color = Color.Red,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .offset { IntOffset(offsetX.roundToInt(), 0) }
                                        .background(Color.Yellow, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp)
                                        .pointerInput(Unit) {
                                            detectHorizontalDragGestures { change, dragAmount ->
                                                change.consume()
                                                offsetX += dragAmount
                                            }
                                        }
                                        .clickable {
                                            cancion.acordes.remove(acorde) // Clic simple para eliminar
                                            notifyUpdate()
                                        }
                                )

                                LaunchedEffect(offsetX) {
                                    val approxIndex = (offsetX / with(density) { 8.dp.toPx() }).roundToInt().coerceIn(0, textoLinea.length)
                                    acorde.charIndex = approxIndex
                                    notifyUpdate() // Guarda la nueva posición
                                }

                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }

                    // Renderiza la Línea de Letra (ClickableText) con estilos de fragmento
                    ClickableText(
                        text = annotatedLinea, // <-- USAMOS EL ANNOTATED CON ESTILOS
                        style = TextStyle(
                            fontSize = 19.sp,
                            lineHeight = 28.sp,
                            color = Color.DarkGray,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 0.5.sp
                        ),
                        onClick = { offset ->
                            val estiloNuevo = EstiloTexto(
                                start = offset,
                                end = (offset + 5).coerceAtMost(textoLinea.length), // ejemplo
                                bold = true
                            )
                            cancion.estilos.add(estiloNuevo)
                            // Calcula el offset global en toda la letra
                            val globalOffset = lineas.take(lineaIndex).sumOf { it.length + 1 } + offset

                            if (modoAcordes) {
                                // MODO ACORDES: Abre el selector en la posición pulsada
                                acordeSeleccionadoIndex = offset // offset local de la línea
                                selectedLineIndex = lineaIndex
                                showAcordeSheet = true
                            } else  {
                                // MODO FRAGMENTOS: Lógica de selección/creación de fragmentos
                                // NOTE: Aquí debes usar el 'annotated' global (línea 201) para buscar StringAnnotations.
                                // Si 'annotated' global no tiene annotations, puedes usar otra forma de detectar el fragmento.
                                val match = annotated.getStringAnnotations("FRAGMENTO", globalOffset, globalOffset)

                                if (match.isNotEmpty()) {
                                    // 1. Clic en fragmento existente: Abrir diálogo de edición
                                    val index = match.first().item.toInt()
                                    fragmentoSeleccionado = cancion.fragmentos[index]
                                    seleccionInicioIndex = null
                                    seleccionFinIndex = null
                                } else {
                                    // 2. Clic en palabra: Iniciar/Completar selección de fragmento
                                    val (rangoStart, rangoEnd) = expandirAWordBounds(cancion.letra, globalOffset)
                                    if (seleccionInicioIndex == null) {
                                        // Primer Toque: Marca en Amarillo
                                        seleccionInicioIndex = rangoStart
                                        seleccionFinIndex = null
                                    } else {
                                        // Segundo Toque: Marca en Cian y crea fragmento
                                        seleccionFinIndex = rangoEnd // Marca en Cian (dispara recomposición)

                                        val startFragmento = minOf(seleccionInicioIndex!!, rangoStart)
                                        val endFragmento = maxOf(seleccionInicioIndex!!, rangoEnd)

                                        seleccionInicioIndex = null
                                        seleccionFinIndex = null // Restablecer para eliminar el marcado temporal

                                        val nuevoFragmento = FragmentoAudio(startFragmento, endFragmento)
                                        cancion.fragmentos.add(nuevoFragmento)
                                        fragmentoSeleccionado = nuevoFragmento
                                        notifyUpdate()
                                    }
                                }
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }

        // ####################################################################
        // ## DIÁLOGOS Y HOJAS MODALES (UI Overlay)
        // ####################################################################

        // --- 3. Modal Sheet (Gestor de Acordes) ---
        if (showAcordeSheet && acordeSeleccionadoIndex != null) {
            // Se mantiene todo el contenido de Gestor de Acordes (Buttons, Chips, Lógica)
            ModalBottomSheet(onDismissRequest = { showAcordeSheet = false }) {
                // ... (Tu código completo de ModalBottomSheet aquí: Notas, Mayor/Menor, Tensiones, Bajo, Botón Agregar) ...

                val notas = listOf("C", "D", "E", "F", "G", "A", "B")
                val tensionesDisponibles = listOf("7", "9", "11", "13")

                var notaSeleccionada by remember { mutableStateOf("C") }
                var esMenor by remember { mutableStateOf(false) }
                var tensionesSeleccionadas by remember { mutableStateOf(setOf<String>()) }
                var bajoSeleccionado by remember { mutableStateOf<String?>(null) }

                Column(Modifier.padding(16.dp)) {
                    Text("Selecciona un acorde", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))

                    Text("Nota base")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        notas.forEach { nota ->
                            FilterChip(
                                selected = notaSeleccionada == nota,
                                onClick = { notaSeleccionada = nota },
                                label = { Text(nota) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row {
                        FilterChip(selected = !esMenor, onClick = { esMenor = false }, label = { Text("Mayor") })
                        Spacer(Modifier.width(8.dp))
                        FilterChip(selected = esMenor, onClick = { esMenor = true }, label = { Text("Menor") })
                    }

                    Spacer(Modifier.height(12.dp))

                    Text("Tensiones")
                    FlowRow {
                        tensionesDisponibles.forEach { t ->
                            FilterChip(
                                selected = t in tensionesSeleccionadas,
                                onClick = {
                                    tensionesSeleccionadas = if (t in tensionesSeleccionadas) tensionesSeleccionadas - t else tensionesSeleccionadas + t
                                },
                                label = { Text(t) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Text("Bajo (opcional)")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        notas.forEach { nota ->
                            FilterChip(
                                selected = bajoSeleccionado == nota,
                                onClick = { bajoSeleccionado = if (bajoSeleccionado == nota) null else nota },
                                label = { Text(nota) }
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = {
                            val acorde = AcordeMusical(
                                notaBase = notaSeleccionada,
                                esMenor = esMenor,
                                tensiones = tensionesSeleccionadas.toList(),
                                bajo = bajoSeleccionado,
                                lineIndex = selectedLineIndex!!,
                                charIndex = acordeSeleccionadoIndex!!
                            )
                            editingCancion.acordes.add(acorde)
                            notifyUpdate()
                            showAcordeSheet = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Agregar acorde")
                    }
                }

            }
        }

        // --- 4. Diálogo de Edición de Fragmentos (Audio) ---
        fragmentoSeleccionado?.let { frag ->
            Dialog(onDismissRequest = {
                if (frag.audiosPorCuerda.isEmpty()) {
                    cancion.fragmentos.remove(frag)
                    fragmentoSeleccionado = null
                } else {
                    fragmentoSeleccionado = null
                }
            }) {
                Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 4.dp) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Fragmento seleccionado", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))

                        Cuerda.values().forEach { cuerda ->
                            val uri = frag.audiosPorCuerda[cuerda]
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cuerda.label, color = cuerda.color)
                                if (uri == null) {
                                    // Caso: Audio no agregado
                                    Button(onClick = {
                                        targetFragAndCuerda = frag to cuerda
                                        showSelector = frag to cuerda
                                    }) {
                                        Text("Agregar audio")
                                    }
                                } else {
                                    // Caso: Audio agregado (Mostrar Play/Eliminar)
                                    Row {
                                        IconButton(onClick = { PlaybackManager.playAudio(uri) }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                                        }
                                        IconButton(onClick = {
                                            frag.audiosPorCuerda.remove(cuerda)
                                            notifyUpdate()
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                fragmentoSeleccionado = null
                                if (frag.audiosPorCuerda.isEmpty()) {
                                    cancion.fragmentos.remove(frag)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                        ) {
                            Text("Cerrar fragmento", color = Color.White)
                        }
                    }
                }
            }
        }

        // --- 5. Diálogo Selector de Archivo/Grabación ---
        if (showSelector != null) {
            val (frag, cuerda) = showSelector!!
            if (isRecording) {
                // Mostrar UI de Grabación activa
                RecordAudioUI(
                    onStopRecording = {
                        val recordedUri = audioRecorder?.stopRecording()
                        if (recordedUri != null) {
                            try {
                                context.contentResolver.takePersistableUriPermission(recordedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            } catch (e: SecurityException) { /* Ignorar si falla */ }

                            frag.audiosPorCuerda[cuerda] = recordedUri
                            notifyUpdate()
                        }
                        isRecording = false
                        showSelector = null
                        targetFragAndCuerda = null
                    },
                    onCancel = {
                        audioRecorder?.stopRecording()
                        isRecording = false
                        showSelector = null
                        targetFragAndCuerda = null
                    }
                )
            } else {
                // Mostrar selector de opciones (Grabar o Archivo)
                SelectorAudio(
                    onRecordRequest = startRecordFlow,
                    onSelectFileRequest = startSelectFileFlow,
                    onDismiss = { showSelector = null; targetFragAndCuerda = null }
                )
            }
        }
    }
}

@Composable
fun RecordAudioUI(onStopRecording: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🔴 Grabando Audio...", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(onClick = onStopRecording, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) {
                        Text("Detener y Guardar")
                    }
                    OutlinedButton(onClick = onCancel) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}
// ---- SELECTOR DE AUDIO (Simplified) ----
@Composable
fun SelectorAudio(
    onRecordRequest: () -> Unit,
    onSelectFileRequest: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("Agregar audio", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))

                Button(onClick = onSelectFileRequest) {
                    Text("Seleccionar desde dispositivo")
                }

                Spacer(Modifier.height(8.dp))

                Button(onClick = onRecordRequest) {
                    Text("Grabar audio")
                }
            }
        }
    }
}
// ---- REPRODUCCIÓN ----
@Composable
fun LetraReproduccionView(cancion: CancionConAudios) {
    var fragmentoSeleccionado by remember { mutableStateOf<FragmentoAudio?>(null) }
    var context = LocalContext.current
    val annotated = buildAnnotatedString {
        append(cancion.letra)
        cancion.fragmentos.forEachIndexed { index, frag ->
            val color = frag.audiosPorCuerda.keys.firstOrNull()?.color ?: Color(0xFF1976D2)
            addStyle(
                style = SpanStyle(
                    background = color.copy(alpha = 0.4f),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                start = frag.startIndex,
                end = frag.endIndex
            )
            addStringAnnotation("FRAGMENTO", index.toString(), frag.startIndex, frag.endIndex)
        }
    }

    Box(modifier = Modifier
        .fillMaxSize()
        .padding(8.dp)) {
        ClickableText(
            text = annotated,
            style = TextStyle(fontSize = 18.sp, lineHeight = 24.sp),
            onClick = { offset ->
                val match = annotated.getStringAnnotations("FRAGMENTO", offset, offset)
                if (match.isNotEmpty()) {
                    val index = match.first().item.toInt()
                    fragmentoSeleccionado = cancion.fragmentos[index]
                }
            }
        )

        fragmentoSeleccionado?.let { frag ->
            Dialog(onDismissRequest = { fragmentoSeleccionado = null }) {
                Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 6.dp) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Reproducir fragmento", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))

                        // ... en LetraReproduccionView
                        frag.audiosPorCuerda.forEach { (cuerda, uri) ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cuerda.label, color = cuerda.color)
                                Row(verticalAlignment = Alignment.CenterVertically) {

                                    // Botón PLAY para la cuerda individual
                                    IconButton(onClick = {
                                        // Detenemos primero la reproducción actual (si la hay) y luego reproducimos el nuevo audio
                                        PlaybackManager.stopAudio()
                                        PlaybackManager.playAudio(uri)
                                    }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                                    }

                                    // Botón STOP para la cuerda individual (o simplemente Detener todo)
                                    IconButton(onClick = {
                                        PlaybackManager.stopAudio() // Detener la reproducción actual
                                    }) {
                                        Icon(
                                            painter = painterResource(R.drawable.baseline_stop_24),
                                            contentDescription = "Stop"
                                        )                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        if (frag.audiosPorCuerda.isNotEmpty()) {
                            Button(onClick = {
                                // 🚨 CORRECCIÓN: USAR MULTIPLAYBACKMANAGER PARA SIMULTANEIDAD
                                PlaybackManager.MultiPlaybackManager.playMultipleAudios(
                                    context = context, // <--- Usar el contexto obtenido
                                    audioUris = frag.audiosPorCuerda.values
                                )
                            }) {
                                Text("Reproducir todas las cuerdas")
                            }
                        }

                        // Además, agreguemos un botón global para detener toda la reproducción del fragmento.
                        if (frag.audiosPorCuerda.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                // Detener ambos, el PlaybackManager simple y el MultiPlaybackManager
                                PlaybackManager.stopAudio()
                                PlaybackManager.MultiPlaybackManager.stopAll() // <--- ¡Importante!
                            }) {
                                Text("Detener reproducción")
                            }
                        }

                    }
                }
            }
        }
    }
}



data class FragmentoAudioSerializable(
    var startIndex: Int,
    var endIndex: Int,
    val audiosPorCuerda: Map<Cuerda, String> // Los Uri's se guardan como String
)
data class FragmentoAudio(
    var startIndex: Int,
    var endIndex: Int,
    val audiosPorCuerda: MutableMap<Cuerda, Uri> = mutableMapOf()
)


enum class Cuerda(val label: String, val color: Color) {
    BAJO("Bajo", Color(0xFF4CAF50)),
    SEGUNDO("Segundo", Color(0xFF2196F3)),
    PRIMO("Primo", Color(0xFFFF9800)),
    PRIMO_ALTO("Primo Alto", Color(0xFFE91E63)),
    SOBREPRIMO("Sobreprimo", Color(0xFF9C27B0)),
    SOBREPRIMO_ALTO("Sobreprimo Alto", Color(0xFFFFEB3B))
}
fun cargarCancion(context: Context, titulo: String): CancionConAudios? {
    val file = File(context.filesDir, "$titulo.json")
    if (!file.exists()) {
        return null // No hay archivo guardado
    }

    return try {
        val json = file.readText()
        val gson = Gson()
        val type = object : TypeToken<CancionConAudiosSerializable>() {}.type
        val serializable = gson.fromJson<CancionConAudiosSerializable>(json, type)

        // Convertir AcordeMusicalSerializable a AcordeMusical
        val acordes = serializable.acordes.map { a ->
            AcordeMusical(
                notaBase = a.notaBase,
                esMenor = a.esMenor,
                tensiones = a.tensiones,
                bajo = a.bajo,
                lineIndex = a.lineIndex,
                charIndex = a.charIndex
            )
        }.toMutableList()

        val fragmentos = serializable.fragmentos.map { f ->
            val audiosSeguros = mutableMapOf<Cuerda, Uri>()
            f.audiosPorCuerda.forEach { (cuerda, uriString) ->
                try {
                    // 💡 Asegúrate de manejar fallos al parsear la URI del audio
                    audiosSeguros[cuerda] = Uri.parse(uriString)
                } catch (e: Exception) {
                    // Si falla, el audio se omite para evitar el crash.
                    println("Error al cargar URI $uriString: ${e.message}")
                }
            }
            FragmentoAudio(
                startIndex = f.startIndex,
                endIndex = f.endIndex,
                audiosPorCuerda = audiosSeguros
            )
        }.toMutableList()


        CancionConAudios(
            titulo = serializable.titulo,
            letra = serializable.letra,
            fragmentos = fragmentos,
            acordes = acordes
        )

    } catch (e: Exception) {
        // Manejar errores de lectura o deserialización
        e.printStackTrace()
        null
    }
}
fun expandirAWordBounds(texto: String, offset: Int): Pair<Int, Int> {
    if (texto.isEmpty()) return 0 to 0
    var start = offset
    var end = offset

    while (start > 0 && !texto[start - 1].isWhitespace()) start--
    // end se detiene *en* el primer carácter de espacio o el final del texto
    while (end < texto.length && !texto[end].isWhitespace()) end++
    // Retornamos el índice de inicio y el índice de fin (exclusivo)
    return start to end
}

// ---- LETRA SCREEN ----
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetraScreen(
    espectaculo: String,
    cancion: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope() // 👈 1. OBTENER EL COROUTINESCOPE DE LA PANTALLA

    // ... (Estados de modo y cancionConAudios) ...
    var modoActual by remember { mutableStateOf("EDICION") }
    var showEstiloSheet by remember { mutableStateOf(false) }

    var isCancionLoading by remember { mutableStateOf(true) }


    var fontSizeLetra by remember { mutableStateOf(19f) }
    var colorLetra by remember { mutableStateOf(Color.DarkGray) }
    var fontSizeAcordes by remember { mutableStateOf(14f) }
    var colorAcordes by remember { mutableStateOf(Color.Red) }

// ✨ NUEVO ESTADO: Presets de estilos
    var stylePresets by remember { mutableStateOf(mutableListOf<EstiloGuardado>()) }
    // ✨ NUEVO ESTADO: Presets de estilos

    // 2. Estado de Carga (Opcional: para mostrar un spinner)


    val cancionConAudios = remember {
        mutableStateOf(CancionConAudios(
            titulo = cancion,
            letra = getLetraPorTitulo(cancion).trimIndent()
        ))
    }

    val updateCancion: (CancionConAudios) -> Unit = { nuevaCancion ->
        cancionConAudios.value = nuevaCancion
        guardarCancion(context, nuevaCancion)

    }

    // Carga inicial de estilos y presets en background
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val savedStyle = cargarEstilos(context)
                val loadedPresets = cargarPresets(context)
                withContext(Dispatchers.Main) {
                    if (savedStyle != null) {
                        fontSizeLetra = savedStyle.fontSizeLetra
                        colorLetra = savedStyle.colorLetraHex.toColor()
                        fontSizeAcordes = savedStyle.fontSizeAcordes
                        colorAcordes = savedStyle.colorAcordesHex.toColor()
                    }
                    stylePresets = loadedPresets as MutableList<EstiloGuardado>
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    // ✨ GESTIÓN DE CARGA ASÍNCRONA AL CAMBIAR DE CANCIÓN
    LaunchedEffect(cancion) {
        isCancionLoading = true
        val loadedCancion = cargarCancion(context, cancion)

        val finalCancion = loadedCancion ?: CancionConAudios(
            titulo = cancion,
            letra = getLetraPorTitulo(cancion).trimIndent()
        )

        cancionConAudios.value = finalCancion
        isCancionLoading = false
    }


    DisposableEffect(cancion) {
        // Cargar canción cuando cambia (si tienes función cargarCancion)
        onDispose { /* nada especial aquí */ }
    }

    DisposableEffect(Unit) {
        PlaybackManager.stopAudio()
        onDispose {
            // ELIMINAR O COMENTAR: guardarCancion(context, cancionConAudios.value)
            // Ya se guarda persistentemente en el callback 'updateCancion'.
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${cancionConAudios.value.titulo} (${modoActual})") }, // Muestra el modo actual
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver al menú")
                    }
                },
                actions = {
                    // ✨ 2. Botón de Modo VISTA (Ajuste de estilos)
                    IconButton(onClick = {
                        modoActual = "VISTA"
                        showEstiloSheet = true // Muestra la hoja modal de estilos
                    }) {
                        Icon(Icons.Default.Build, contentDescription = "Ajustar Estilos")
                    }

                    // ✨ 3. Botón de Modo EDICION / REPRODUCCION
                    IconButton(onClick = {
                        PlaybackManager.MultiPlaybackManager.stopAll()
                        PlaybackManager.stopAudio()

                        modoActual = when (modoActual) {
                            "EDICION" -> "REPRODUCCION"
                            "REPRODUCCION" -> "EDICION"
                            else -> "EDICION"
                        }
                    }) {
                        val icon = if (modoActual == "EDICION") Icons.Default.PlayArrow else Icons.Default.Edit
                        Icon(icon, contentDescription = "Cambiar modo")
                    }

                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {

            val cancionActual = cancionConAudios.value
            // En LetraScreen
            val cancionCargada = remember(cancionActual.titulo) {
                cargarCancion(context, cancionActual.titulo) ?: cancionActual
            }
            if (isCancionLoading) {
                // Muestra un indicador de carga si la I/O es lenta
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                when (modoActual) {
                    "EDICION" -> {
                        LetraEdicionView(
                            // 💡 ¡Usamos directamente el estado cargado/actualizado!
                            cancion = cancionConAudios.value,
                            onUpdateCancion = updateCancion,
                            onSwitchToVista = {
                                modoActual = "VISTA"
                                showEstiloSheet = true
                            }
                        )
                    }

                    "REPRODUCCION" -> {
                        LetraReproduccionView(cancionConAudios.value)
                    }

                    "VISTA" -> {
                        LetraVistaView(
                            cancion = cancionConAudios.value,
                            fontSizeLetra = fontSizeLetra,
                            colorLetra = colorLetra,
                            fontSizeAcordes = fontSizeAcordes,
                            colorAcordes = colorAcordes
                        )
                    }
                }
            }
        }
    }

    // ✨ 5. HOJA MODAL DE ESTILOS (Overlay)
    if (showEstiloSheet) {
        EstiloSheet(
            title = "Ajuste de Estilos de Lectura",
            onDismiss = { showEstiloSheet = false },
            fontSizeLetra = fontSizeLetra,
            onFontSizeLetraChange = { fontSizeLetra = it },
            colorLetra = colorLetra,
            onColorLetraChange = { colorLetra = it },
            fontSizeAcordes = fontSizeAcordes,
            onFontSizeAcordesChange = { fontSizeAcordes = it },
            colorAcordes = colorAcordes,
            onColorAcordesChange = { colorAcordes = it },

            // ✨ NUEVOS CALLBACKS DE PRESETS
            stylePresets = stylePresets,
            onApplyPreset = { preset ->
                fontSizeLetra = preset.fontSizeLetra
                colorLetra = preset.colorLetraHex.toColor()
                fontSizeAcordes = preset.fontSizeAcordes
                colorAcordes = preset.colorAcordesHex.toColor()
            },
            onSavePreset = { name ->
                val newPreset = EstiloGuardado(
                    nombre = name,
                    fontSizeLetra = fontSizeLetra,
                    colorLetraHex = colorLetra.toHexString(),
                    fontSizeAcordes = fontSizeAcordes,
                    colorAcordesHex = colorAcordes.toHexString()
                )
                val newPresets = stylePresets.toMutableList().apply { add(newPreset) }
                // Guardar en background
                scope.launch(Dispatchers.IO) { guardarPresets(context, newPresets) }
                stylePresets = newPresets
            },
            onDeletePreset = { preset ->
                val newPresets = stylePresets.toMutableList().apply { remove(preset) }
                scope.launch(Dispatchers.IO) { guardarPresets(context, newPresets) }
                stylePresets = newPresets
            },
            onSaveActiveStyle = { style ->
                // Guardar el estilo activo (persistente)
                scope.launch(Dispatchers.IO) {
                    guardarEstilos(context, style)
                }
            }

        )
    }
}
@Composable
fun LetraVistaView(
    cancion: CancionConAudios,
    fontSizeLetra: Float,
    colorLetra: Color,
    fontSizeAcordes: Float,
    colorAcordes: Color
) {
    val lineas = cancion.letra.split("\n")
    val density = LocalDensity.current

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(8.dp)
    ) {
        lineas.forEachIndexed { lineaIndex, textoLinea ->
            val acordesEnLinea = cancion.acordes.filter { it.lineIndex == lineaIndex }

            // 1. Renderiza los Acordes (NO arrastrables, solo posición estática)
            if (acordesEnLinea.isNotEmpty()) {
                Row {
                    acordesEnLinea.forEach { acorde ->
                        // Calculamos la posición horizontal
                        val offsetX = with(density) { (acorde.charIndex * 8).dp.toPx() }

                        Text(
                            text = acorde.nombre,
                            fontSize = fontSizeAcordes.sp,
                            color = colorAcordes, // Usamos el color de estilo
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .offset { IntOffset(offsetX.roundToInt(), 0) }
                                .padding(horizontal = 4.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }

            // 2. Renderiza la Línea de Letra
            Text(
                text = textoLinea,
                style = TextStyle(
                    fontSize = fontSizeLetra.sp, // Usamos el tamaño de estilo
                    lineHeight = 28.sp,
                    color = colorLetra,         // Usamos el color de estilo
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.5.sp
                )
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}



data class ColorStyle(val name: String, val color: Color)
val coloresDisponibles = listOf(
    ColorStyle("Negro", Color.Black),
    ColorStyle("Gris Oscuro", Color.DarkGray),
    ColorStyle("Blanco", Color.White),
    ColorStyle("Rojo", Color.Red),
    ColorStyle("Azul", Color(0xFF00B0FF))
)

// NOTA: EstiloGuardado y las funciones de persistencia (guardarEstilos, cargarPresets, etc.)
// deben estar definidas en un archivo auxiliar y sus importaciones deben resolverse.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstiloSheet(
    title: String,
    onDismiss: () -> Unit,
    // Estados de la Letra
    fontSizeLetra: Float,
    onFontSizeLetraChange: (Float) -> Unit,
    colorLetra: Color,
    onColorLetraChange: (Color) -> Unit,
    // Estados de los Acordes
    fontSizeAcordes: Float,
    onFontSizeAcordesChange: (Float) -> Unit,
    colorAcordes: Color,
    onColorAcordesChange: (Color) -> Unit,

    // ✨ NUEVOS PARÁMETROS PARA PRESETS
    stylePresets: List<EstiloGuardado>,
    onApplyPreset: (EstiloGuardado) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (EstiloGuardado) -> Unit,
    onSaveActiveStyle: (EstiloGuardado) -> Unit // Recibe el EstiloGuardado actual

) {
    // ESTADOS LOCALES para el diálogo de guardar
    var showSaveDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(16.dp))

            // --- Ajustes de Letra ---
            Text("Estilo de la Letra", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            // 1. Tamaño de Letra
            Text("Tamaño Letra: ${"%.1f".format(fontSizeLetra)}sp")
            Slider(
                value = fontSizeLetra,
                onValueChange = onFontSizeLetraChange,
                valueRange = 12f..30f,
                steps = 17 // 18 valores posibles (12.0 a 30.0)
            )

            // 2. Color de Letra
            Text("Color Letra", Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                coloresDisponibles.forEach { colorStyle ->
                    FilterChip(
                        selected = colorStyle.color == colorLetra,
                        onClick = { onColorLetraChange(colorStyle.color) },
                        label = { Text(colorStyle.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colorStyle.color.copy(alpha = 0.2f),
                            labelColor = if (colorStyle.color == Color.White) Color.Black else colorStyle.color,
                            selectedContainerColor = colorStyle.color,
                            selectedLabelColor = if (colorStyle.color == Color.White) Color.Black else Color.White
                        )
                    )
                }
            }

            Divider(Modifier.padding(vertical = 16.dp))

            // --- Ajustes de Acordes ---
            Text("Estilo de los Acordes", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            // 3. Tamaño de Acordes
            Text("Tamaño Acordes: ${"%.1f".format(fontSizeAcordes)}sp")
            Slider(
                value = fontSizeAcordes,
                onValueChange = onFontSizeAcordesChange,
                valueRange = 10f..24f,
                steps = 13
            )

            // 4. Color de Acordes
            Text("Color Acordes", Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                coloresDisponibles.forEach { colorStyle ->
                    FilterChip(
                        selected = colorStyle.color == colorAcordes,
                        onClick = { onColorAcordesChange(colorStyle.color) },
                        label = { Text(colorStyle.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colorStyle.color.copy(alpha = 0.2f),
                            labelColor = if (colorStyle.color == Color.White) Color.Black else colorStyle.color,
                            selectedContainerColor = colorStyle.color,
                            selectedLabelColor = if (colorStyle.color == Color.White) Color.Black else Color.White
                        )
                    )
                }
            }

            // -------------------------------------------------------------
            // --- Sección de Estilos Guardados (Presets) ---
            // -------------------------------------------------------------

            Divider(Modifier.padding(vertical = 16.dp))

            Text("Estilos Guardados (Accesos Rápidos)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            // Botón para Guardar el estilo actual
            Button(
                onClick = { showSaveDialog = true },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar Estilo Actual")
            }

            Spacer(Modifier.height(16.dp))

            // Lista de Presets Guardados
            if (stylePresets.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    stylePresets.forEach { preset ->
                        ElevatedAssistChip(
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.nombre) },
                            leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeletePreset(preset) },
                                    modifier = Modifier.size(16.dp) // Ícono más pequeño
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color.Red)
                                }
                            }
                        )
                    }
                }
            } else {
                Text("No hay estilos guardados. Guarda uno para tener accesos rápidos.", fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            }

            Spacer(Modifier.height(32.dp)) // Espacio final para evitar que el contenido quede bajo la barra de navegación
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // 1. Crea el objeto EstiloGuardado con los estados actuales
            val activeStyle = EstiloGuardado(
                nombre = "Activo",
                fontSizeLetra = fontSizeLetra,
                colorLetraHex = colorLetra.toHexString(),
                fontSizeAcordes = fontSizeAcordes,
                colorAcordesHex = colorAcordes.toHexString()
            )
            // 2. Llama al callback. El padre (LetraScreen) se encarga de la persistencia segura.
            onSaveActiveStyle(activeStyle)
        }
    }

    // -------------------------------------------------------------
    // --- DIALOGO PARA GUARDAR NUEVO PRESET ---
    // -------------------------------------------------------------
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Guardar Nuevo Estilo") },
            text = {
                Column {
                    Text("Introduce un nombre para este estilo personalizado:")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        label = { Text("Nombre del estilo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPresetName.isNotBlank()) {
                            onSavePreset(newPresetName.trim()) // Llamamos al callback para guardar
                            showSaveDialog = false
                            newPresetName = ""
                        }
                    },
                    enabled = newPresetName.isNotBlank()
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false; newPresetName = "" }) {
                    Text("Cancelar")
                }
            }
        )
    }

}
fun getLetraPorTitulo(titulo: String): String {
    return when (titulo.trim()) {
        "Clarinada" -> """
            Vuelve resoplando de la sombras
            Un coro riega, sobre la bruma
            Arde un grito tirado a la luna
            Volvió
            Carnaval
            Una vuelta con la murga soltando versos de amor
            Subiendo por la cantera rebota en el murallón
            Sobre la calle mojada que lava versos de alcohol
            Repleta de fantasía volvió la murga y comenzó

            Un ritual empedernido, con trampa tirando pasos
            Escapando al destino, por un tiempo sosegado
            Y con la barriada tirando espuma para empezar

            A cantar una vez más las vueltas de la vida
            Y encontrar felicidad por un momento más
            Abrazarte en la bajada de una despedida
            La de ustedes, la de muchos
            Taba re Cargosa en carnaval
            Llego otra vez, aquí esta
            No es una más, es otro renacer para cantar
            Mi murga, ocasionada del amor
            Comienza otra función

            (Hooo) PREGON
            Los olvidados de una historia mirando atrás
            Reflexionando por como los van a encontrar
            (Coro) Mirar de reojo a ver si alguien nos reconoce
            Soñando con que alguien nos va a recordar

            Si es por recordar busco en mi cantar
            Cuando te cante, bajo la lluvia en aquel carnaval
            Siempre me encontré, un recuerdo más
            Porque al volver, vuelvo a soñar
            Que siempre es carnaval
            Vuelven resoplando de las sombras
        """.trimIndent()
        "Presenta" -> """
            Llegaron los olvidados, estamos en carnaval
            Así que escuchen atentos, lo que vamos a cantar

            Estamos bien agarrados así ninguno se pierde
            Agarrados de la soga andamos como los nenes

            Que salen de excursión, del jardín o de la escuela
            Nos olvidamos los nombres, así que nos enumeran

            El uno es en la punta, en la otro punta está el doce
            Al medio se siente un tufo, que se lave bien el siete

            Seguimos cantando murga porque no sabemos otra
            Nos olvidamos lo ritmos sino bailaría bachata
            Nos olvidamos las letras no sabemos que venia
            Así que ahora cantamos balbuceando melodías


            Bla bla bla bla, bla bla bla Milei
            Bla bla bla Karina, bla bla bla Milei
            Ahora usted imagine lo que decía la letra
            Lo cantan todas las murgas parecen todas de izquierda

            Nosotros nos olvidamos a que estamos afiliados
            A la izquierda o peronista así que a todos les damos
            Estamos medio aburridos con la melodía lenta
            Así que antes que se duerman hacemos cambio de ritmo
        """.trimIndent()
        "Los olvidados de siempre" -> """
            Ya la cargosa les trae en este momento 
            Los olvidados de alguna sociedad
            Pero si intentamos darle forma
            Es un poquito complicado de explicar
            Es más bien como si estuviéramos perdidos
            Como cuando de un grito te llama mama
            En realidad quería llamar a tu hermano
            Pero se le mezclan los nombres al gritar


            Los olvidados de un tiempo, estamos medios perdidos
            No nos acordamos quienes somos, si alguna vez estuvimos vivos
            Los olvidados del tiempo, son como los libertarios
            Se olvidaron que Milei decía a los gritos que Capputo era un tarado

            Pa hacerlo fácil y explicar cómo es la cosa
            Un par de ejemplos ahora vamos a nombrar
            De esos olvidos más famosos de la historia
            Así se entiende que estamos hablando acá
            Tuvimos cinco presidentes una semana
            Sifón de soda, la birome y el bypass
            La fugazzeta, tapa rosca y silo bolsa
            Y………….. Anda a cagar

            Los olvidados del tiempo, volvimos para cantar
            Trajimos ejemplos varios pero seguro nos olvidamos
            Los olvidados del tiempo ya queremos terminar
            Ahí vienen unos abuelos, así que vamos.
        """.trimIndent()
        "Las estatuas" -> """
            Llegamos las estatuas hermosas y doradas
            Algunas son de oro las más privilegiadas
            Me hicieron de madera, yo soy todo granito
            Pero ese de la punta que esta medio torcido
            Me agarro el hijo del alfarero
            Y de plastilina me hizo el pendejo

            Somos las estatuas 
            Algún prócer perdido o alguna bella dama
            Somos las estatuas
            No como esos pedorros de bustos dela patria
        """.trimIndent()
        "Somos las estatuas" -> """
            Somos el arte perfecto
            Algunos de Grecia y otros de Roma
            También aquel fiero
            Él come niños de Berna
            Somos el David, la de la libertad
            El cristo gigante de Rio de Janeiro
            Fontana di Trevi, la Venus de Milo

            Nos hicieron para hacer y también recordar
            Lo más bellos que hay de nuestro mundo
            Soy la perfección, la excelencia, la bondad, la eminencia
            Y la belleza divina, de todo este mundo

            Somos las estatuas
            Relucientes eso somos
            Somos tan perfectas
            Salvo claro… la caca de paloma.
        """.trimIndent()
        "Ser estatua" -> """
            Ser estatua todo el tiempo y al no poder mover
            Ni el torso, la cabeza y estar tieso hasta los pies
            Con la inclemencia del tiempo si complica cada vez
            En verano transpiramos, en otoño se pasa bien
            Primavera es muy bella pero invierno vos sabes
            Cuando vienen fríos nuevos se nos achican… los ojos

            Dime porque, me escupen en la cara
            Dime porque, me cago esa paloma
            No es justo que nosotras nos tengamos que bancar
            Al pibe que se me sube a cococho
            Al tipo que, me pega todos sus mocos
            Pero lo más indignante, el dibujo en la boca

            Tanto arte y dibujos, mil opciones para hacer
            Una lagrima, un bigote lo que vos quieras creer
            Pero viene el zarpado con fibron indeleble


            Me dibujo, un pito en la cara
            Que lo pario, ahora solo puedo estar
            Con la boca escrachada ya no queremos hablar
            (Recitado – coro lalalea estribillo)
            La historia de mundo nuestro no se olvida, no se pierde
            Si siempre hay una estatua que demuestre, que recuerde
            A ese prócer, a  esa persona, al  vecino o a la señora
            Para siempre estar presentes y que vivan en nuestra memoria
        """.trimIndent()
        "Promesas olvidadas" -> """
            Promesas olvidadas de la argentina
            Promesas olvidadas, no paro de sacar
            Promesas olvidadas de la argentina
            Promesas olvidadas y tengo pa mostrar

            Comenzamos con lo tranqui al principio
            Las promesas que todos nos hacen sin chistar
            No habrá más desempleo en argentina
            Y tu sueldo  te va sobrar
            Ahora en la actualidad es distintos con las promesas De la libertad
            Ya sos libre de hacer lo que quieras
            Igual sin plata ni trabajo que más da

            Promesas olvidadas de argentina…

            Algunas que encuentro bien al fondo
            Son medias delirantes no te lo voy a negar
            Con tal de sacar algunos votos
            Las promesas más falopas acá están
            El tren bala de Córdoba a Buenos Aires
            El puente del Mercosur que conectaba Uruguay
            Todavía de Milei espero el brazo
            Y la lluvia de inversiones donde está

            Promesas olvidadas de argentina…

            Catarata de inversiones que no llegan
            El asado y la heladera nunca se van a llenar
            El derrame gigante de capitales
            Y a los gritos el ya no se inunda más
            la inflación y la derrota de esa guerra
            La argentina de los vivos ahora se va a terminar
            Mientras todos estamos en cuarentena
            Mi querida Fabiola su cumple quiso festejar

            Promesas olvidadas de argentina
            Promesas olvidadas no paró de sacar
            Promesas olvidadas de argentina
            Promesas olvidadas ya está
        """.trimIndent()
        "Para recordar" -> """
            Para recordar los valores que perdimos
            Hay que comenzar de a poquito hacer memoria
            Si es necesario hablar con los abuelos
            Antes que algún milico les vengan a pegar
            Preguntarle bien como era en su vida
            Los buenos valores debemos devolver
            Y también preguntarles y de paso nos digan
            Algún consejito que nos pueda proponer
        """.trimIndent()
        "Abuelo por favor" -> """
            Cuando entramos a un lugar decimos hola
            Cuando nos vamos decimos chau
            Si hay mucha gente preguntar cuál es la cola
            AA < si me preguntan yo les digo que está acá>
            No tirar los papeles en la calle
            En una esquina darle paso al peatón
            Si te saludan responde con alegría
            AO <no te conozco la puta que te pario>
            Abuelo por favor no sea así
            Y así podremos buenos valores conseguir
            Ayúdenos ahora a recordar
            Así sabremos cómo educaba a nuestros papás

            Cuéntenos cómo le hablaba a nuestros padres
            Cómo impartía el respeto, educación
            AO < Llegaba medio copeteao de la cantina
            Y le daba fuerte con el cinturón>
            Y el trato con la abuela como era
            Seguro una buena relación de amor
            AA < Si no le hacía los fideos con manteca
            Me revoleaba con los platos como lección >

            Abuela por favor no sea así
            Y así podremos buenos valores conseguir
            Ayúdenos ahora a recordar
            Así sabremos cómo educaba a nuestros papás


            Cuéntenos cómo hacía con el trabajo
            Vacaciones, horas extras y en blanco
            AA<Me la pasaba laburando 8 horas
            Y metíamos ¡¡huelgas!! Más que ahora>
            Y después cuando tenía tiempo libre
            Jugaba al mus, con las bochas, generala?
            AO <Me sentaba con los pibes  en la calle
            A gritarle a las mozas guarangadas> 
        """.trimIndent()
        "La impunidad del viejo" -> """
            Viven tranquilos, nunca apurados
            Cabeza gacha y andan un poco encorvados
            No se molestan, aman sus nietos
            Y los domingos te preparan el almuerzo
            En tu cumpleaños te dan dinero
            Y en pascuas seguro te regalan un huevo
            Ellos tan dulces, vivieron todo
            Pero todo eso cambia de un momento a otro
            Les agarra de a poco la impunidad del viejo
            Es un arma muy noble pa hacerse los pendejos
            Hacen que no te escuchan y te dejan expuestos
            Te sacan de a poco de tus cabales
            Y lo peor es!!! Cuando usan sus celulares
            Hablado: Nene, vení para acá
            Mándame esta foto a Carmen
            Dale que yo no puedo
            Pero primero hay que sacar la foto
            Así si…
            Pero noooo, es horrible!! Otra
            Ahora si la mando
            Gracias…

            Pa las cosas que quieren saben todo perfecto
            Pero si hay un QR se vuelve un infierno
            Los audios los contestan pensando que es llamada
            Te comentan los riles pensando que es mensaje
            Y encontras en la foto “que gorda que está Carmen”

            Hablado: ya que estás
            Ayúdame con una transferencia
            Y acá tengo escrito el cbu
            0… 0… 0… 0… 0… 0… ah no ese no es
            Bueno nene, teneme paciencia que yo te cambie los pañales

            Anda bien despacito por el carril ligero
            Si le tocas bocina, te levantan el dedo
            Yo entiendo y respeto a todos los abuelos
            Pero como me saca, la impunidad del viejo
        """.trimIndent()
        "Para cuestionarle" -> """
            Para cuestionarle la vida a un abuelo
            Se precisa al menos conocer cómo es su cuento
            Si pensamos un poco los adultos son estorbo
            Que son Un peso grande que molesta el tiempo nuevo

            Si de pronto se cruza esa idea tan chiquita
            Que hay que encerrarlos y hacer como que no existan
            No se podrá borrar la historia que está escrita
            Y además enseñarles que su lucha es mi guarida

            Abuelas con pañuelos blancos en la cabeza
            Bancando el terror y los que faltan que aparezcan
            Obreros en su huelga consiguiendo derechos
            Que ahora en este tiempo es todo un privilegio

            Cuantos bajaron solos de un barco a la deriva
            A realizar su vida en la tierra prometida
            Si escucho a uno que insulta a un abuelo al lado mío
            Le haré saber las luchas y las cosas que consiguieron
            Porque mi abuelo es lucha y ahora es tu privilegio!!!
        """.trimIndent()
        "Entre cuatro paredes" -> """
            Entre cuatro paredes Se oculta lo que no se quiere ver
            Olvidar y ocultar los problemas Que no puedo Comprender
            Entre cuatro paredes se guarda Lo que no queremos creer
            Y se olvida el problema y es fácil Dejar de ver

            Hospitales llenos, camas que no sobran
            Y la infraestructura se cae a pedazos
            No alcanzan las cosas
            Hablan en campaña la salud pública No se toca
            Pero si precisan una internación Van a la privada
            Será por algo que ocultan o no se animan
            A probar de su propia medicina

            Entre cuatro paredes Se oculta lo que no se quiere ver
            Olvidar y ocultar los problemas Que no puedo Comprender
            Entre cuatro paredes se guarda Lo que no queremos creer
            Y se olvida el problema y es fácil Dejar de ver

            En una ventana se ve una viejita
            Esperando ansiosa, la hora de visita
            Pasa el tiempo y nadie llega que la reconozca
            Llega la noche y sigue mirando hacia afuera
            Total tiene Alzheimer no me recuerda no importa si voy o no
            Y muchos abuelos se van muriendo por la tristeza

            En salud mental No es tan distinto
            Se olvidan personas por mucho tiempo Eso no es un mito
            Dejan que se gaste la posibilidad
            De insertarse de nuevo En la sociedad
            Será que es más simple olvidar y no darse cuenta
            Es fácil ocultarlo en cuatro paredes
            Como si no existieran

            Entre cuatro paredes Se oculta lo que no se quiere ver
            Olvidar y ocultar los problemas Que no puedo Comprender
            Entre cuatro paredes se guarda Lo que no queremos creer
            Y se olvida el problema y es fácil Dejar de ver

            Dentro de las cárceles en decadencia
            Entre la mugre viven asinados más la violencia
            Ocultados de todo a oscuras
            Esperan que pasen los días eternos
            De sus condenas
            Sigue siendo fácil ocultar el miedo que no podemos olvidar
            Mientras no hay soluciones y así las cárceles siguen llenas

            Y en las villas miseria, sigue la misma
            Ocultados entre pasillos de chapa y madera
            Son cientos de pibes que viven En la miseria
            No encuentran salida a su vida hay que estar alerta
            Es más fácil conseguir un arma que un poco de dignidad
            Y algunos piensan que les gusta salir a robar

            Que el miedo se oculte y no se vea más
            No es solución y tampoco ayuda olvidar
            Salir a gritar la bronca y a enfrentar el miedo para brillar
            Mientras tanto la murga recuerda y denuncia

            (Mayor)
            Que no te paralice el miedo cuando vemos que la justicia
            Responde siempre a los intereses de las minorías
            Cuando vemos a gente en la calle golpeando a indigentes
            Cuando vemos el hambre y que la riqueza no se reparte
            Cuando usan la violencia para controlar las masas
            Y casi matan a un periodista por mostrar la realidad
            Que la soberbia de muchos y el silencio no sea cómplice de la atrocidad
            Genocidas presos en sus casas sin tobilleras
            Y Una gran representante que no puede ejercer más
            Los horrores de la historia desde los nazis hasta armenia
            Potencias mundiales arman guerras en nombre de la paz
            Que el miedo no sea el camino hacia el olvido
            Para eso lo debes enfrentar

            Es tiempo de salir
            A cantar, decir
            Caminar sobre el olvido
            Con la vida
            Recordando que el tiempo es tiempo y que te enseña para no repetir o repetir
            Lo que está bien y así vivir sin el miedo de brillar
            Para seguir, para vivir
            Y no volver a fallar
            Hey jude
        """.trimIndent()
        "Retirada" -> """
            Cuando me pienso te pienso relajados en una esquina
            Caminar sin apuro una flor acompaña la vida
            Siempre que me pienso te pienso cuando estabas en los momentos
            Tensos
            Y te elijo cuando no te veo
            Si estoy con vos es porque sí

            Somos invencibles hasta que el tiempo te da alas
            Se para el día en una hora determinada
            Congelado el reloj, ya no se puede hablar
            Solo queda llorar con el nudo en la garganta
            Al recordar siempre presente
            Aunque se apague la mente
            Sueño con encontrarte hoy deseo cantarte
            Esta despedida
            Con la voz partida
            Amigo de la vida

            Duerme bajo el mismo cielo
            Sin techo, sin más abrigo
            La luna le cuenta historias
            Que el mundo echó al olvido
            Pero su paso resuena
            Cómo tambor en la arena
            Lo que nadie quiso ver
            Yo Vi una vida plena
            Tiene la piel y los ojos llenos de viento
            Y en cada arruga le cabe todo el desierto

            No hay estatuas que lo nombre
            Ni esquina con su canción
            Pero en muchos dejaron su corazón

            Relator de mil historias, no sabía si pasaron
            No importa son inventadas lo lindo es que las contaras
            Saltando los paredones siguiendo la pelotita
            Cuántos árboles trepados haciendo una casita
            Cientos de juegos jugados con ganadas y perdidas
            Muchas amanecidas ebrios de seguir con vida
            En su momento entendí, ya no había más 
            Deje un silencio y seguí, no quiero preguntar  
            Pero guardo todo ese cielo para mí  
            Sigo andando con la certeza que conocí 
            Alguien que supo tener tiempo para mí  
            Ese que me comprendió cuando estuvo ahí  
            Solo dejo miles de historias del corazón  
            Y por eso, te dejo está canción! En un vuelo al abismo
            Se sentó en tu regazo
            Sosteniendo tus alas
            Planeando a la libertad
            Estás siempre en mi vida
            Para bien o para mal

            Si un amigo es una luz
            Brillando en la oscuridad
            Guíame siempre en la buena
            Para avanzarA un amigo que se va
            Llóralo hasta desangrar
            Viene después la calma a pesar de la malaria

            Se infla el pecho al recordar mi vida entera al pasar
            Compartir las enseñanzas de la vida y seguir
            Al cantar marchar (con mi Murga)
            Ocasionada del amor
            Porque si es con amor que está Murga dure toda la vida
            Vuelven a cantar entre las sombras
            Hasta el otro carnaval

            Con un amigo hay momentos
            Agradezco al momento
            Y si lo haces con la Murga
            De cantarle a la vida
            Y en la bajada un abrazo
            Que el momento regalo

            Cantando voy por la bajada
            Enamorando a mi barriada
            Siempre que sea junto pasara
            La cargosa nunca olvidara
            Las ganas de
            Cantar con vos por la mañana
            Seguir con la cara pintada
            El carnaval no se terminara jamás

            Vaaaamos
            Con el coro cantando
            La bata mantiene el compás
            Hasta volver a encontrarnos
            Vaaaamos
            La cargosa se baja
            Que te espero ahí no más
            Para cantar en la bajada
            (Se va) la Murga no se olvidará de volver
            La cargosa volverá!!
        """.trimIndent()
        else -> "Letra no encontrada para: $titulo"
    }
}