package com.example.calqueo

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

// Zoom con el que aparece la imagen al cargarla (0.8 = 80%)
private const val ESCALA_INICIAL = 0.8f

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PantallaPrincipal()
                }
            }
        }
    }
}

@Composable
fun PantallaPrincipal() {
    var pantalla by remember { mutableStateOf("inicio") }
    var imagenUri by remember { mutableStateOf<Uri?>(null) }
    var transparencia by remember { mutableStateOf(1f) }
    var escala by remember { mutableStateOf(ESCALA_INICIAL) }
    var rotacion by remember { mutableStateOf(0f) }
    var desplazamientoX by remember { mutableStateOf(0f) }
    var desplazamientoY by remember { mutableStateOf(0f) }
    var bloqueada by remember { mutableStateOf(false) }

    val selectorGaleria = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            imagenUri = uri
            transparencia = 1f
            escala = ESCALA_INICIAL
            rotacion = 0f
            desplazamientoX = 0f
            desplazamientoY = 0f
            bloqueada = false
            pantalla = "calqueo"
        }
    }

    fun volverAlInicio() {
        imagenUri = null
        transparencia = 1f
        escala = ESCALA_INICIAL
        rotacion = 0f
        desplazamientoX = 0f
        desplazamientoY = 0f
        bloqueada = false
        pantalla = "inicio"
    }

    if (pantalla == "inicio") {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Button(onClick = { selectorGaleria.launch("image/*") }) {
                Text("Elegir imagen de la galería")
            }
        }
    } else {
        PantallaCalqueo(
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
            onVolver = { volverAlInicio() }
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
    onVolver: () -> Unit
) {
    var permisoCamaraConcedido by remember { mutableStateOf(false) }
    var camara by remember { mutableStateOf<Camera?>(null) }
    var proveedor by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var flashEncendido by remember { mutableStateOf(false) }

    val contexto = LocalContext.current
    val dueñoDelCicloDeVida = LocalLifecycleOwner.current

    // Solo mostramos el botón de flash si el teléfono tiene flash
    val tieneFlash = camara?.cameraInfo?.hasFlashUnit() == true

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

        // Botón atrás
        IconButton(
            onClick = onVolver,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 32.dp, start = 16.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
        ) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Volver al inicio", tint = Color.White)
        }

        // Botones de herramienta (derecha, en columna)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IconButton(
                onClick = onToggleBloqueo,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.4f))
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
                            if (flashEncendido) Color.White.copy(alpha = 0.4f)
                            else Color.Black.copy(alpha = 0.4f)
                        )
                ) {
                    Icon(
                        if (flashEncendido) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Flash",
                        tint = if (flashEncendido) Color.Black else Color.White
                    )
                }
            }
        }

        // Slider de transparencia (abajo)
        Slider(
            value = transparencia,
            onValueChange = onTransparenciaChange,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(24.dp)
        )
    }
}