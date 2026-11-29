package com.focusshield.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusshield.app.data.DailyMetrics
import com.focusshield.app.data.PersistedShieldState
import com.focusshield.app.data.ShieldState
import com.focusshield.app.service.OverlayManager
import com.focusshield.app.ui.theme.ShieldBackground
import com.focusshield.app.ui.theme.ShieldBorder
import com.focusshield.app.ui.theme.ShieldGrayLight
import com.focusshield.app.ui.theme.ShieldGrayMuted
import com.focusshield.app.ui.theme.ShieldSurface
import com.focusshield.app.ui.theme.ShieldWhite
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    metrics: DailyMetrics,
    shieldState: PersistedShieldState,
    permissionsStatus: PermissionsStatus,
    onOpenLNReader: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onOpenPermissions: () -> Unit,
    onRefreshState: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(shieldState.state, shieldState.expiresAtMillis, shieldState.sessionPaused) {
        val isTickingSession =
            shieldState.state == ShieldState.SESSION_ALLOWED && !shieldState.sessionPaused
        val isTickingCooldown = shieldState.state == ShieldState.COOLDOWN_LOCKED

        while (isTickingSession || isTickingCooldown) {
            nowMillis = System.currentTimeMillis()
            if (shieldState.expiresAtMillis in 1..nowMillis) {
                onRefreshState()
                break
            }
            delay(1000L)
        }
    }

    val remaining = shieldState.remainingMillis(nowMillis)
    val (statusLabel, statusSubtext) = when {
        !permissionsStatus.allGranted -> {
            "Incomplet" to "Autorisations requises pour activer le bouclier"
        }

        shieldState.state == ShieldState.SESSION_ALLOWED && shieldState.sessionPaused && remaining > 0L -> {
            "En pause" to "Temps restant : ${OverlayManager.formatDuration(remaining)} (reprend sur TikTok)"
        }

        shieldState.state == ShieldState.SESSION_ALLOWED && remaining > 0L -> {
            "En session" to "Temps restant : ${OverlayManager.formatDuration(remaining)}"
        }

        shieldState.state == ShieldState.COOLDOWN_LOCKED && remaining > 0L -> {
            "En cooldown" to "Déblocage dans : ${OverlayManager.formatDuration(remaining)}"
        }

        else -> {
            "Actif" to "Interception TikTok prête"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "FOCUSSHIELD",
            style = MaterialTheme.typography.labelMedium,
            color = ShieldGrayMuted
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ShieldSurface),
            border = BorderStroke(1.dp, ShieldBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ÉTAT DU BOUCLIER",
                    style = MaterialTheme.typography.labelMedium,
                    color = ShieldGrayMuted
                )
                Text(
                    text = statusLabel,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = ShieldWhite
                )
                Text(
                    text = statusSubtext,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShieldGrayLight,
                    fontFamily = if (remaining > 0L) FontFamily.Monospace else FontFamily.Default
                )

                if (!permissionsStatus.allGranted) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenPermissions,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ShieldWhite),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldWhite)
                    ) {
                        Text(text = "Activer les permissions")
                    }
                }
            }
        }

        Text(
            text = "AUJOURD'HUI",
            style = MaterialTheme.typography.labelMedium,
            color = ShieldGrayMuted
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                value = metrics.redirectedReadingCount.toString(),
                label = "Redirections\nLNReader",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                value = metrics.closedTikTokCount.toString(),
                label = "TikTok\névités",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                value = metrics.bypassedCount.toString(),
                label = "Ouvertures\nautorisées",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                value = "${metrics.focusMinutes} min",
                label = "Minutes\nde focus",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onOpenLNReader,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ShieldWhite,
                contentColor = ShieldBackground
            )
        ) {
            Text(
                text = "Ouvrir LNReader",
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }

        OutlinedButton(
            onClick = onOpenFocusMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ShieldWhite),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldWhite)
        ) {
            Text(
                text = "Mode Focus",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
private fun MetricCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ShieldSurface),
        border = BorderStroke(1.dp, ShieldBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = ShieldWhite
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = ShieldGrayLight
            )
        }
    }
}
