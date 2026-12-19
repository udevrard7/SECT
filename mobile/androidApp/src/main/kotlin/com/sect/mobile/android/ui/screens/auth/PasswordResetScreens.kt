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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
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
 * SECT Password Reset Request — Demande réinitialisation
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordResetRequestScreen(
    viewModel: AuthViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()

    var email by remember { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isValid = email.contains("@")

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(spacing.ScreenPadding).widthIn(min = 320.dp, max = 400.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = palette.Surface),
            shape = sectShapes().Card,
            elevation = sectShadows().Card,
        ) {
            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapLg), horizontalAlignment = Alignment.CenterHorizontally) {
                // Header avec back
                androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onBack) { Icon(ArrowBack, contentDescription = "Retour") }
                    Box(modifier = Modifier.weight(1f))
                }

                Text("Réinitialiser le mot de passe", style = typo.HeadlineSmall, color = palette.OnSurface)
                Text("Entrez votre email pour recevoir un lien de réinitialisation", style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

                SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)

                SectTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Email",
                    placeholder = "vous@exemple.com",
                    leadingIcon = { Icon(Email, null, tint = palette.OnSurfaceVariant) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    onImeAction = { if (isValid) viewModel.requestPasswordReset(email) },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (uiState is AuthUiState.Error) {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.ErrorContainer, palette.OnErrorContainer)) {
                        Text(uiState.message, style = typo.BodySmall, color = palette.OnErrorContainer, modifier = Modifier.padding(spacing.CardPaddingSmall))
                    }
                }

                when (uiState) {
                    is AuthUiState.Authenticating -> androidx.compose.material3.CircularProgressIndicator(color = palette.Primary, modifier = Modifier.fillMaxWidth().padding(vertical = spacing.GapSm))
                    else -> SectButton(text = "Envoyer le lien", onClick = { if (isValid) viewModel.requestPasswordReset(email) }, modifier = Modifier.fillMaxWidth(), size = com.sect.mobile.android.ui.components.ButtonSize.Large, enabled = isValid, isLoading = uiState is AuthUiState.Authenticating)
                }

                TextButton(onClick = onBack) { Text("Retour à la connexion", style = typo.LabelMedium, color = palette.Primary) }
            }
        }
    }
}

/**
 * SECT Password Reset Confirm — Confirmation avec token
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordResetConfirmScreen(
    token: String,
    viewModel: AuthViewModel = koinViewModel(),
    onSuccess: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmVisible by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isValid = password.length >= 8 && password == confirmPassword

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(spacing.ScreenPadding).widthIn(min = 320.dp, max = 400.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = palette.Surface),
            shape = sectShapes().Card,
            elevation = sectShadows().Card,
        ) {
            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapLg), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nouveau mot de passe", style = typo.HeadlineSmall, color = palette.OnSurface)
                Text("Votre mot de passe doit contenir au moins 8 caractères", style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

                SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)

                Column(verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    val visual1 = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation()
                    SectTextField(
                        value = password, onValueChange = { password = it },
                        label = "Nouveau mot de passe", placeholder = "••••••••",
                        leadingIcon = { Icon(Lock, null, tint = palette.OnSurfaceVariant) },
                        trailingIcon = { IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) { Icon(if (isPasswordVisible) VisibilityOff else Visibility, contentDescription = if (isPasswordVisible) "Masquer" else "Afficher", tint = palette.OnSurfaceVariant) } },
                        visualTransformation = visual1,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val visual2 = if (isConfirmVisible) VisualTransformation.None else PasswordVisualTransformation()
                    SectTextField(
                        value = confirmPassword, onValueChange = { confirmPassword = it },
                        label = "Confirmer", placeholder = "••••••••",
                        leadingIcon = { Icon(Lock, null, tint = palette.OnSurfaceVariant) },
                        trailingIcon = { IconButton(onClick = { isConfirmVisible = !isConfirmVisible }) { Icon(if (isConfirmVisible) VisibilityOff else Visibility, contentDescription = if (isConfirmVisible) "Masquer" else "Afficher", tint = palette.OnSurfaceVariant) } },
                        visualTransformation = visual2,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                        onImeAction = { if (isValid) viewModel.confirmPasswordReset(token, password) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (uiState is AuthUiState.Error) {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.ErrorContainer, palette.OnErrorContainer)) {
                        Text(uiState.message, style = typo.BodySmall, color = palette.OnErrorContainer, modifier = Modifier.padding(spacing.CardPaddingSmall))
                    }
                }

                when (uiState) {
                    is AuthUiState.Authenticating -> androidx.compose.material3.CircularProgressIndicator(color = palette.Primary, modifier = Modifier.fillMaxWidth().padding(vertical = spacing.GapSm))
                    else -> SectButton(text = "Réinitialiser", onClick = { if (isValid) viewModel.confirmPasswordReset(token, password) }, modifier = Modifier.fillMaxWidth(), size = com.sect.mobile.android.ui.components.ButtonSize.Large, enabled = isValid, isLoading = uiState is AuthUiState.Authenticating)
                }

                androidx.compose.runtime.LaunchedEffect(uiState) {
                    if (uiState is AuthUiState.Error) { /* stay */ }
                    else if (uiState !is AuthUiState.Authenticating && uiState !is AuthUiState.Unauthenticated) {
                        onSuccess()
                    }
                }
            }
        }
    }
}