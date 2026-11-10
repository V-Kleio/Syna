package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme

/** Big number + unit + caption, for distance and bearing readouts. */
@Composable
fun StatReadout(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SynaTextLo)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = SynaTextHi,
            )
            if (unit != null) {
                Text(
                    unit,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SynaTextLo,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatReadoutPreview() {
    SynaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StatReadout(label = "Distance", value = "84", unit = "m")
            StatReadout(label = "Bearing", value = "042°")
        }
    }
}
