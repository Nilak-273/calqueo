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
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PantallaGaleria()
                }
            }
        }
    }
}

@Composable
fun PantallaGaleria() {
    var imagenUri by remember { mutableStateOf<Uri?>(null) }
    var transparencia by remember { mutableStateOf(1f) }
    var escala by remember { mutableStateOf(1f) }
    var desplazamientoX by remember { mutableStateOf(0f) }
    var desplazamientoY by remember { mutableStateOf(0f) }
    var bloqueada by remember { mutableStateOf(false) }
    var permisoCamaraConcedido by remember { mutableStateOf(false) }

    val contexto = LocalContext.current
    val dueñoDelCicloDeVida = LocalLifecycleOwner.current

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

    val selectorGaleria = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        imagenUri = uri
        transparencia = 1f
        escala = 1f
        desplazamientoX = 0f
        desplazamientoY = 0f
        bloqueada = false
    }

    val bitmap = imagenUri?.let { uri ->
        remember(uri) {
            contexto.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }
    }

    val estadoTransformable = rememberTransformableState { cambioEscala, cambioDesplazamiento, _ ->
        escala *= cambioEscala
        desplazamientoX += cambioDesplazamiento.x
        desplazamientoY += cambioDesplazamiento.y
    }

    Box(modifier = Modifier.fillMaxSize()) {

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
                        proveedorCamara.bindToLifecycle(
                            dueñoDelCicloDeVida,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview
                        )
                    }, ContextCompat.getMainExecutor(ctx))
                    vistaPrevia
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Button(onClick = { selectorGaleria.launch("image/*") }) {
                Text("Elegir imagen de la galería")
            }

            Spacer(modifier = Modifier.height(8.dp))

            bitmap?.let {
                Slider(
                    value = transparencia,
                    onValueChange = { transparencia = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(onClick = { bloqueada = !bloqueada }) {
                    Text(if (bloqueada) "Desbloquear" else "Bloquear")
                }

                var modificadorImagen = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .alpha(transparencia)
                    .graphicsLayer(
                        scaleX = escala,
                        scaleY = escala,
                        translationX = desplazamientoX,
                        translationY = desplazamientoY
                    )

                if (!bloqueada) {
                    modificadorImagen = modificadorImagen.transformable(estadoTransformable)
                }

                Image(
                    bitmap = it,
                    contentDescription = "Imagen seleccionada",
                    modifier = modificadorImagen
                )
            }
        }
    }
}