package com.sect.mobile.android.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Face
import com.sect.mobile.shared.designsystem.sectShapes
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.presentation.auth.AuthViewModel
import com.sect.mobile.shared.presentation.auth.AuthUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Biometric Setup — Configuration biométrique (post-login)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiometricSetupScreen(
    viewModel: AuthViewModel = koinViewModel(),
    onComplete: () -> Unit,
    onSkip: () -> Unit = {},
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var setupStep by remember { mutableStateOf(0) } // 0: intro, 1: authenticating, 2: success

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(spacing.ScreenPadding).widthIn(min = 320.dp, max = 400.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = palette.Surface),
            shape = sectShapes().Card,
            elevation = sectShadows().Card,
        ) {
            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapXl), horizontalAlignment = Alignment.CenterHorizontally) {
                when (setupStep) {
                    0 -> { // Intro
                        // Icon animé
                        Box(
                            modifier = Modifier.size(120.dp)
                                .graphicsLayer {
                                    scaleX = 1f; scaleY = 1f
                                }
                                .animateGraphicsLayer(
                                    animationSpec = motion.SavaneSpring,
                                    scaleX = 1f, scaleY = 1f,
                                )
                        ) {
                            Icon(
                                imageVector = if (isFaceIdAvailable()) Face else Fingerprint,
                                contentDescription = null,
                                tint = palette.Primary,
                                modifier = Modifier.size(120.dp),
                            )
                        }

                        Text("Connexion rapide", style = typo.HeadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = palette.OnSurface)
                        Text("Activez Face ID / Empreinte pour vous connecter instantanément", style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)

                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                            SectButton(text = "Activer", onClick = { setupStep = 1; viewModel.setupBiometric() }, modifier = Modifier.fillMaxWidth(), size = com.sect.mobile.android.ui.components.ButtonSize.Large)
                            TextButton(onClick = { onComplete() }) { Text("Plus tard", style = typo.LabelMedium, color = palette.Primary) }
                        }
                    }
                    1 -> { // Authenticating
                        ProgressIndicator(modifier = Modifier.size(64.dp), color = palette.Primary)
                        Text("Authentification biométrique...", style = typo.TitleMedium, color = palette.OnSurface)
                        Text("Scannez votre visage ou empreinte", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                    }
                    2 -> { // Success
                        Icon(CheckCircle, contentDescription = null, tint = palette.Success, modifier = Modifier.size(80.dp))
                        Text("Biométrique activé !", style = typo.HeadlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = palette.Success)
                        Text("Vous pourrez maintenant vous connecter sans mot de passe", style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        SectButton(text = "Continuer", onClick = onComplete, modifier = Modifier.fillMaxWidth(), size = com.sect.mobile.android.ui.components.ButtonSize.Large)
                    }
                }

                // Observe biometric result
                androidx.compose.runtime.LaunchedEffect(uiState) {
                    if (setupStep == 1) {
                        // Wait for biometric result via ViewModel event
                        // For now, simulate
                    }
                }
            }
        }
    }
}

// Helper pour détecter FaceID vs Fingerprint (simplifié)
@Composable
fun isFaceIdAvailable(): Boolean {
    // En réalité, utiliser BiometricAuth.isAvailable() depuis ViewModel
    // Ici fallback visuel
    return true // FaceID par défaut sur devices récents
}

/**
 * SECT Splash Screen — Écran de démarrage avec restauration session
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplashScreen(
    authState: AuthUiState,
    onNavigateToLogin: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToWebRedirect: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapXl)) {
            // Logo animé
            Box(
                modifier = Modifier.size(140.dp)
                    .graphicsLayer {
                        scaleX = 1f; scaleY = 1f; alpha = 1f
                    }
                    .animateGraphicsLayer(
                        animationSpec = motion.ScreenEnter,
                        scaleX = 1f, scaleY = 1f, alpha = 1f,
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "SECT",
                    tint = palette.Primary,
                    modifier = Modifier.size(140.dp),
                )
            }

            Text("SECT", style = typo.DisplaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = palette.Primary)
            Text("Système d'Évaluation Casse-Tête", style = typo.BodyLarge, color = palette.OnSurfaceVariant)

            SectKenteDivider(
                modifier = Modifier.width(200.dp),
                pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds,
            )

            // Loading indicator
            ProgressIndicator(color = palette.Primary)

            // Navigation basée sur authState
            androidx.compose.runtime.LaunchedEffect(authState) {
                when (authState) {
                    is AuthUiState.Authenticated -> onNavigateToDashboard()
                    is AuthUiState.RedirectToWeb -> onNavigateToWebRedirect()
                    is AuthUiState.Unauthenticated -> onNavigateToLogin()
                    is AuthUiState.RequiresPasswordChange -> onNavigateToDashboard() // ViewModel gère navigation
                    else -> Unit
                }
            }
        }
    }
}

/**
 * SECT Web Redirect — Pour ADMIN/RESPONSABLE (redirection vers web)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebRedirectScreen(
    userName: String,
    role: String,
    onBackToLogin: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()

    Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(spacing.ScreenPadding).widthIn(min = 320.dp, max = 400.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = palette.Surface),
            shape = sectShapes().Card,
            elevation = sectShadows().Card,
        ) {
            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapXl), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(80.dp))
                Text("Accès Administration", style = typo.HeadlineSmall, color = palette.OnSurface)
                Text("Bonjour $userName ($role)", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                Text("Cette interface est réservée à l'application mobile Étudiant/Enseignant.\nVeuillez utiliser l'interface web pour l'administration.", style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

                SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)

                SectButton(text = "Ouvrir l'interface web", onClick = {
                    // Ouvrir URL web
                    androidx.compose.ui.platform.LocalContext.current.let { ctx ->
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://sect.ftci.fr"))
                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(intent)
                    }
                }, modifier = Modifier.fillMaxWidth(), variant = com.sect.mobile.android.ui.components.ButtonVariant.FilledTonal, size = com.sect.mobile.android.ui.components.ButtonSize.Large)

                TextButton(onClick = onBackToLogin) { Text("Se déconnecter", style = typo.LabelMedium, color = palette.Error) }
            }
        }
    }
}