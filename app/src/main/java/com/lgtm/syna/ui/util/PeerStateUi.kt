package com.lgtm.syna.ui.util

import androidx.compose.ui.graphics.Color
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaLost

/** Single source of truth for the PeerState -> color mapping. */
fun peerStateColor(state: PeerState): Color = when (state) {
    PeerState.SECURED -> SynaGlow
    PeerState.CONNECTING -> SynaBlue
    PeerState.DISCOVERED -> SynaAmber
    PeerState.NOT_MUTUAL -> SynaDanger
    PeerState.LOST -> SynaLost
}
