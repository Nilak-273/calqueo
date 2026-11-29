package com.example.calqueo

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Zoom con el que aparece la imagen al cargarla (0.8 = 80%)
private const val ESCALA_INICIAL = 0.8f

// Carpeta de la galería donde se guardan los dibujos
private const val CARPETA_COLECCION = "Pictures/Ghostpaper"

// Colores del diseño: papel, tinta y óxido (se cambian aquí y se actualizan en toda la app)
private val ColorFondo = Color(0xFFF5EFE3)        // papel crema
private val ColorAcento = Color(0xFFC8553D)       // terracota (óxido)
private val ColorTexto = Color(0xFF2B211B)        // tinta café oscuro
private val ColorTextoSuave = Color(0xFF7A6A5E)   // café medio
private val ColorArena = Color(0xFFEADBC3)        // tarjeta 1
private val ColorArenaBorde = Color(0xFFC9B08A)
private val ColorOliva = Color(0xFFDCE0C4)        // tarjeta 2
private val ColorOlivaBorde = Color(0xFFA9B07C)
private val ColorNotaFondo = Color(0xFFFBF7EC)
private val ColorNotaBorde = Color(0xFFE0D3BA)
private val ColorVidrio = Color.Black.copy(alpha = 0.4f)

// Una foto guardada en la colección
data class FotoColeccion(val uri: Uri, val fechaSegundos: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = ColorAcento,
                    onPrimary = ColorFondo,
                    background = ColorFondo,
                    surface = ColorFondo,
                    onSurface = ColorTexto
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PantallaPrincipal()
                }
            }
        }
    }
}

@Composable
fun PantallaPrincipal() {
    val contexto = LocalContext.current
    val dueñoDelCicloDeVida = LocalLifecycleOwner.current
    val alcance = rememberCoroutineScope()
    val prefs = remember { contexto.getSharedPreferences("ghostpaper", Context.MODE_PRIVATE) }

    // Si había un dibujo guardado y su imagen sigue existiendo, se recupera
    val archivoGuardado = remember {
        prefs.getString("ruta", null)?.let { File(it) }?.takeIf { it.exists() }
    }
    val hayGuardado = archivoGuardado != null

    // "inicio", "calqueo", "captura" o "coleccion"
    var pantalla by remember { mutableStateOf("inicio") }
    var imagenUri by remember { mutableStateOf<Uri?>(archivoGuardado?.let { Uri.fromFile(it) }) }
    var transparencia by remember { mutableStateOf(if (hayGuardado) prefs.getFloat("transparencia", 1f) else 1f) }
    var escala by remember { mutableStateOf(if (hayGuardado) prefs.getFloat("escala", ESCALA_INICIAL) else ESCALA_INICIAL) }
    var rotacion by remember { mutableStateOf(if (hayGuardado) prefs.getFloat("rotacion", 0f) else 0f) }
    var desplazamientoX by remember { mutableStateOf(if (hayGuardado) prefs.getFloat("dx", 0f) else 0f) }
    var desplazamientoY by remember { mutableStateOf(if (hayGuardado) prefs.getFloat("dy", 0f) else 0f) }
    var bloqueada by remember { mutableStateOf(if (hayGuardado) prefs.getBoolean("bloqueada", false) else false) }

    // Guarda la imagen y los ajustes en el teléfono
    fun guardarComposicion() {
        val ruta = imagenUri?.path
        if (ruta == null) {
            prefs.edit().clear().apply()
        } else {
            prefs.edit()
                .putString("ruta", ruta)
                .putFloat("transparencia", transparencia)
                .putFloat("escala", escala)
                .putFloat("rotacion", rotacion)
                .putFloat("dx", desplazamientoX)
                .putFloat("dy", desplazamientoY)
                .putBoolean("bloqueada", bloqueada)
                .apply()
        }
    }

    // Se guarda cada vez que la app pasa a segundo plano o se cierra
    DisposableEffect(dueñoDelCicloDeVida) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) guardarComposicion()
        }
        dueñoDelCicloDeVida.lifecycle.addObserver(observador)
        onDispose { dueñoDelCicloDeVida.lifecycle.removeObserver(observador) }
    }

    val selectorGaleria = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            alcance.launch {
                // La imagen se copia dentro de la app para poder recuperarla después
                val copia = withContext(Dispatchers.IO) { copiarReferencia(contexto, uri) }
                if (copia != null) {
                    imagenUri = copia
                    transparencia = 1f
                    escala = ESCALA_INICIAL
                    rotacion = 0f
                    desplazamientoX = 0f
                    desplazamientoY = 0f
                    bloqueada = false
                    pantalla = "calqueo"
                } else {
                    Toast.makeText(contexto, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun volverAlInicio() {
        guardarComposicion()
        pantalla = "inicio"
    }

    when (pantalla) {
        "inicio" -> PantallaInicio(
            hayComposicion = imagenUri != null,
            onContinuar = { pantalla = "calqueo" },
            onDibujarConGaleria = { selectorGaleria.launch("image/*") },
            onMiColeccion = { pantalla = "coleccion" }
        )

        "coleccion" -> PantallaColeccion(
            onVolver = { pantalla = "inicio" }
        )

        "captura" -> PantallaCaptura(
            onVolver = { pantalla = "calqueo" },
            onGuardada = { pantalla = "calqueo" }
        )

        else -> PantallaCalqueo(
            uri = imagenUri,
            transparencia = transparencia,
            onTransparenciaChange = { transparencia = it },
            escala = escala,
            rotacion = rotacion,
            desplazamientoX = desplazamientoX,
            desplazamientoY = desplazamientoY,
            onTransformar = { cambioEscala, cambioDesplazamiento, cambioRotacion ->
                escala = (escala * cambioEscala).coerceIn(0.2f, 10f)
                rotacion += cambioRotacion
                desplazamientoX += cambioDesplazamiento.x
                desplazamientoY += cambioDesplazamiento.y
            },
            bloqueada = bloqueada,
            onToggleBloqueo = { bloqueada = !bloqueada },
            onGuardar = { pantalla = "captura" },
            onVolver = { volverAlInicio() }
        )
    }
}

// Fondo de papel: puntos tenues, marcas de registro (como en un calco) y un trazo punteado
@Composable
private fun FondoPapel(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val an = size.width
        val al = size.height

        // Puntos tenues, como papel punteado
        val paso = 28.dp.toPx()
        var y = paso
        while (y < al) {
            var x = paso
            while (x < an) {
                drawCircle(
                    color = ColorTexto.copy(alpha = 0.07f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(x, y)
                )
                x += paso
            }
            y += paso
        }

        // Marcas de registro en dos esquinas
        dibujarMarca(Offset(an * 0.88f, al * 0.07f))
        dibujarMarca(Offset(an * 0.10f, al * 0.95f))

        // Trazo punteado, como una línea fantasma
        val trazo = Path().apply {
            moveTo(an * 0.40f, al * 0.955f)
            cubicTo(
                an * 0.55f, al * 0.920f,
                an * 0.70f, al * 0.985f,
                an * 0.92f, al * 0.935f
            )
        }
        drawPath(
            path = trazo,
            color = ColorAcento.copy(alpha = 0.7f),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))
            )
        )
    }
}

// Marca de registro: círculo con una cruz
private fun DrawScope.dibujarMarca(centro: Offset) {
    val color = ColorAcento.copy(alpha = 0.7f)
    val radio = 9.dp.toPx()
    val largo = 16.dp.toPx()
    val grosor = 1.5.dp.toPx()

    drawCircle(color = color, radius = radio, center = centro, style = Stroke(width = grosor))
    drawLine(
        color = color,
        start = Offset(centro.x - largo, centro.y),
        end = Offset(centro.x + largo, centro.y),
        strokeWidth = grosor
    )
    drawLine(
        color = color,
        start = Offset(centro.x, centro.y - largo),
        end = Offset(centro.x, centro.y + largo),
        strokeWidth = grosor
    )
}

// Línea punteada horizontal (separador)
@Composable
private fun LineaPunteada(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(2.dp)) {
        drawLine(
            color = ColorAcento.copy(alpha = 0.7f),
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        )
    }
}

@Composable
fun PantallaInicio(
    hayComposicion: Boolean,
    onContinuar: () -> Unit,
    onDibujarConGaleria: () -> Unit,
    onMiColeccion: () -> Unit
) {
    val tituloSaludo = buildAnnotatedString {
        append("Hoy es un buen día para ")
        withStyle(SpanStyle(color = ColorAcento, fontWeight = FontWeight.Bold)) {
            append("crear.")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorFondo)
    ) {
        FondoPapel(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Ghostpaper",
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = ColorTexto
            )

            Canvas(
                modifier = Modifier
                    .width(160.dp)
                    .height(12.dp)
            ) {
                val subrayado = Path().apply {
                    moveTo(0f, size.height * 0.6f)
                    cubicTo(
                        size.width * 0.30f, size.height * 1.0f,
                        size.width * 0.70f, size.height * 0.2f,
                        size.width, size.height * 0.5f
                    )
                }
                drawPath(
                    path = subrayado,
                    color = ColorAcento.copy(alpha = 0.7f),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Hola, artista 👋",
                fontSize = 18.sp,
                color = ColorTexto
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = tituloSaludo,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Medium,
                color = ColorTexto
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LineaPunteada(modifier = Modifier.weight(1f))
                Text(
                    text = "¿QUÉ VAMOS A DIBUJAR?",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp,
                    color = ColorTextoSuave,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                LineaPunteada(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (hayComposicion) {
                TarjetaOpcion(
                    colorFondo = ColorNotaFondo,
                    colorBorde = ColorAcento,
                    icono = Icons.Outlined.Brush,
                    colorIcono = ColorAcento,
                    etiqueta = null,
                    titulo = "Continuar tu dibujo",
                    descripcion = "Retoma donde lo dejaste.",
                    onClick = onContinuar
                )

                Spacer(modifier = Modifier.height(16.dp))
            }

            TarjetaOpcion(
                colorFondo = ColorArena,
                colorBorde = ColorArenaBorde,
                icono = Icons.Outlined.PhotoLibrary,
                colorIcono = ColorTexto,
                etiqueta = "EMPIEZA ALGO TUYO",
                titulo = "Dibujar con galería",
                descripcion = "Elige una foto y dale vida en papel.",
                onClick = onDibujarConGaleria
            )

            Spacer(modifier = Modifier.height(16.dp))

            TarjetaOpcion(
                colorFondo = ColorOliva,
                colorBorde = ColorOlivaBorde,
                icono = Icons.Outlined.Folder,
                colorIcono = ColorTexto,
                etiqueta = null,
                titulo = "Mi colección",
                descripcion = "Cada trazo cuenta una historia.",
                onClick = onMiColeccion
            )

            Spacer(modifier = Modifier.height(16.dp))

            TarjetaOpcion(
                colorFondo = ColorNotaFondo,
                colorBorde = ColorNotaBorde,
                icono = Icons.Outlined.AutoAwesome,
                colorIcono = ColorAcento,
                etiqueta = null,
                titulo = "Un trazo a la vez.",
                descripcion = "Lo bonito es empezar.",
                onClick = null
            )

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

@Composable
fun TarjetaOpcion(
    colorFondo: Color,
    colorBorde: Color,
    icono: ImageVector,
    colorIcono: Color,
    etiqueta: String?,
    titulo: String,
    descripcion: String,
    onClick: (() -> Unit)?
) {
    val forma = RoundedCornerShape(28.dp)

    var modificador = Modifier
        .fillMaxWidth()
        .clip(forma)
        .background(colorFondo)
        .border(1.5.dp, colorBorde, forma)

    if (onClick != null) {
        modificador = modificador.clickable { onClick() }
    }

    Row(
        modifier = modificador.padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = colorIcono,
            modifier = Modifier.size(40.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Box(
            modifier = Modifier
                .width(1.5.dp)
                .height(56.dp)
                .background(ColorTexto.copy(alpha = 0.5f))
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            if (etiqueta != null) {
                Text(
                    text = etiqueta,
                    fontSize = 12.sp,
                    color = ColorTextoSuave
                )
                Spacer(modifier = Modifier.height(2.dp))
            }

            Text(
                text = titulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = ColorTexto
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = descripcion,
                fontSize = 14.sp,
                color = ColorTextoSuave
            )
        }

        if (onClick != null) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = ColorTexto
            )
        }
    }
}

// Mi colección: lee las fotos guardadas en la carpeta Ghostpaper
@Composable
fun PantallaColeccion(onVolver: () -> Unit) {
    val contexto = LocalContext.current
    var fotos by remember { mutableStateOf<List<FotoColeccion>?>(null) }

    // Se cargan al entrar a la pantalla
    LaunchedEffect(Unit) {
        fotos = withContext(Dispatchers.IO) { cargarColeccion(contexto) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorFondo)
    ) {
        FondoPapel(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onVolver,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Volver al inicio",
                        tint = ColorTexto
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Mi colección",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorTexto
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val lista = fotos

            val subtitulo = when {
                lista == null || lista.isEmpty() -> "Un lugar para tus pequeñas grandes obras."
                lista.size == 1 -> "1 dibujo, muchas ganas de seguir."
                else -> "${lista.size} dibujos, muchas ganas de seguir."
            }

            Text(
                text = subtitulo,
                fontSize = 14.sp,
                color = ColorTextoSuave
            )

            when {
                lista == null -> {
                    // Cargando: no mostramos nada todavía
                }

                lista.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Aquí empieza tu colección",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = ColorTexto
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aún no hay dibujos guardados.",
                                fontSize = 14.sp,
                                color = ColorTextoSuave
                            )
                        }
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(lista, key = { it.uri.toString() }) { foto ->
                            TarjetaFoto(foto, onEliminada = {
                                fotos = fotos?.filter { it.uri != foto.uri }
                            })
                        }
                    }
                }
            }
        }
    }
}

// Mantén presionada una foto para eliminarla (pide confirmación)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TarjetaFoto(foto: FotoColeccion, onEliminada: () -> Unit) {
    val contexto = LocalContext.current
    var pedirConfirmacion by remember { mutableStateOf(false) }

    // La miniatura se carga fuera del hilo principal
    val miniatura by produceState<ImageBitmap?>(null, foto.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                contexto.contentResolver
                    .loadThumbnail(foto.uri, android.util.Size(480, 480), null)
                    .asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }

    val textoFecha = remember(foto) {
        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
            .format(Date(foto.fechaSegundos * 1000))
    }

    val forma = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .clip(forma)
            .background(Color.White)
            .border(1.5.dp, ColorNotaBorde, forma)
            .combinedClickable(
                onClick = {},
                onLongClick = { pedirConfirmacion = true }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(ColorArena)
        ) {
            miniatura?.let {
                Image(
                    bitmap = it,
                    contentDescription = "Dibujo guardado",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Text(
            text = textoFecha,
            fontSize = 13.sp,
            color = ColorTextoSuave,
            modifier = Modifier.padding(12.dp)
        )
    }

    if (pedirConfirmacion) {
        AlertDialog(
            onDismissRequest = { pedirConfirmacion = false },
            title = { Text("¿Eliminar dibujo?") },
            text = { Text("Se borrará también de la galería. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    pedirConfirmacion = false
                    if (eliminarFoto(contexto, foto.uri)) {
                        onEliminada()
                    } else {
                        Toast.makeText(contexto, "No se pudo eliminar", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pedirConfirmacion = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun PantallaCalqueo(
    uri: Uri?,
    transparencia: Float,
    onTransparenciaChange: (Float) -> Unit,
    escala: Float,
    rotacion: Float,
    desplazamientoX: Float,
    desplazamientoY: Float,
    onTransformar: (Float, Offset, Float) -> Unit,
    bloqueada: Boolean,
    onToggleBloqueo: () -> Unit,
    onGuardar: () -> Unit,
    onVolver: () -> Unit
) {
    var permisoCamaraConcedido by remember { mutableStateOf(false) }
    var camara by remember { mutableStateOf<Camera?>(null) }
    var proveedor by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var flashEncendido by remember { mutableStateOf(false) }
    var ayudaVisible by remember { mutableStateOf(false) }
    var controlesVisibles by remember { mutableStateOf(true) }
    var ultimoToque by remember { mutableStateOf(0) }

    val contexto = LocalContext.current
    val dueñoDelCicloDeVida = LocalLifecycleOwner.current

    // Los controles se ocultan a los 4 segundos sin tocar la pantalla
    LaunchedEffect(controlesVisibles, ultimoToque) {
        if (controlesVisibles) {
            delay(4000)
            controlesVisibles = false
        }
    }

    // Solo mostramos el botón de flash si el teléfono tiene flash
    val tieneFlash = camara?.cameraInfo?.hasFlashUnit() == true

    // El mensaje de ayuda se oculta solo a los 3 segundos
    LaunchedEffect(ayudaVisible) {
        if (ayudaVisible) {
            delay(3000)
            ayudaVisible = false
        }
    }

    // Al salir de esta pantalla se libera la cámara (esto apaga el flash)
    DisposableEffect(Unit) {
        onDispose { proveedor?.unbindAll() }
    }

    LaunchedEffect(Unit) {
        permisoCamaraConcedido = ContextCompat.checkSelfPermission(
            contexto, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    val solicitarPermisoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        permisoCamaraConcedido = concedido
    }

    LaunchedEffect(Unit) {
        if (!permisoCamaraConcedido) {
            solicitarPermisoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    val bitmap = uri?.let { u ->
        remember(u) {
            contexto.contentResolver.openInputStream(u)?.use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }
    }

    val estadoTransformable = rememberTransformableState { cambioEscala, cambioDesplazamiento, cambioRotacion ->
        onTransformar(cambioEscala, cambioDesplazamiento, cambioRotacion)
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // Capa de fondo: la cámara a pantalla completa
        if (permisoCamaraConcedido) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val vistaPrevia = PreviewView(ctx)
                    val proveedorCamaraFuturo = ProcessCameraProvider.getInstance(ctx)
                    proveedorCamaraFuturo.addListener({
                        val proveedorCamara = proveedorCamaraFuturo.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(vistaPrevia.surfaceProvider)
                        }
                        proveedorCamara.unbindAll()
                        camara = proveedorCamara.bindToLifecycle(
                            dueñoDelCicloDeVida,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview
                        )
                        proveedor = proveedorCamara
                    }, ContextCompat.getMainExecutor(ctx))
                    vistaPrevia
                }
            )
        }

        // Capa de gestos: ocupa toda la pantalla
        bitmap?.let {
            var modificadorGestos = Modifier.fillMaxSize()
            if (!bloqueada) {
                modificadorGestos = modificadorGestos.transformable(estadoTransformable)
            }
            modificadorGestos = modificadorGestos.pointerInput(Unit) {
                detectTapGestures(onTap = {
                    controlesVisibles = true
                    ultimoToque++
                })
            }

            Box(modifier = modificadorGestos) {
                Image(
                    bitmap = it,
                    contentDescription = "Imagen seleccionada",
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(transparencia)
                        .graphicsLayer(
                            scaleX = escala,
                            scaleY = escala,
                            rotationZ = rotacion,
                            translationX = desplazamientoX,
                            translationY = desplazamientoY
                        )
                )
            }
        }

        if (controlesVisibles) {
            // Atrás: arriba a la izquierda
            IconButton(
                onClick = onVolver,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 16.dp)
                    .clip(CircleShape)
                    .background(ColorVidrio)
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Volver al inicio", tint = Color.White)
            }

            // Guardar: arriba a la derecha (abre la pantalla de captura)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ColorAcento)
                    .clickable {
                        if (permisoCamaraConcedido) {
                            onGuardar()
                        } else {
                            Toast.makeText(contexto, "Falta el permiso de la cámara", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = ColorFondo,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Guardar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorFondo
                )
            }

            // Botones de herramienta: derecha, en columna
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = onToggleBloqueo,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ColorVidrio)
                ) {
                    Icon(
                        if (bloqueada) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Bloquear",
                        tint = Color.White
                    )
                }

                // Flash real: solo si el teléfono tiene flash
                if (tieneFlash) {
                    IconButton(
                        onClick = {
                            flashEncendido = !flashEncendido
                            camara?.cameraControl?.enableTorch(flashEncendido)
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (flashEncendido) Color.White.copy(alpha = 0.4f) else ColorVidrio
                            )
                    ) {
                        Icon(
                            if (flashEncendido) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = "Flash",
                            tint = if (flashEncendido) Color.Black else Color.White
                        )
                    }
                }

                IconButton(
                    onClick = { ayudaVisible = !ayudaVisible },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ColorVidrio)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = "Ayuda", tint = Color.White)
                }
            }

            // Abajo: mensaje de ayuda y barra de transparencia delgada
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ayudaVisible) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ColorVidrio)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Apoya el teléfono y empieza a dibujar.",
                            fontSize = 14.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(ColorArena.copy(alpha = 0.92f))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transparencia",
                        fontSize = 13.sp,
                        color = ColorTexto
                    )
                    Slider(
                        value = transparencia,
                        onValueChange = { onTransparenciaChange(it); ultimoToque++ },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = "${(transparencia * 100).roundToInt()} %",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ColorTexto
                    )
                }
            }
        }
    }
}

// Pantalla de captura: cámara 4:3 y obturador abajo al centro
@Composable
fun PantallaCaptura(
    onVolver: () -> Unit,
    onGuardada: () -> Unit
) {
    val contexto = LocalContext.current
    val dueñoDelCicloDeVida = LocalLifecycleOwner.current
    var proveedor by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var guardando by remember { mutableStateOf(false) }

    // Formato 4:3 tanto para la vista previa como para la foto
    val selectorResolucion = remember {
        ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
    }
    val capturaImagen = remember {
        ImageCapture.Builder()
            .setResolutionSelector(selectorResolucion)
            .build()
    }

    // Al salir se libera la cámara
    DisposableEffect(Unit) {
        onDispose { proveedor?.unbindAll() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Barra superior con el botón atrás
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onVolver,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f))
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
        }

        // Cámara en formato 4:3 (en vertical: 3 de ancho por 4 de alto)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val vistaPrevia = PreviewView(ctx)
                    val proveedorCamaraFuturo = ProcessCameraProvider.getInstance(ctx)
                    proveedorCamaraFuturo.addListener({
                        val proveedorCamara = proveedorCamaraFuturo.get()
                        val preview = Preview.Builder()
                            .setResolutionSelector(selectorResolucion)
                            .build()
                            .also { it.setSurfaceProvider(vistaPrevia.surfaceProvider) }
                        proveedorCamara.unbindAll()
                        proveedorCamara.bindToLifecycle(
                            dueñoDelCicloDeVida,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capturaImagen
                        )
                        proveedor = proveedorCamara
                    }, ContextCompat.getMainExecutor(ctx))
                    vistaPrevia
                }
            )
        }

        // Zona inferior: texto de ayuda y obturador centrado
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Encuadra tu dibujo en el papel",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Obturador circular
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            if (!guardando) {
                                guardando = true
                                guardarFoto(contexto, capturaImagen) { exito ->
                                    guardando = false
                                    if (exito) onGuardada()
                                }
                            }
                        }
                )
            }
        }
    }
}

// Toma la foto y la guarda en la galería, en la carpeta Ghostpaper
private fun guardarFoto(
    contexto: Context,
    capturaImagen: ImageCapture,
    alTerminar: (Boolean) -> Unit
) {
    val nombre = "Ghostpaper_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

    val valores = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, CARPETA_COLECCION)
    }

    val opciones = ImageCapture.OutputFileOptions.Builder(
        contexto.contentResolver,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        valores
    ).build()

    capturaImagen.takePicture(
        opciones,
        ContextCompat.getMainExecutor(contexto),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(resultado: ImageCapture.OutputFileResults) {
                Toast.makeText(contexto, "Guardado en Colección y galería", Toast.LENGTH_SHORT).show()
                alTerminar(true)
            }

            override fun onError(excepcion: ImageCaptureException) {
                Toast.makeText(contexto, "No se pudo guardar la foto", Toast.LENGTH_SHORT).show()
                alTerminar(false)
            }
        }
    )
}

// Lee las fotos guardadas en la carpeta Ghostpaper, las más recientes primero
private fun cargarColeccion(contexto: Context): List<FotoColeccion> {
    val lista = mutableListOf<FotoColeccion>()

    val proyeccion = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_ADDED
    )
    val seleccion = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
    val argumentos = arrayOf("$CARPETA_COLECCION%")
    val orden = "${MediaStore.Images.Media.DATE_ADDED} DESC"

    contexto.contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        proyeccion,
        seleccion,
        argumentos,
        orden
    )?.use { cursor ->
        val columnaId = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val columnaFecha = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

        while (cursor.moveToNext()) {
            val id = cursor.getLong(columnaId)
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            lista.add(FotoColeccion(uri, cursor.getLong(columnaFecha)))
        }
    }

    return lista
}

// Borra la foto de la galería. Devuelve true si se borró.
private fun eliminarFoto(contexto: Context, uri: Uri): Boolean {
    return try {
        contexto.contentResolver.delete(uri, null, null) > 0
    } catch (e: Exception) {
        false
    }
}

// Copia la imagen elegida dentro de la app para poder recuperarla al reabrir
private fun copiarReferencia(contexto: Context, origen: Uri): Uri? {
    return try {
        val destino = File(contexto.filesDir, "referencia_${System.currentTimeMillis()}.img")
        contexto.contentResolver.openInputStream(origen)?.use { entrada ->
            destino.outputStream().use { salida -> entrada.copyTo(salida) }
        } ?: return null

        // Se borran las referencias anteriores
        contexto.filesDir.listFiles { f -> f.name.startsWith("referencia_") && f != destino }
            ?.forEach { it.delete() }

        Uri.fromFile(destino)
    } catch (e: Exception) {
        null
    }
}