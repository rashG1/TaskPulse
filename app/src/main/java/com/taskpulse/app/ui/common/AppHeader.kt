package com.taskpulse.app.ui.common

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding

/** App title bar: pulse mark, name, subtitle, and the phone model / Android version. */
@Composable
fun AppHeader() {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulseMark()
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TaskPulse",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Background task timing experiment",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.8f)
                )
            }
            DeviceChip()
        }
    }
}

/** A small heartbeat line drawn in the header's text colour. */
@Composable
private fun PulseMark() {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(32.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.6f)
            lineTo(w * 0.30f, h * 0.6f)
            lineTo(w * 0.42f, h * 0.15f)
            lineTo(w * 0.56f, h * 0.90f)
            lineTo(w * 0.68f, h * 0.6f)
            lineTo(w, h * 0.6f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** Shows which phone the app is running on, so screenshots and the demo say it. */
@Composable
private fun DeviceChip() {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = LocalContentColor.current.copy(alpha = 0.15f),
        contentColor = LocalContentColor.current
    ) {
        Text(
            text = "${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE}",
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
