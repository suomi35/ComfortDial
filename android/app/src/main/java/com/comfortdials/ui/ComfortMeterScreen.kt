package com.comfortdials.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.ui.theme.MeterColors
import com.comfortdials.viewmodel.ComfortMeterUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ComfortMeterScreen(
    state: ComfortMeterUiState,
    colors: MeterColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.pageBackgroundTop, colors.pageBackgroundBottom),
                    radius = 1200f,
                ),
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "COMFORT METER",
            color = colors.heading,
            fontFamily = FontFamily.Serif,
            fontSize = 18.sp,
            letterSpacing = 2.sp,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ComfortDial(
                tempF = state.displayTempF ?: MeterConstants.tempMin,
                humidity = state.displayHumidity ?: MeterConstants.humidMin,
                theme = state.theme,
                modifier = Modifier.fillMaxWidth(0.92f),
            )

            Stand(colors = colors)
        }

        if (state.hasReading) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Text(
                    text = "${state.displayTempF?.let { "%.1f".format(it) } ?: "--"} °F",
                    color = colors.reading,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                )
                Text(
                    text = "${state.displayHumidity?.let { "%.0f".format(it) } ?: "--"} % RH",
                    color = colors.reading,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        state.comfortMessage?.let { message ->
            ComfortBadge(
                message = message,
                comfortable = state.comfortable == true,
                colors = colors,
            )
        }

        state.statusMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                color = if (state.isError) colors.error else colors.status,
                fontFamily = FontFamily.Serif,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }

        state.updatedAtMillis?.let { millis ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Last updated ${formatUpdatedAt(millis)}",
                color = colors.updated,
                fontFamily = FontFamily.Serif,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp,
            )
        }

        if (state.sensorSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.sensorSummary,
                color = colors.updated,
                fontFamily = FontFamily.Serif,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Stand(colors: MeterColors) {
    Box(
        modifier = Modifier
            .width(8.dp)
            .height(56.dp)
            .shadow(6.dp, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp), clip = false)
            .background(
                Brush.horizontalGradient(listOf(colors.brassDark, colors.brassLight, colors.brassDark)),
                RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp),
            ),
    )
    Box(
        modifier = Modifier
            .width(120.dp)
            .height(10.dp)
            .shadow(4.dp, RoundedCornerShape(5.dp), clip = false)
            .background(
                Brush.verticalGradient(listOf(colors.brassLight, colors.brassDark)),
                RoundedCornerShape(5.dp),
            ),
    )
}

@Composable
private fun ComfortBadge(
    message: String,
    comfortable: Boolean,
    colors: MeterColors,
) {
    val background = if (comfortable) colors.badgeComfortBg else colors.badgeUncomfortBg
    val foreground = if (comfortable) colors.badgeComfortFg else colors.badgeUncomfortFg
    val border = if (comfortable) colors.badgeComfortBorder else colors.badgeUncomfortBorder

    Text(
        text = message.uppercase(),
        modifier = Modifier
            .background(background, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = foreground,
        fontFamily = FontFamily.Serif,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
    )
}

private fun formatUpdatedAt(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
}
