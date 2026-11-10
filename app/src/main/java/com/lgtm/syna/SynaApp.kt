package com.lgtm.syna

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.lgtm.syna.ui.navigation.SynaNav

@Composable
fun SynaApp() {
    val container = remember { AppContainer() }
    SynaNav(container)
}
