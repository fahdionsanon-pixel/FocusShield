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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusshield.app.ui.theme.ShieldBackground
import com.focusshield.app.ui.theme.ShieldBorder
import com.focusshield.app.ui.theme.ShieldGrayLight
import com.focusshield.app.ui.theme.ShieldGrayMuted
import com.focusshield.app.ui.theme.ShieldSurface
import com.focusshield.app.ui.theme.ShieldWhite

@Composable
fun PermissionsScreen(
    onContinue: () -> Unit,
    showContinueAlways: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(PermissionsHelper.checkStatus(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionsHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShieldBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "FOCUSSHIELD",
            style = MaterialTheme.typography.labelMedium,
            color = ShieldGrayMuted
        )

        Text(
            text = "Configuration du bouclier",
            style = MaterialTheme.typography.headlineLarge,
            color = ShieldWhite
        )

        Text(
            text = "Active ces 3 autorisations système pour intercepter TikTok instantanément et protéger ton attention.",
            style = MaterialTheme.typography.bodyMedium,
            color = ShieldGrayLight
        )

        Spacer(modifier = Modifier.height(4.dp))

        PermissionCard(
            title = "1. Service d'accessibilité",
            description = "Détecte l'ouverture de TikTok uniquement (sans lire le contenu de tes écrans).",
            isGranted = status.accessibilityEnabled,
            buttonLabel = "Ouvrir l'accessibilité",
            onClick = { PermissionsHelper.openAccessibilitySettings(context) }
        )

        PermissionCard(
            title = "2. Superposition d'écran",
            description = "Affiche l'écran de pause en noir et blanc instantanément par-dessus TikTok.",
            isGranted = status.overlayEnabled,
            buttonLabel = "Autoriser la superposition",
            onClick = { PermissionsHelper.openOverlaySettings(context) }
        )

        PermissionCard(
            title = "3. Exemption d'optimisation batterie",
            description = "Empêche Android de fermer FocusShield ou le minuteur de session en arrière-plan.",
            isGranted = status.batteryOptimizationIgnored,
            buttonLabel = "Désactiver l'optimisation",
            onClick = { PermissionsHelper.openBatteryOptimizationSettings(context) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (status.allGranted) {
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ShieldWhite,
                    contentColor = ShieldBackground
                )
            ) {
                Text(
                    text = "Accéder au tableau de bord",
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (showContinueAlways) {
            OutlinedButton(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ShieldBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldGrayLight)
            ) {
                Text(text = "Retour")
            }
        } else {
            OutlinedButton(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ShieldBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ShieldGrayLight)
            ) {
                Text(text = "Continuer plus tard")
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    isGranted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ShieldSurface),
        border = BorderStroke(1.dp, if (isGranted) ShieldWhite.copy(alpha = 0.35f) else ShieldBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ShieldWhite,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (isGranted) "Activé" else "À activer",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGranted) ShieldWhite else ShieldGrayMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = ShieldGrayLight
            )

            if (!isGranted) {
                Button(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShieldWhite,
                        contentColor = ShieldBackground
                    )
                ) {
                    Text(text = buttonLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
