package com.focusshield.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusshield.app.data.ShieldSettings
import com.focusshield.app.service.DetectedReadingApp
import com.focusshield.app.service.ReadingRedirector
import com.focusshield.app.ui.theme.ShieldBackground
import com.focusshield.app.ui.theme.ShieldBorder
import com.focusshield.app.ui.theme.ShieldGrayLight
import com.focusshield.app.ui.theme.ShieldGrayMuted
import com.focusshield.app.ui.theme.ShieldSurface
import com.focusshield.app.ui.theme.ShieldWhite
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: ShieldSettings,
    detectedReadingApp: DetectedReadingApp?,
    installedApps: List<DetectedReadingApp>,
    onLoadInstalledApps: () -> Unit,
    onSelectReadingPackage: (String) -> Unit,
    onTestLaunchLNReader: () -> Unit,
    onFrictionChange: (Int) -> Unit,
    onSessionChange: (Int) -> Unit,
    onCooldownChange: (Int) -> Unit,
    onOpenPermissions: () -> Unit
) {
    var showAppPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "PARAMÈTRES",
            style = MaterialTheme.typography.labelMedium,
            color = ShieldGrayMuted
        )

        Text(
            text = "Redirection Lecture",
            style = MaterialTheme.typography.headlineSmall,
            color = ShieldWhite
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ShieldSurface),
            border = BorderStroke(1.dp, ShieldBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detectedReadingApp?.label ?: "LNReader",
                            style = MaterialTheme.typography.titleMedium,
                            color = ShieldWhite
                        )
                        Text(
                            text = detectedReadingApp?.packageName
                                ?: ReadingRedirector.DEFAULT_LNREADER_PACKAGE,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ShieldGrayMuted,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = if (detectedReadingApp != null) "Détectée" else "Introuvable",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (detectedReadingApp != null) ShieldWhite else ShieldGrayMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = onTestLaunchLNReader,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShieldWhite,
                        contentColor = ShieldBackground
                    )
                ) {
                    Text(
                        text = "Tester l'ouverture de LNReader",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        onLoadInstalledApps()
                        showAppPicker = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ShieldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldWhite)
                ) {
                    Text(text = "Choisir une autre application")
                }

                if (settings.customReadingPackage.isNotBlank()) {
                    TextButton(
                        onClick = { onSelectReadingPackage("") },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = "Réinitialiser sur LNReader (auto)",
                            color = ShieldGrayLight
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Règles de blocage",
            style = MaterialTheme.typography.headlineSmall,
            color = ShieldWhite
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ShieldSurface),
            border = BorderStroke(1.dp, ShieldBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                RuleSliderRow(
                    title = "Durée de friction",
                    valueLabel = "${settings.frictionDurationSec} s",
                    value = settings.frictionDurationSec.toFloat(),
                    valueRange = ShieldSettings.MIN_FRICTION_SEC.toFloat()..
                        ShieldSettings.MAX_FRICTION_SEC.toFloat(),
                    steps = (ShieldSettings.MAX_FRICTION_SEC - ShieldSettings.MIN_FRICTION_SEC) - 1,
                    onValueChange = { onFrictionChange(it.roundToInt()) }
                )

                HorizontalDivider(color = ShieldBorder)

                RuleSliderRow(
                    title = "Durée de session autorisée",
                    valueLabel = "${settings.sessionDurationMin} min",
                    value = settings.sessionDurationMin.toFloat(),
                    valueRange = ShieldSettings.MIN_SESSION_MIN.toFloat()..
                        ShieldSettings.MAX_SESSION_MIN.toFloat(),
                    steps = (ShieldSettings.MAX_SESSION_MIN - ShieldSettings.MIN_SESSION_MIN) - 1,
                    onValueChange = { onSessionChange(it.roundToInt()) }
                )

                HorizontalDivider(color = ShieldBorder)

                RuleSliderRow(
                    title = "Durée de cooldown",
                    valueLabel = "${settings.cooldownDurationMin} min",
                    value = settings.cooldownDurationMin.toFloat(),
                    valueRange = ShieldSettings.MIN_COOLDOWN_MIN.toFloat()..
                        ShieldSettings.MAX_COOLDOWN_MIN.toFloat(),
                    steps = ((ShieldSettings.MAX_COOLDOWN_MIN - ShieldSettings.MIN_COOLDOWN_MIN) / 5) - 1,
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5)
                            .coerceIn(ShieldSettings.MIN_COOLDOWN_MIN, ShieldSettings.MAX_COOLDOWN_MIN)
                        onCooldownChange(snapped)
                    }
                )
            }
        }

        OutlinedButton(
            onClick = onOpenPermissions,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ShieldBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldGrayLight)
        ) {
            Text(text = "Vérifier les permissions système")
        }
    }

    if (showAppPicker) {
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = ShieldSurface,
            titleContentColor = ShieldWhite,
            textContentColor = ShieldGrayLight,
            title = { Text("Sélectionner l'application de lecture") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectReadingPackage("")
                                    showAppPicker = false
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = "Automatique (LNReader)",
                                color = ShieldWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = ReadingRedirector.DEFAULT_LNREADER_PACKAGE,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ShieldGrayMuted
                            )
                        }
                        HorizontalDivider(color = ShieldBorder)
                    }

                    items(installedApps, key = { it.packageName }) { app ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectReadingPackage(app.packageName)
                                    showAppPicker = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = app.label,
                                color = ShieldWhite,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ShieldGrayMuted,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        HorizontalDivider(color = ShieldBorder)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) {
                    Text("Fermer", color = ShieldWhite)
                }
            }
        )
    }
}

@Composable
private fun RuleSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ShieldWhite
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.titleMedium,
                color = ShieldWhite,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps.coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = ShieldWhite,
                activeTrackColor = ShieldWhite,
                inactiveTrackColor = ShieldBorder,
                activeTickColor = ShieldBackground,
                inactiveTickColor = ShieldGrayMuted
            )
        )
    }
}
