// SECT Mobile — Écran de paiement Wave (GeniusPay) — Enseignant uniquement
// Affiche l'URL de checkout Wave et permet le polling du statut après retour.
package com.sect.mobile.android.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.android.ui.viewmodel.PaiementViewModel
import com.sect.mobile.android.ui.viewmodel.PaiementUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Paiement Wave Screen — Souscription et paiement Prof Premium (B2C)
 *
 * Flux :
 * 1. Formulaire de souscription (plan, nom, email, téléphone, mot de passe)
 *    → POST /api/subscriptions/b2c (création compte + abonnement)
 * 2. Si paymentRequired → Initiation paiement Wave
 *    → POST /api/subscriptions/b2c/{id}/initiate-payment (retourne paymentUrl)
 * 3. Affichage du paymentUrl (lien externe) + bouton "Vérifier le paiement"
 *    → GET /api/subscriptions/b2c/{id}/payment-status (polling)
 *
 * Rôle : ENSEIGNANT uniquement.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaiementWaveScreen(
    onBack: () -> Unit,
    onPaymentCompleted: () -> Unit = {},
    viewModel: PaiementViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // ── État du formulaire de souscription ──
    var planId by remember { mutableStateOf("plan_b2c_prof_premium") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") } // +225XXXXXXXXX
    var password by remember { mutableStateOf("") }
    var ville by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // ── Modal : URL de paiement Wave ──
    var showPaymentUrl by remember { mutableStateOf(false) }
    var paymentUrl by remember { mutableStateOf<String?>(null) }
    var paymentReference by remember { mutableStateOf<String?>(null) }
    var paymentAmount by remember { mutableStateOf(0) }
    var paymentCurrency by remember { mutableStateOf("XOF") }

    // Flags pour éviter les effets de bord répétés (LaunchedEffect sur data class
    // se relance à chaque nouvelle instance). On suit les IDs déjà traités.
    var initiatedAboId by remember { mutableStateOf<String?>(null) }
    var completedAboId by remember { mutableStateOf<String?>(null) }

    val isLoading = uiState is PaiementUiState.Loading

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isLoading) Text("Paiement...", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                    else if (showPaymentUrl) Text("Paiement Wave", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                    else Text("Souscription Premium", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
        ) {
            // ══════════════════════════════════════════════════════════
            // ÉTAPE 1 : Formulaire de souscription
            // ═════════════════════════════════════════════════════════
            if (!showPaymentUrl) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = palette.SurfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        Text(
                            "Souscription Prof Premium",
                            style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.OnSurface
                        )
                        Text(
                            "4 900 FCFA/mois — Paiement par Wave (Côte d'Ivoire)",
                            style = typo.BodyMedium,
                            color = palette.OnSurfaceVariant
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "Nom complet *",
                            placeholder = "Ex: Koffi Jean",
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email *",
                            placeholder = "exemple@domaine.ci",
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                            leadingIcon = { Icon(Icons.Default.Email, null) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = "Téléphone Wave *",
                            placeholder = "+225 XX XX XX XX",
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Phone),
                            leadingIcon = { Icon(Icons.Default.Phone, null) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = ville,
                            onValueChange = { ville = it },
                            label = "Ville (optionnel)",
                            placeholder = "Abidjan",
                            leadingIcon = { Icon(Icons.Default.LocationCity, null) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                        ) {
                            OutlinedTextField(
                                value = if (showPassword) password else password.replace(Regex(".")) { "*" },
                                onValueChange = { password = it },
                                label = "Mot de passe * (8+ caractères)",
                                leadingIcon = { Icon(Icons.Default.Lock, null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                            )
                        }

                        if (isLoading) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = spacing.GapMd),
                                contentAlignment = Alignment.Center
                            ) {
                                ProgressIndicator(color = palette.Primary)
                            }
                        }

                        // Affichage des erreurs (l'ÉtatFlow est collecté par collectAsStateWithLifecycle)
                        if (uiState is PaiementUiState.Error) {
                            Text(
                                uiState.message,
                                style = typo.BodySmall,
                                color = palette.Error,
                            )
                        }

                        SectButton(
                            text = "S'abonner et payer par Wave",
                            onClick = {
                                if (name.isBlank() || email.isBlank() || phone.isBlank() || password.length < 8) return@SectButton
                                if (!phone.startsWith("+")) return@SectButton
                                viewModel.subscribe(
                                    planId = planId,
                                    name = name,
                                    email = email,
                                    password = password,
                                    ville = ville.ifBlank() { null }
                                )
                            },
                            variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                            size = com.sect.mobile.android.ui.components.ButtonSize.Large,
                            enabled = !isLoading && name.isNotBlank() && email.isNotBlank() && phone.isNotBlank() && password.length >= 8 && phone.startsWith("+"),
                            leadingIcon = { Icon(Icons.Default.CreditCard, null) },
                        )
                    }
                }
            }

            // ═════════════════════════════════════════════════════════
            // Auto-initiation du paiement après souscription (paymentRequired)
            if (uiState is PaiementUiState.Subscribed && uiState.paymentRequired) {
                LaunchedEffect(uiState.abonnementId) {
                    if (initiatedAboId != uiState.abonnementId) {
                        initiatedAboId = uiState.abonnementId
                        viewModel.initiatePayment(
                            abonnementId = uiState.abonnementId,
                            customerPhone = phone,
                            customerName = name
                        )
                    }
                }
            }

// ÉTAPE 2 : URL de paiement Wave (checkout)
            // ══════════════════════════════════════════════════════════
            if (showPaymentUrl && paymentUrl != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = palette.PrimaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = palette.OnPrimaryContainer,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            "Paiement Wave — $paymentAmount $paymentCurrency",
                            style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.OnPrimaryContainer
                        )
                        Text(
                            "Redirigez-vous vers l'URL ci-dessous pour finaliser le paiement sur l'application Wave.",
                            style = typo.BodyMedium,
                            color = palette.OnPrimaryContainer.copy(alpha = 0.8f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        OutlinedTextField(
                            value = paymentUrl ?: "",
                            onValueChange = {},
                            label = "URL de paiement",
                            leadingIcon = { Icon(Icons.Default.Link, null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false,
                        )

                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                        ) {
                            SectButton(
                                text = "Ouvrir dans le navigateur",
                                onClick = {
                                    // Ouverture URL externe (à implémenter selon le besoin)
                                },
                                variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                                size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                                leadingIcon = { Icon(Icons.Default.OpenInBrowser, null) },
                            )
                            SectButton(
                                text = "J'ai payé — Vérifier",
                                onClick = {
                                    val aboId = if (uiState is PaiementUiState.PaymentUrlReady) uiState.abonnementId else ""
                                    viewModel.checkPaymentStatus(aboId)
                                },
                                variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                                size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                                leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                            )
                        }

                        Text(
                            "Référence : ${paymentReference ?: "—"}",
                            style = typo.BodySmall,
                            color = palette.OnPrimaryContainer.copy(alpha = 0.6f),
                        )
                    }
                }

                SectButton(
                    text = "Vérifier le statut du paiement",
                    onClick = {
                        val aboId = if (uiState is PaiementUiState.PaymentUrlReady) uiState.abonnementId else ""
                        viewModel.checkPaymentStatus(aboId)
                    },
                    variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                    size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                )
            }

            // ═════════════════════════════════════════════════════════
            // ÉTAPE 3 : Paiement terminé
            // ═════════════════════════════════════════════════════════
            if (uiState is PaiementUiState.PaymentCompleted) {
                Box(
                    modifier = Modifier.fillMaxSize().background(palette.Background),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.ScreenPadding),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = palette.SuccessContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(spacing.CardPadding * 1.5f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                            Icon(
                                Icons.Default.CheckCircle,
                                null,
                                tint = palette.Success,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                "Paiement confirmé !",
                                style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.OnSuccessContainer
                            )
                            Text(
                                uiState.message,
                                style = typo.BodyMedium,
                                color = palette.OnSuccessContainer.copy(alpha = 0.8f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            SectButton(
                                text = "Accéder à l'application",
                                onClick = { onPaymentCompleted() },
                                variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                                size = com.sect.mobile.android.ui.components.ButtonSize.Large,
                                leadingIcon = { Icon(Icons.Default.School, null) },
                            )
                        }
                    }
                }
            }

            // ═════════════════════════════════════════════════════════
            // ÉTAPE 4 : Échec de paiement
            // ═════════════════════════════════════════════════════════
            if (uiState is PaiementUiState.PaymentFailed) {
                Box(
                    modifier = Modifier.fillMaxSize().background(palette.Background),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.ScreenPadding),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = palette.ErrorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(spacing.CardPadding * 1.5f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                            Icon(
                                Icons.Default.Error,
                                null,
                                tint = palette.Error,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                "Paiement échoué",
                                style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.OnErrorContainer
                            )
                            Text(
                                uiState.message,
                                style = typo.BodyMedium,
                                color = palette.OnErrorContainer.copy(alpha = 0.8f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            SectButton(
                                text = "Réessayer le paiement",
                                onClick = {
                                    viewModel.reset()
                                    showPaymentUrl = false
                                },
                                variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                                size = com.sect.mobile.android.ui.components.ButtonSize.Large,
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            )
                        }
                    }
                }
            }

            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(80.dp))
        }
    }
}
