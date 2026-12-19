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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.sect.mobile.shared.designsystem.sectShapes
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.presentation.auth.AuthViewModel
import com.sect.mobile.shared.presentation.auth.AuthUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Login Screen — Écran de connexion unifié
 *
 * Features :
 * - Email ou matricule + mot de passe
 * - Afficher/masquer mot de passe
 * - Remember me (biométrique futur)
 * - Lien mot de passe oublié
 * - Lien inscription (si applicable)
 * - Animation entrée (fade + slide up)
 * - États : Loading, Error, Success
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: AuthViewModel = koinViewModel(),
    onLoginSuccess: () -> Unit,
    onNavigateToPasswordReset: () -> Unit = {},
    onNavigateToRegister: () -> Unit = {},
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    // UI State
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Form state
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(false) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    val identifierFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

    // Validation
    val isFormValid = identifier.isNotBlank() && password.length >= 6

    // Handle UI events
    androidx.compose.runtime.LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Authenticated -> onLoginSuccess()
            is AuthUiState.RequiresPasswordChange -> {
                // Navigation gérée par ViewModel event
            }
            is AuthUiState.Error -> {
                // Error affiché dans UI
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Background pattern subtil
        Box(
            modifier = Modifier.fillMaxSize()
                .background(palette.Background)
        ) {
            // Kente divider en haut
            SectKenteDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.Xxl)
            )
        }

        // Carte de login centrée
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.ScreenPadding)
                .widthIn(min = 320.dp, max = 400.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = palette.Surface,
            ),
            shape = sectShapes().Card,
            elevation = sectShadows().Card,
        ) {
            Column(
                modifier = Modifier.padding(spacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(spacing.GapLg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ── Logo / Titre ──
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SECT", style = typo.HeadlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = palette.Primary)
                    Text("Système d'Évaluation Casse-Tête", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }

                SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)

                // ── Form ──
                Column(verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    // Identifier (email ou matricule)
                    SectTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = "Email ou matricule",
                        placeholder = "vous@exemple.com ou MAT123",
                        leadingIcon = { Icon(Person, null, tint = palette.OnSurfaceVariant) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        onImeAction = { passwordFocus.requestFocus() },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Password
                    val visualTransformation: VisualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation()
                    SectTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Mot de passe",
                        placeholder = "••••••••",
                        leadingIcon = { Icon(Lock, null, tint = palette.OnSurfaceVariant) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(if (isPasswordVisible) VisibilityOff else Visibility, contentDescription = if (isPasswordVisible) "Masquer" else "Afficher", tint = palette.OnSurfaceVariant)
                            }
                        },
                        visualTransformation = visualTransformation,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                        onImeAction = { if (isFormValid) viewModel.login(identifier, password, rememberMe) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Remember me + Forgot password
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = rememberMe,
                                onCheckedChange = { rememberMe = it },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(
                                    checkedColor = palette.Primary,
                                    uncheckedColor = palette.Outline,
                                ),
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXs))
                            Text("Se souvenir de moi", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        }
                        TextButton(onClick = onNavigateToPasswordReset) {
                            Text("Mot de passe oublié ?", style = typo.LabelMedium, color = palette.Primary)
                        }
                    }
                }

                // ── Error Display ──
                if (uiState is AuthUiState.Error) {
                    SectCard(
                        variant = com.sect.mobile.android.ui.components.CardVariant.Filled,
                        colors = com.sect.mobile.android.ui.components.CardColors(
                            containerColor = palette.ErrorContainer,
                            contentColor = palette.OnErrorContainer,
                        ),
                    ) {
                        Text(uiState.message, style = typo.BodySmall, color = palette.OnErrorContainer, modifier = Modifier.padding(spacing.CardPaddingSmall))
                    }
                }

                // ── Loading / Button ──
                when (uiState) {
                    is AuthUiState.Authenticating -> {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(vertical = spacing.GapSm),
                            color = palette.Primary,
                        )
                    }
                    else -> {
                        SectButton(
                            text = "Se connecter",
                            onClick = { viewModel.login(identifier, password, rememberMe) },
                            modifier = Modifier.fillMaxWidth(),
                            size = com.sect.mobile.android.ui.components.ButtonSize.Large,
                            enabled = isFormValid,
                            isLoading = uiState is AuthUiState.Authenticating,
                        )
                    }
                }

                // ── Biometric hint ──
                androidx.compose.runtime.LaunchedEffect(uiState) {
                    if (uiState is AuthUiState.Authenticated) {
                        // ViewModel gère la navigation
                    }
                }

                // ── Register link ──
                TextButton(onClick = onNavigateToRegister) {
                    Text("Pas de compte ? S'inscrire", style = typo.LabelMedium, color = palette.Primary)
                }
            }
        }

        // Version / Info bas
        Text("v0.2.0 · SECT EdTech", style = typo.Caption, color = palette.OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = spacing.Xl))
    }
}