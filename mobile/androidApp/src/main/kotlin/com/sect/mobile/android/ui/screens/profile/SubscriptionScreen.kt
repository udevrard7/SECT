package com.sect.mobile.android.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectStatCard
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.BillingCycle
import com.sect.mobile.shared.domain.model.PlanType
import com.sect.mobile.shared.domain.model.Subscription
import com.sect.mobile.shared.domain.model.SubscriptionStatus
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import com.sect.mobile.shared.presentation.profile.ProfileUiEvent
import com.sect.mobile.shared.presentation.profile.ProfileUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Subscription Screen — Gestion abonnements B2C & B2B
 *
 * Sections :
 * - Plan actuel (statut, jours restants, cycle facturation)
 * - Plans disponibles (B2C: Gratuit, Essentiel, Professionnel, Entreprise | B2B: Institutionnel)
 * - Paiement Wave GeniusPay
 * - Factures
 * - Downgrade / Annulation / Renouvellement
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showCancelConfirm by remember { mutableStateOf(false) }
    var showDowngradeConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is ProfileUiEvent.ShowError -> { /* Toast */ }
                is ProfileUiEvent.ShowSuccess -> { /* Toast */ }
                is ProfileUiEvent.SubscriptionUpdated -> { /* Refresh */ }
                is ProfileUiEvent.InvoiceDownloaded -> { /* Toast */ }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Abonnement", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = { androidx.compose.material3.IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is ProfileUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is ProfileUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = viewModel::loadAll, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is ProfileUiState.Success -> {
                val state = uiState
                val subscription = state.subscription
                val status = state.subscriptionStatus
                val plans = state.plans

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Plan actuel ──
                    item {
                        CurrentPlanCard(
                            subscription = subscription,
                            status = status,
                            onManagePayment = { viewModel.initiatePayment(subscription?.id ?: "") },
                            onCancel = { showCancelConfirm = true },
                            onDowngrade = { showDowngradeConfirm = true },
                            onRenew = { viewModel.renewSubscription(subscription?.id ?: "", null) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Factures ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Factures récentes", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                            SectButton(text = "Voir tout", onClick = viewModel::navigateToInvoices, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Small)
                        }
                    }
                    item {
                        if (state.invoices.isEmpty()) {
                            EmptyState(
                                icon = Icons.Default.ReceiptLong,
                                title = "Aucune facture",
                                subtitle = "Vos factures apparaîtront ici après paiement",
                                actionText = null,
                                onAction = {},
                                palette = palette, spacing = spacing, typo = typo,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                                items(state.invoices.take(5)) { invoice ->
                                    item {
                                        InvoiceCard(
                                            invoice = invoice,
                                            onDownload = { viewModel.downloadInvoice(invoice.id) },
                                            palette = palette, spacing = spacing, typo = typo,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── Plans disponibles ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Plans disponibles", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                            items(plans) { plan ->
                                item {
                                    PlanCard(
                                        plan = plan,
                                        isCurrent = subscription?.planId == plan.id,
                                        onSelect = {
                                            if (subscription?.planId != plan.id) {
                                                viewModel.createSubscription(plan.id, null, null)
                                            }
                                        },
                                        palette = palette, spacing = spacing, typo = typo,
                                    )
                                }
                            }
                        }
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }

                // Modals
                if (showCancelConfirm) {
                    AlertDialog(
                        onDismissRequest = { showCancelConfirm = false },
                        title = { Text("Annuler l'abonnement", style = typo.TitleLarge) },
                        text = { Text("Votre abonnement restera actif jusqu'à la fin de la période payée. Êtes-vous sûr ?", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { viewModel.cancelSubscription(state.subscription?.id ?: """, "Utilisateur"); showCancelConfirm = false }) { Text("Annuler", style = typo.LabelLarge, color = palette.Error) } },
                        dismissButton = { TextButton(onClick = { showCancelConfirm = false }) { Text("Conserver", style = typo.LabelLarge) } },
                    )
                }
                if (showDowngradeConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDowngradeConfirm = false },
                        title = { Text("Passer au plan Gratuit", style = typo.TitleLarge) },
                        text = { Text("Vous perdrez les fonctionnalités Premium. Le changement prendra effet au prochain cycle.", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { viewModel.downgradeSubscription(state.subscription?.id ?: ""); showDowngradeConfirm = false }) { Text("Confirmer", style = typo.LabelLarge, color = palette.Warning) } },
                        dismissButton = { TextButton(onClick = { showDowngradeConfirm = false }) { Text("Annuler", style = typo.LabelLarge) } },
                    )
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun CurrentPlanCard(
    subscription: Subscription?,
    status: com.sect.mobile.shared.domain.model.SubscriptionStatusDetail?,
    onManagePayment: () -> Unit,
    onCancel: () -> Unit,
    onDowngrade: () -> Unit,
    onRenew: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val sub = subscription
    val plan = sub?.plan

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Header
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    Box(
                        modifier = Modifier.size(spacing.IconXl)
                            .background(palette.Primary.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconLg).align(Alignment.Center))
                    }
                    Column {
                        Text(plan?.name ?: "Aucun plan", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(plan?.type?.backendValue ?: "Inconnu", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                    }
                }
                SubscriptionStatusBadge(status = sub?.status ?: SubscriptionStatus.EXPIRE, daysRemaining = status?.daysRemaining, palette = palette, spacing = spacing, typo = typo)
            }

            // Stats
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                SectStatCard(value = status?.daysRemaining?.toString() ?: "0", label = "Jours restants", icon = { Icon(Icons.Default.Event, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
                SectStatCard(value = sub?.billingCycle?.backendValue ?: "—", label = "Cycle", icon = { Icon(Icons.Default.Repeat, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                SectStatCard(value = "${sub?.amount?.toInt() ?: 0} ${sub?.currency ?: "XOF"}", label = "Montant", icon = { Icon(Icons.Default.Payments, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
            }

            // Actions
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                SectButton(text = "Paiement", onClick = onManagePayment, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, leadingIcon = { Icon(Icons.Default.CreditCard, null) }, size = com.sect.mobile.android.ui.components.ButtonSize.Medium, modifier = Modifier.weight(1f))
                SectButton(text = "Renouveler", onClick = onRenew, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, leadingIcon = { Icon(Icons.Default.Refresh, null) }, size = com.sect.mobile.android.ui.components.ButtonSize.Medium, modifier = Modifier.weight(1f))
                SectButton(text = "Downgrade", onClick = onDowngrade, variant = com.sect.mobile.android.ui.components.ButtonVariant.FilledTonal, leadingIcon = { Icon(Icons.Default.ArrowDownward, null) }, size = com.sect.mobile.android.ui.components.ButtonSize.Medium, modifier = Modifier.weight(1f), colors = com.sect.mobile.android.ui.components.ButtonColors(palette.Warning, palette.OnWarning, palette.Warning.copy(alpha = 0.8f), palette.OnWarning.copy(alpha = 0.5f)))
            }
        }
    }
}

@Composable
fun PlanCard(
    plan: com.sect.mobile.shared.domain.model.SubscriptionPlan,
    isCurrent: Boolean,
    onSelect: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val isPopular = plan.isPopular

    SectCard(
        onClick = onSelect,
        variant = if (isCurrent) com.sect.mobile.android.ui.components.CardVariant.Filled else com.sect.mobile.android.ui.components.CardVariant.Elevated,
        colors = if (isCurrent) com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer) else if (isPopular) com.sect.mobile.android.ui.components.CardColors(palette.Warning.copy(alpha = 0.1f), palette.Warning) else null,
    ) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Header
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    Box(
                        modifier = Modifier.size(spacing.IconLg)
                            .background(if (isCurrent) palette.Primary else palette.Primary.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
                    ) {
                        Icon(plan.type.icon, contentDescription = null, tint = if (isCurrent) palette.OnPrimary else palette.Primary, modifier = Modifier.size(spacing.IconMd).align(Alignment.Center))
                    }
                    Column {
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                            Text(plan.name, style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold))
                            if (isPopular) {
                                androidx.compose.material3.Badge(
                                    badgeContent = { Text("POPULAIRE", style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnWarning) },
                                    colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = palette.Warning),
                                ) {}
                            }
                        }
                        Text(plan.type.backendValue, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                    }
                }
                if (isCurrent) {
                    androidx.compose.material3.AssistChip(
                        onClick = {},
                        label = { Text("Actuel", style = typo.LabelSmall) },
                        colors = androidx.compose.material3.AssistChipDefaults.colors(containerColor = palette.Primary.copy(alpha = 0.15f), contentColor = palette.Primary),
                    )
                }
            }

            // Description
            Text(plan.description, style = typo.BodyMedium, color = palette.OnSurfaceVariant, modifier = Modifier.padding(top = spacing.GapSm).fillMaxWidth())

            // Features
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            Column(verticalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                plan.features.forEach { feature ->
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.GapXs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.Success, modifier = Modifier.size(spacing.IconXs))
                        Text(feature, style = typo.BodySmall, color = palette.OnSurface)
                    }
                }
            }

            // Prix
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${plan.amount.toInt()} ${plan.currency}", style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold), color = palette.Primary)
                    Text("/ ${plan.billingCycle.label}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
                SectButton(
                    text = if (isCurrent) "Plan actuel" else "Choisir",
                    onClick = onSelect,
                    variant = if (isCurrent) com.sect.mobile.android.ui.components.ButtonVariant.Filled else com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                    size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                )
            }
        }
    }
}

@Composable
fun InvoiceCard(
    invoice: com.sect.mobile.shared.domain.model.Invoice,
    onDownload: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val statusColor = when (invoice.status) {
        com.sect.mobile.shared.domain.model.InvoiceStatus.PAYEE -> palette.Success
        com.sect.mobile.shared.domain.model.InvoiceStatus.IMPAYEE -> palette.Error
        com.sect.mobile.shared.domain.model.InvoiceStatus.EMISE -> palette.Warning
        else -> palette.OnSurfaceVariant
    }

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    Text("Facture #${invoice.invoiceNumber}", style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                    androidx.compose.material3.AssistChip(
                        onClick = {},
                        label = { Text(invoice.status.backendValue, style = typo.LabelSmall) },
                        colors = androidx.compose.material3.AssistChipDefaults.colors(
                            containerColor = statusColor.copy(alpha = 0.15f),
                            contentColor = statusColor,
                        ),
                    )
                }
                Text("${invoice.billingPeriodStart.toLocalDateTime().toLocalDate()} → ${invoice.billingPeriodEnd.toLocalDateTime().toLocalDate()}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
            }
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("${invoice.totalAmount.toInt()} ${invoice.currency}", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = statusColor)
                SectButton(text = "Télécharger", onClick = onDownload, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Small, leadingIcon = { Icon(Icons.Default.FileDownload, null) })
            }
        }
    }
}

@Composable
fun SubscriptionStatusBadge(
    status: SubscriptionStatus,
    daysRemaining: Int?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val (color, label) = when (status) {
        SubscriptionStatus.ACTIF -> (palette.Success, "Actif")
        SubscriptionStatus.ESSAI -> (palette.Info, "Essai ${daysRemaining ?: 0}j")
        SubscriptionStatus.EXPIRE -> (palette.Error, "Expiré")
        SubscriptionStatus.RESILIE -> (palette.OnSurfaceVariant, "Résilié")
        SubscriptionStatus.SUSPENDU -> (palette.Warning, "Suspendu")
        SubscriptionStatus.EN_ATTENTE_VALIDATION -> (palette.Warning, "En attente")
        else -> (palette.OnSurfaceVariant, "Inconnu")
    }
    androidx.compose.material3.AssistChip(
        onClick = {},
        label = { Text(label, style = typo.LabelSmall) },
        colors = androidx.compose.material3.AssistChipDefaults.colors(
            containerColor = color.copy(alpha = 0.15f),
            contentColor = color,
        ),
    )
}

@Composable
fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String?,
    onAction: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.SurfaceVariant, palette.OnSurfaceVariant)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(icon, null, tint = palette.OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                Text(title, style = typo.TitleMedium)
                Text(subtitle, style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                actionText?.let { SectButton(text = it, onClick = onAction, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Medium) }
            }
        }
    }
}

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.ErrorContainer, palette.OnErrorContainer)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(Icons.Default.Error, null, tint = palette.Error, modifier = Modifier.size(48.dp))
                Text("Erreur", style = typo.TitleMedium)
                Text(message, style = typo.BodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectButton(text = "Réessayer", onClick = onRetry, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large)
            }
        }
    }
}

private fun SubscriptionPlan.type.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    PlanType.GRATUIT -> Icons.Default.School
    PlanType.ESSENTIEL -> Icons.Default.WorkspacePremium
    PlanType.PROFESSIONNEL -> Icons.Default.Business
    PlanType.ENTREPRISE -> Icons.Default.Apartment
    PlanType.B2B_INSTITUTIONNEL -> Icons.Default.Domain
    else -> Icons.Default.CreditCard
}

private fun SubscriptionPlan.type.label: String = when (this) {
    PlanType.GRATUIT -> "Gratuit"
    PlanType.ESSENTIEL -> "Essentiel"
    PlanType.PROFESSIONNEL -> "Professionnel"
    PlanType.ENTREPRISE -> "Entreprise"
    PlanType.B2B_INSTITUTIONNEL -> "Institutionnel"
    else -> backendValue
}

private fun BillingCycle.label: String = when (this) {
    BillingCycle.MONTHLY -> "Mensuel"
    BillingCycle.YEARLY -> "Annuel"
    BillingCycle.ONE_TIME -> "Unique"
    else -> backendValue
}