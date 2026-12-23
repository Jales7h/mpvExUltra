package app.marlboroadvance.mpvex.ultra

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    durationMillis: Int = 10_000,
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

    val currentIsLoading by rememberUpdatedState(isLoading)
    val currentOnFinished by rememberUpdatedState(onFinished)

    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val safeDuration = durationMillis.coerceAtLeast(1_000)
        progress.animateTo(
            targetValue = 0.99f,
            animationSpec = tween(
                durationMillis = (safeDuration - 100).coerceAtLeast(100),
                easing = LinearEasing
            )
        )
        // Agar background scan abhi chal raha ho to 99% par rukkar wait karega
        while (currentIsLoading) {
            delay(50L)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 100,
                easing = LinearEasing
            )
        )
        // 100% hit hote hi turant overlay close hoga (GIF extra dance nahi karega)
        currentOnFinished()
    }

    val percent = (progress.value * 100f).toInt().coerceIn(0, 100)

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
                progress = { progress.value },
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
