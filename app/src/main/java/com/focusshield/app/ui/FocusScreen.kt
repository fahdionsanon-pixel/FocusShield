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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusshield.app.ui.theme.ShieldBackground
import com.focusshield.app.ui.theme.ShieldBorder
import com.focusshield.app.ui.theme.ShieldGrayLight
import com.focusshield.app.ui.theme.ShieldGrayMuted
import com.focusshield.app.ui.theme.ShieldSurface
import com.focusshield.app.ui.theme.ShieldWhite
import com.focusshield.app.ui.viewmodel.FocusTimerUiState
import java.util.Locale

@Composable
fun FocusScreen(
    timerState: FocusTimerUiState,
    onSelectDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onAbandon: () -> Unit
) {
    val presets = listOf(15, 25, 45)
    val minutes = timerState.remainingSeconds / 60
    val seconds = timerState.remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldBackground)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "MODE FOCUS",
                style = MaterialTheme.typography.labelMedium,
                color = ShieldGrayMuted
            )
            Text(
                text = "Concentration profonde",
                style = MaterialTheme.typography.headlineLarge,
                color = ShieldWhite
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = formatted,
                fontSize = 68.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = ShieldWhite
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presets.forEach { presetMin ->
                    val selected = timerState.selectedDurationMin == presetMin
                    OutlinedButton(
                        onClick = { onSelectDuration(presetMin) },
                        enabled = !timerState.isRunning,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) ShieldWhite else ShieldBorder
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) ShieldWhite else ShieldSurface,
                            contentColor = if (selected) ShieldBackground else ShieldWhite,
                            disabledContainerColor = if (selected) {
                                ShieldWhite.copy(alpha = 0.7f)
                            } else {
                                ShieldSurface
                            },
                            disabledContentColor = if (selected) ShieldBackground else ShieldGrayMuted
                        )
                    ) {
                        Text(
                            text = "$presetMin min",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            timerState.lastSessionMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShieldGrayLight
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!timerState.isRunning) {
                Button(
                    onClick = onStart,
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
                        text = "Démarrer",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onAbandon,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ShieldWhite),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldWhite)
                ) {
                    Text(
                        text = "Abandonner",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
