package com.comfortdials.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfortdials.R
import com.comfortdials.model.DataSource
import com.comfortdials.ui.theme.MeterColors

@Composable
fun DataSourceSettingsDialog(
    currentSource: DataSource,
    colors: MeterColors,
    onSourceSelected: (DataSource) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_title),
                color = colors.heading,
                fontFamily = FontFamily.Serif,
            )
        },
        text = {
            Column {
                DataSourceOption(
                    title = stringResource(R.string.settings_data_source_device),
                    description = stringResource(R.string.settings_data_source_device_description),
                    selected = currentSource == DataSource.Device,
                    colors = colors,
                    onClick = { onSourceSelected(DataSource.Device) },
                )
                DataSourceOption(
                    title = stringResource(R.string.settings_data_source_location),
                    description = stringResource(R.string.settings_data_source_location_description),
                    selected = currentSource == DataSource.Location,
                    colors = colors,
                    onClick = { onSourceSelected(DataSource.Location) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_close),
                    color = colors.heading,
                    fontFamily = FontFamily.Serif,
                )
            }
        },
        containerColor = colors.face,
        titleContentColor = colors.heading,
        textContentColor = colors.ink,
    )
}

@Composable
private fun DataSourceOption(
    title: String,
    description: String,
    selected: Boolean,
    colors: MeterColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.heading,
                unselectedColor = colors.muted,
            ),
        )
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(
                text = title,
                color = colors.ink,
                fontFamily = FontFamily.Serif,
                fontSize = 15.sp,
            )
            Text(
                text = description,
                color = colors.muted,
                fontFamily = FontFamily.Serif,
                fontSize = 12.sp,
            )
        }
    }
}
