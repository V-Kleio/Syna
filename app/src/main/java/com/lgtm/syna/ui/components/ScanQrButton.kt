package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTheme

/**
 * Placeholder: wire to the QR scanner (ZXing / ML Kit) in W2. The single TODO
 * lives here; callers only style the button and optionally supply an action.
 */
@Composable
fun ScanQrButton(
    modifier: Modifier = Modifier,
    text: String = "Scan a friend's QR",
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = SynaSurfaceHigh,
    contentColor: Color = SynaTextHi,
) {
    Button(
        onClick = {
            onClick?.invoke()
            // TODO(W2): launch the QR scanner when the camera flow lands.
        },
        modifier = modifier,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanQrButtonPreview() {
    SynaTheme { ScanQrButton(modifier = Modifier.fillMaxWidth()) }
}
