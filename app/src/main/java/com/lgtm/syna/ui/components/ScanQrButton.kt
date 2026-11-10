package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.lgtm.syna.ui.theme.SynaTheme

/** Placeholder: wire to the QR scanner (ZXing / ML Kit) in W2. */
@Composable
fun ScanQrButton(modifier: Modifier = Modifier) {
    Button(onClick = { /* TODO(W2): launch the QR scanner */ }, modifier = modifier) {
        Text("Scan a friend's QR")
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanQrButtonPreview() {
    SynaTheme { ScanQrButton(modifier = Modifier.fillMaxWidth()) }
}
