package app.marlboroadvance.mpvex.ultra

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.marlboroadvance.mpvex.R
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import kotlinx.coroutines.delay

@Composable
fun GojoLoadingOverlay(
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF00E5FF),
    durationMillis: Int = 11_000,
    isLoading: Boolean = false,
    onFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    var gifReady by remember { mutableStateOf(false) }
    var progressValue by remember { mutableFloatStateOf(0f) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    // Safety fallback: agar decoder callback delay ho to 600ms baad timer start ho jaye
    LaunchedEffect(Unit) {
        delay(600L)
        if (!gifReady) {
            gifReady = true
        }
    }

    // GIF load hote hi exact 8 sec (frame-accurate monotonic timer) chalega
    LaunchedEffect(gifReady, durationMillis) {
        if (!gifReady) return@LaunchedEffect
        val totalNanos = durationMillis.coerceAtLeast(1_000).toLong() * 1_000_000L
        val startNanos = withFrameNanos { frameTime -> frameTime }
        progressValue = 0f

        while (true) {
            val nowNanos = withFrameNanos { frameTime -> frameTime }
            val elapsed = (nowNanos - startNanos).coerceAtLeast(0L)
            val fraction = (elapsed.toDouble() / totalNanos.toDouble()).toFloat().coerceIn(0f, 1f)
            progressValue = fraction
            if (elapsed >= totalNanos) break
        }

        progressValue = 1f
        // Ek frame wait taaki user 100% dekhe aur usi waqt GIF + overlay dono band ho jayein
        withFrameNanos { frameTime -> frameTime }
        currentOnFinished()
    }

    val percent = (progressValue * 100f).toInt().coerceIn(0, 100)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.gojo_dance)
                    .crossfade(false)
                    .build(),
                imageLoader = gifImageLoader,
                contentDescription = "Loading library",
                contentScale = ContentScale.Fit,
                onSuccess = { gifReady = true },
                onError = { gifReady = true },
                modifier = Modifier.size(200.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Fetching posters...",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { progressValue },
                color = accentColor,
                trackColor = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .width(200.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$percent%",
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
    }
}
