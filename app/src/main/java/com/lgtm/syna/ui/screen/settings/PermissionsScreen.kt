package com.lgtm.syna.ui.screen.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

private val ScreenTitleStyle = SynaType.HeadlineSm
private val BodyStyle = SynaType.BodyMd
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)
private val MonoMetaStyle = SynaType.LabelCodeMd.copy(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.2.sp,
)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)

private data class PermissionGroup(
    val label: String,
    val permissions: List<String>,
    val detail: String,
)

/**
 * Radio & permissions explainer (PLAN-ADDITIONS §7).
 *
 * It reads the permissions the Nearby transport already declares and reports
 * granted/missing via [NearbyPermissions.missing]. It never requests a
 * permission and never edits the manifest.
 */
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var missing by remember { mutableStateOf(NearbyPermissions.missing(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                missing = NearbyPermissions.missing(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val required = remember { NearbyPermissions.required() }
    val groups = remember(required) { permissionGroups(required) }
    val allGranted = missing.isEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        PermissionsHeader(onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = "Syna's local radio needs these Android permissions. They are read " +
                    "from the app manifest; this screen does not request new permissions.",
                style = BodyStyle,
                color = SynaTextLo,
            )

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(if (allGranted) SynaTealMuted else SynaAmber, CircleShape),
                )
                Text(
                    text = if (allGranted) {
                        "All required permissions granted"
                    } else {
                        "${missing.size} permission${if (missing.size == 1) "" else "s"} missing"
                    },
                    style = CaptionStyle,
                    color = SynaTextLo,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                groups.forEach { group ->
                    PermissionRow(
                        group = group,
                        granted = group.permissions.none { it in missing },
                    )
                }
            }

            Text(
                text = "This build runs the scripted fake transport, so permission state " +
                    "does not gate the fake network yet. When the real Nearby transport lands, " +
                    "missing permissions will stop discovery until they are granted.",
                style = CaptionStyle,
                color = SynaLost,
            )

            OpenSettingsButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }
                },
            )

            Text(
                text = "Syna only uses the permissions its transport declares. There is no " +
                    "camera, microphone or notification permission in this build.",
                style = CaptionStyle,
                color = SynaLost,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Header + rows
// ---------------------------------------------------------------------------

@Composable
private fun PermissionsHeader(onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
        }
        Spacer(Modifier.width(4.dp))
        Text(text = "Radio & permissions", style = ScreenTitleStyle, color = SynaTextHi)
    }
}

@Composable
private fun PermissionRow(group: PermissionGroup, granted: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(if (granted) SynaTealMuted else SynaAmber, CircleShape),
            )
            Column(Modifier.weight(1f)) {
                Text(text = group.label, style = LabelStyle, color = SynaTextHi)
                Text(
                    text = group.detail,
                    style = MonoMetaStyle,
                    color = SynaLost,
                    maxLines = 2,
                )
            }
            Text(
                text = if (granted) "Granted" else "Missing",
                style = CaptionStyle,
                color = if (granted) SynaTealMuted else SynaAmber,
            )
        }
    }
}

@Composable
private fun OpenSettingsButton(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SynaGlowBright)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Tune, size = 18.dp, tint = SynaOnBrightTeal)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Open app settings",
            style = LabelStyle,
            color = SynaOnBrightTeal,
        )
    }
}

// ---------------------------------------------------------------------------
// Permission mapping (manifest-declared permissions only)
// ---------------------------------------------------------------------------

private fun permissionGroups(required: List<String>): List<PermissionGroup> {
    val byLabel = linkedMapOf<String, MutableList<String>>()
    required.forEach { permission ->
        byLabel.getOrPut(labelFor(permission)) { mutableListOf() }.add(permission)
    }
    return byLabel.map { (label, permissions) ->
        PermissionGroup(label = label, permissions = permissions, detail = detailFor(label))
    }
}

private fun labelFor(permission: String): String = when (permission) {
    Manifest.permission.BLUETOOTH_SCAN,
    Manifest.permission.BLUETOOTH_ADVERTISE,
    Manifest.permission.BLUETOOTH_CONNECT,
    -> "Nearby devices"

    Manifest.permission.ACCESS_FINE_LOCATION -> "Precise location"
    Manifest.permission.ACCESS_COARSE_LOCATION -> "Approximate location"
    Manifest.permission.NEARBY_WIFI_DEVICES -> "Nearby Wi-Fi"
    else -> permission.substringAfterLast('.')
}

private fun detailFor(label: String): String = when (label) {
    "Nearby devices" -> "Find, connect to and exchange messages with Syna nodes in range."
    "Precise location" -> "Share your exact position with paired nodes."
    "Approximate location" -> "Required alongside precise location on Android 12+."
    "Nearby Wi-Fi" -> "Lets Nearby use Wi-Fi on Android 13+."
    else -> "Required by the Nearby transport."
}
