// SECT Mobile — PaiementScreen (paiement Wave / gestion d'un abonnement bloquant)
// SECT-MOBILE-PARITY-P0 : écran atteint depuis le login quand le backend
// renvoie 402 PAYMENT_REQUIRED (AuthState.PaymentRequired).
//
// Flux « pending » (Prof Premium jamais payé) :
//   téléphone Wave → initiate-payment → navigateur (checkout Wave) →
//   polling payment-status → ACTIF → retour au login.
// Flux « expired » (Premium expiré) :
//   downgrade vers Prof Solo gratuit (endpoint public idempotent) OU
//   renouvellement via le site web.
package com.sect.mobile.android.ui.screens.paiement

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sect.mobile.android.ui.viewmodel.PaiementStep
import com.sect.mobile.android.ui.viewmodel.PaiementViewModel

/** URL publique de la page web de renouvellement (abonnement expiré). */
private const val RENOUVELLEMENT_URL = "https://sect.ftci.fr/abonnement-expire"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaiementScreen(
    viewModel: PaiementViewModel,
    abonnementId: String,
    reason: String,
    onBackToLogin: () -> Unit,
) {
    // L'écran reçoit l'abonnement par args de route — branché une seule fois.
    LaunchedEffect(abonnementId) { viewModel.attach(abonnementId, reason) }

    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Activation du compte") },
                navigationIcon = {
                    IconButton(onClick = onBackToLogin) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Retour à la connexion")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (state.step) {
                PaiementStep.Entry ->
                    if (state.reason == "expired") AbonnementExpireSection(viewModel, state.abonnementId)
                    else PhoneEntrySection(viewModel)

                is PaiementStep.AwaitingPayment -> {
                    val step = state.step as PaiementStep.AwaitingPayment
                    AwaitingPaymentSection(
                        viewModel = viewModel,
                        paymentUrl = step.paymentUrl,
                        reference = step.reference,
                        amount = step.amount,
                        currency = step.currency,
                        onOpenWave = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(step.paymentUrl))
                            )
                        },
                    )
                }

                PaiementStep.Paid -> SuccessSection(
                    icon = Icons.Filled.CheckCircle,
                    title = "Paiement confirmé",
                    body = "Votre abonnement est actif. Reconnectez-vous pour accéder à SECT.",
                    actionLabel = "Retour à la connexion",
                    onAction = onBackToLogin,
                )

                PaiementStep.Downgraded -> SuccessSection(
                    icon = Icons.Filled.CheckCircle,
                    title = "Compte activé — Prof Solo",
                    body = "Votre abonnement est passé au plan gratuit Prof Solo. " +
                        "Reconnectez-vous pour accéder à SECT.",
                    actionLabel = "Retour à la connexion",
                    onAction = onBackToLogin,
                )
            }

            state.error?.let { err ->
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// Étape 1 — Saisie du numéro Wave (abonnement en attente de paiement)
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun PhoneEntrySection(viewModel: PaiementViewModel) {
    val state by viewModel.state.collectAsState()

    Text(
        "Paiement de l'abonnement",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        "Votre compte est créé — il reste à payer l'abonnement pour l'activer.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(24.dp))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Abonnement : Prof Premium — 1 mois", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Paiement par Wave (mobile money). Un numéro de téléphone suffit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(modifier = Modifier.height(24.dp))

    OutlinedTextField(
        value = state.phone,
        onValueChange = viewModel::updatePhone,
        label = { Text("Numéro Wave (+225…)") },
        placeholder = { Text("07 07 01 02 03") },
        supportingText = {
            if (state.phoneError) {
                Text("Numéro invalide — attendu : +225 suivi de 10 chiffres.")
            } else {
                Text("Format : +225 07 XX XX XX XX (Côte d'Ivoire)")
            }
        },
        isError = state.phoneError,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
        ),
        singleLine = true,
        enabled = !state.isBusy,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(24.dp))

    Button(
        onClick = viewModel::initiatePayment,
        enabled = !state.isBusy && state.phone.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (state.isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text("Payer avec Wave")
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// Étape 2 — Paiement initié : checkout Wave + vérification
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun AwaitingPaymentSection(
    viewModel: PaiementViewModel,
    paymentUrl: String,
    reference: String,
    amount: Int,
    currency: String,
    onOpenWave: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Paiement créé", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Référence : $reference", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Montant : $amount $currency",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onOpenWave,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.OpenInBrowser, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ouvrir Wave et payer")
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "1. Appuyez sur « Ouvrir Wave et payer ».\n" +
                    "2. Validez le paiement dans Wave (code PIN).\n" +
                    "3. Revenez dans SECT — la confirmation est automatique.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(modifier = Modifier.height(16.dp))

    if (state.checkingPayment) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Vérification du paiement toutes les 5 secondes…",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    } else {
        OutlinedButton(
            onClick = viewModel::checkNow,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Vérifier maintenant") }
    }
}

// ═══════════════════════════════════════════════════════════════════
// Abonnement EXPIRE — downgrade gratuit OU renouvellement web
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun AbonnementExpireSection(viewModel: PaiementViewModel, abonnementId: String) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    Text(
        "Abonnement expiré",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        "Votre abonnement Prof Premium est arrivé à échéance. Deux options :",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(24.dp))

    // Option A — continuer gratuitement (Prof Solo)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Continuer gratuitement", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Basculer vers le plan Prof Solo (gratuit). Vos données sont " +
                    "conservées ; les limites du plan gratuit s'appliquent.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = viewModel::downgradeToSolo,
                enabled = !state.isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Basculer vers Prof Solo")
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))

    // Option B — renouveler (paiement Wave) via le site web
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Renouveler Prof Premium", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Prolonger votre abonnement payant (4 900 F CFA / mois) — " +
                    "le renouvellement se finalise sur le site web.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("$RENOUVELLEMENT_URL?abo=$abonnementId"))
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Filled.OpenInBrowser, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Renouveler sur le site web")
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// Succès partagé (paiement confirmé / downgrade effectif)
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun SuccessSection(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Spacer(modifier = Modifier.height(32.dp))
    Icon(
        icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(56.dp),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(24.dp))
    Button(
        onClick = onAction,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(actionLabel) }
}
