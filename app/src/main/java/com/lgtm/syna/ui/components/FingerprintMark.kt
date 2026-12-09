package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lgtm.syna.R
import com.lgtm.syna.ui.theme.SynaTextHi

/** Standard Material fingerprint mark, tinted to the current surface. */
@Composable
fun FingerprintMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = SynaTextHi,
) {
    Icon(
        painter = painterResource(R.drawable.ic_fingerprint),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}
