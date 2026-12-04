package com.lgtm.syna

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.syna.ui.navigation.SynaNav

@Composable
fun SynaApp() {
    val context = LocalContext.current
    val container = remember { AppContainer(context.applicationContext) }
    val session by container.session.collectAsState(initial = AccountSession.Loading)

    // The fused GPS behind Map / Track needs a runtime location grant.
    val locationPermissions = remember {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val requestLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* denial is handled by the UI's no-fix state */ }

    LaunchedEffect(Unit) {
        val granted = locationPermissions.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (!granted) requestLocation.launch(locationPermissions)
    }

    SynaNav(container, session)
}
