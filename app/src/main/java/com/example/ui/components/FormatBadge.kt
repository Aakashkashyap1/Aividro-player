package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaFormat
import com.example.ui.theme.BadgeAvi
import com.example.ui.theme.BadgeDvd
import com.example.ui.theme.BadgeHls
import com.example.ui.theme.BadgeMkv
import com.example.ui.theme.BadgeMp4
import com.example.ui.theme.BadgeRtsp
import com.example.ui.theme.LiveEmerald

@Composable
fun formatAccentColor(format: MediaFormat): Color = when (format) {
    MediaFormat.RTSP -> BadgeRtsp
    MediaFormat.AVI -> BadgeAvi
    MediaFormat.DVD -> BadgeDvd
    MediaFormat.HLS, MediaFormat.DASH -> BadgeHls
    MediaFormat.MKV, MediaFormat.MPEG_TS -> BadgeMkv
    MediaFormat.MP4, MediaFormat.WEBM, MediaFormat.MOV, MediaFormat.FLV, MediaFormat.OTHER -> BadgeMp4
}

@Composable
fun FormatBadge(
    format: MediaFormat,
    modifier: Modifier = Modifier,
    isLive: Boolean = false
) {
    val accent = formatAccentColor(format)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isLive) {
            LivePulseDot(sizeDp = 6)
        }
        Text(
            text = if (isLive && format == MediaFormat.RTSP) "CCTV · RTSP" else format.label,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
fun LivePulseDot(
    sizeDp: Int = 8,
    color: Color = LiveEmerald
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun MediaPosterImage(
    posterKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val drawableRes = when (posterKey) {
        "cctv" -> R.drawable.img_cctv_lobby_1797780753618
        "harbor" -> R.drawable.img_dvd_archive_1797780756169
        else -> R.drawable.img_hero_cinema_1797780752515
    }
    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                        )
                    )
                )
        )
    }
}
