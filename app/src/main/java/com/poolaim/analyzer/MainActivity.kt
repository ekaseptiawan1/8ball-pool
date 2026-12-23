package com.poolaim.analyzer

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { ScreenshotHome() } }
    }
}

@Composable
private fun ScreenshotHome() {
    val context = LocalContext.current
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var message by remember { mutableStateOf("Pilih screenshot meja dari galeri untuk memulai.") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedUri = uri
        if (uri == null) message = "Tidak ada gambar yang dipilih."
    }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri ?: return@LaunchedEffect
        message = "Memuat screenshot…"
        val decoded = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
        bitmap = decoded
        message = if (decoded == null) "Gambar tidak dapat dibuka." else "Screenshot berhasil dimuat."
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101A17)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("POOL AIM ANALYZER", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text("Alat belajar geometri bidikan dari screenshot", color = Color(0xFFB8C8C0))
        Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text("Pilih screenshot")
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Screenshot meja biliar",
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                "Screenshot akan tampil di area ini.",
                color = Color.White,
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1D332B), RoundedCornerShape(12.dp)).padding(32.dp)
            )
        }
        Text(message, color = Color(0xFFB8C8C0))
        Text(
            "Versi awal hanya mengimpor dan meninjau gambar. Penanda bola serta garis latihan akan ditambahkan berikutnya.",
            color = Color(0xFFB8C8C0),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
