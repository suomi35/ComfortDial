package com.comfortdials.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfortdials.R
import com.comfortdials.model.DataSource
import com.comfortdials.model.DialTheme
import com.comfortdials.model.MeterConstants
import com.comfortdials.ui.preview.PreviewSamples
import com.comfortdials.ui.theme.MeterColors
import com.comfortdials.ui.theme.meterColors
import com.comfortdials.viewmodel.ComfortMeterUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ComfortMeterScreen(
    state: ComfortMeterUiState,
    colors: MeterColors,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onDataSourceSelected: (DataSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.pageBackgroundTop, colors.pageBackgroundBottom),
                    radius = 1200f,
                ),
            )
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
        Text(
            text = stringResource(R.string.heading_comfort_meter),
            color = colors.heading,
            fontFamily = FontFamily.Serif,
            fontSize = 18.sp,
            letterSpacing = 2.sp,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ComfortDial(
                tempF = state.displayTempF ?: MeterConstants.TEMP_MIN,
                humidity = state.displayHumidity ?: MeterConstants.HUMID_MIN,
                theme = state.theme,
                modifier = Modifier.fillMaxWidth(0.92f),
            )

            Stand(colors = colors, modifier = Modifier.offset(y = (-4).dp))
        }

        if (state.hasReading) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Text(
                    text = state.displayTempF?.let { stringResource(R.string.reading_temp_f, it) }
                        ?: stringResource(R.string.reading_temp_missing),
                    color = colors.reading,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                )
                Text(
                    text = state.displayHumidity?.let { stringResource(R.string.reading_humidity, it) }
                        ?: stringResource(R.string.reading_humidity_missing),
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
                text = stringResource(R.string.last_updated, formatUpdatedAt(millis)),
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

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(40.dp)
                .alpha(0.42f),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.settings_cd),
                tint = colors.muted,
                modifier = Modifier.size(22.dp),
            )
        }

        if (state.settingsOpen) {
            DataSourceSettingsDialog(
                currentSource = state.dataSource,
                colors = colors,
                onSourceSelected = onDataSourceSelected,
                onDismiss = onDismissSettings,
            )
        }
    }
}

@Composable
private fun Stand(colors: MeterColors, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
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
}

@Composable
private fun ComfortBadge(
    message: String,
    comfortable: Boolean,
    colors: MeterColors,
) {
    val background = if (comfortable) colors.badgeComfortBg else colors.badgeUncomfortBg
    val foreground = if (comfortable) colors.badgeComfortFg else colors.badgeUncomfortFg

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

@Composable
private fun formatUpdatedAt(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern(stringResource(R.string.time_updated_format))
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
}

@Preview(name = "Screen · waiting", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenWaitingPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.waiting(),
        colors = meterColors(DialTheme.Dark),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Screen · outside comfort (dark)", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenOutsideDarkPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.outsideComfortDark(),
        colors = meterColors(DialTheme.Dark),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Screen · in comfort (dark)", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenComfortDarkPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.inComfortDark(),
        colors = meterColors(DialTheme.Dark),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Screen · in comfort (light)", showBackground = true, backgroundColor = 0xFFF5F0E8, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenComfortLightPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.inComfortLight(),
        colors = meterColors(DialTheme.Light),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Screen · sensor error", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenErrorPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.sensorError(),
        colors = meterColors(DialTheme.Dark),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Screen · settings open", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 400, heightDp = 780)
@Composable
private fun ComfortMeterScreenSettingsPreview() {
    ComfortMeterScreen(
        state = PreviewSamples.outsideComfortDark().copy(settingsOpen = true),
        colors = meterColors(DialTheme.Dark),
        onOpenSettings = {},
        onDismissSettings = {},
        onDataSourceSelected = {},
    )
}

@Preview(name = "Stand · dark", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 160, heightDp = 120)
@Composable
private fun StandDarkPreview() {
    Stand(colors = meterColors(DialTheme.Dark))
}

@Preview(name = "Stand · light", showBackground = true, backgroundColor = 0xFFF5F0E8, widthDp = 160, heightDp = 120)
@Composable
private fun StandLightPreview() {
    Stand(colors = meterColors(DialTheme.Light))
}

@Preview(name = "Badge · comfort", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 220, heightDp = 48)
@Composable
private fun ComfortBadgeComfortPreview() {
    ComfortBadge(
        message = stringResource(R.string.comfort_in_zone),
        comfortable = true,
        colors = meterColors(DialTheme.Dark),
    )
}

@Preview(name = "Badge · outside comfort", showBackground = true, backgroundColor = 0xFF12100E, widthDp = 260, heightDp = 48)
@Composable
private fun ComfortBadgeOutsidePreview() {
    ComfortBadge(
        message = stringResource(R.string.comfort_outside_zone),
        comfortable = false,
        colors = meterColors(DialTheme.Dark),
    )
}
