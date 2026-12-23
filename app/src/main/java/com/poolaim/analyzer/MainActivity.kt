package com.poolaim.analyzer

import android.graphics.Bitmap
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlin.math.PI
import kotlin.math.sqrt

data class BallCandidate(val x: Float, val y: Float, val radius: Float, val confidence: Float)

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
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var candidates by remember { mutableStateOf<List<BallCandidate>>(emptyList()) }
    var message by remember { mutableStateOf("Pilih screenshot meja untuk memulai.") }
    var analyzing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedUri = uri
        candidates = emptyList()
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
        modifier = Modifier.fillMaxSize().background(Color(0xFF101A17)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("POOL AIM ANALYZER", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text("Analisis screenshot untuk latihan geometri biliar", color = Color(0xFFB8C8C0))
        Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text("Pilih screenshot")
        }
        bitmap?.let { image ->
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Screenshot meja biliar",
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp),
                contentScale = ContentScale.Fit
            )
            Button(
                enabled = !analyzing,
                onClick = {
                    analyzing = true
                    message = "Mendeteksi kandidat bola…"
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (analyzing) "Menganalisis…" else "Deteksi & koreksi otomatis") }

            LaunchedEffect(analyzing) {
                if (analyzing) {
                    val result = withContext(Dispatchers.Default) { detectBallCandidates(image) }
                    candidates = result
                    message = if (result.isEmpty()) {
                        "Belum menemukan kandidat bola. Coba screenshot dengan meja terlihat jelas."
                    } else {
                        "Ditemukan ${result.size} kandidat. Periksa hasilnya sebelum digunakan."
                    }
                    analyzing = false
                }
            }
        }
        Text(message, color = Color(0xFFB8C8C0))
        if (candidates.isNotEmpty()) {
            Text("Kandidat bola (koordinat relatif)", color = Color.White, style = MaterialTheme.typography.titleMedium)
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(candidates) { ball ->
                    Text(
                        "X ${(ball.x * 100).toInt()}% · Y ${(ball.y * 100).toInt()}% · keyakinan ${(ball.confidence * 100).toInt()}%",
                        color = Color(0xFFE1EEE8),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                }
            }
        }
        Text(
            "Deteksi awal bersifat perkiraan berbasis warna dan bentuk. Hasil harus diperiksa; pantulan dan lintasan belum dihitung.",
            color = Color(0xFFB8C8C0),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * Lightweight screenshot heuristic: finds compact, roughly round, non-table-color
 * regions in the central play area. Coordinates are normalized to the source bitmap.
 * It is intentionally a candidate finder, not a guaranteed ball classifier.
 */
private fun detectBallCandidates(source: Bitmap): List<BallCandidate> {
    val maxSide = 640
    val scale = minOf(1f, maxSide.toFloat() / maxOf(source.width, source.height))
    val w = (source.width * scale).toInt().coerceAtLeast(1)
    val h = (source.height * scale).toInt().coerceAtLeast(1)
    val image = Bitmap.createScaledBitmap(source, w, h, true)
    val pixels = IntArray(w * h)
    image.getPixels(pixels, 0, w, 0, 0, w, h)
    val visited = BooleanArray(w * h)
    val candidates = mutableListOf<BallCandidate>()
    val queue = IntArray(w * h)
    val minX = (w * 0.08f).toInt()
    val maxX = (w * 0.92f).toInt()
    val minY = (h * 0.12f).toInt()
    val maxY = (h * 0.90f).toInt()

    fun isBallLike(color: Int): Boolean {
        val r = (color shr 16) and 255
        val g = (color shr 8) and 255
        val b = color and 255
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val saturation = max - min
        val tableGreen = g > r * 1.12 && g > b * 1.08 && g > 45
        val brightNeutral = min > 155 && saturation < 75
        val vividNonGreen = saturation > 65 && !tableGreen && max > 90
        return brightNeutral || vividNonGreen
    }

    for (y in minY until maxY) {
        for (x in minX until maxX) {
            val start = y * w + x
            if (visited[start] || !isBallLike(pixels[start])) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true
            var left = x; var right = x; var top = y; var bottom = y
            var sumX = 0L; var sumY = 0L; var count = 0
            while (head < tail) {
                val index = queue[head++]
                val px = index % w
                val py = index / w
                count++
                sumX += px; sumY += py
                left = minOf(left, px); right = maxOf(right, px)
                top = minOf(top, py); bottom = maxOf(bottom, py)
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = px + dx; val ny = py + dy
                    if (nx !in minX until maxX || ny !in minY until maxY) continue
                    val ni = ny * w + nx
                    if (!visited[ni] && isBallLike(pixels[ni])) {
                        visited[ni] = true
                        if (tail < queue.size) queue[tail++] = ni
                    }
                }
            }
            val bw = right - left + 1
            val bh = bottom - top + 1
            val area = bw * bh
            val aspect = bw.toFloat() / bh.coerceAtLeast(1)
            val fill = count.toFloat() / area.coerceAtLeast(1)
            if (count in 18..1800 && aspect in 0.62f..1.6f && fill > 0.18f) {
                val circularity = minOf(aspect, 1f / aspect)
                val compactness = (fill / 0.75f).coerceIn(0f, 1f)
                val confidence = (0.55f * circularity + 0.45f * compactness).coerceIn(0f, 1f)
                candidates.add(
                    BallCandidate(
                        x = (sumX.toFloat() / count) / w,
                        y = (sumY.toFloat() / count) / h,
                        radius = sqrt(count / PI).toFloat() / maxOf(w, h),
                        confidence = confidence
                    )
                )
            }
        }
    }
    return candidates.sortedByDescending { it.confidence }.take(30)
}
