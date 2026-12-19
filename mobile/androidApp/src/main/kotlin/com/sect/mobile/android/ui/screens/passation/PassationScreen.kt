package com.sect.mobile.android.ui.screens.passation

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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.Question
import com.sect.mobile.shared.domain.model.StatutSession
import com.sect.mobile.shared.presentation.passation.PassationViewModel
import com.sect.mobile.shared.presentation.passation.PassationUiEvent
import com.sect.mobile.shared.presentation.passation.PassationUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Passation Screen — Examen immersif plein écran
 *
 * Features :
 * - Mode immersif (bottom bar masquée, pas de swipe back, fullscreen)
 * - Timer compte à rebours + période de grâce (bandeau rouge)
 * - Navigation questions (précédent/suivant + miniatures)
 * - Auto-save indicateur (point vert/orange/rouge)
 * - Surveillance alerts (bandeau haut non-dismissible)
 * - Photo identité au démarrage + captures périodiques
 * - Types questions : QCU (radio), QCM (checkbox), QRC (texte), CODE (éditeur)
 * - Soumission avec confirmation + lockout handling
 * - Mode hors-ligne (bandeau jaune, queue locale)
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassationScreen(
    epreuveId: String,
    viewModel: PassationViewModel = koinViewModel(),
    onFinish: (String) -> Unit,
    onBack: () -> Unit, // Désactivé en mode examen
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Photo identité modal state
    var showIdentityPhoto by remember { mutableStateOf(false) }
    var showCapture by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showLockoutDialog by remember { mutableStateOf(false) }
    var lockoutRetryAfter by remember { mutableStateOf(0) }

    // Handle UI events
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is PassationUiEvent.RequestIdentityPhoto -> showIdentityPhoto = true
                is PassationUiEvent.RequestCapture -> showCapture = true
                is PassationUiEvent.ShowAlert -> { /* Toast/Top banner */ }
                is PassationUiEvent.LockoutOccurred -> {
                    lockoutRetryAfter = event.retryAfter
                    showLockoutDialog = true
                }
                is PassationUiEvent.AutoSaveFailed -> { /* Show warning */ }
            }
        }
    }

    // Start passation on first render
    LaunchedEffect(epreuveId) {
        viewModel.startPassation(epreuveId)
    }

    when (uiState) {
        is PassationUiState.Loading -> {
            ImmersiveBox(palette) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
                        ProgressIndicator(color = palette.Primary, modifier = Modifier.size(48.dp))
                        Text("Chargement de l'épreuve...", style = typo.TitleMedium)
                    }
                }
            }
        }
        is PassationUiState.Error -> {
            ImmersiveBox(palette) {
                ErrorScreen(message = uiState.message, onRetry = { viewModel.startPassation(epreuveId) }, palette = palette, spacing = spacing, typo = typo)
            }
        }
        is PassationUiState.Submitted -> {
            // Navigation handled by event
            ImmersiveBox(palette) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
                        Icon(CheckCircle, contentDescription = null, tint = palette.Success, modifier = Modifier.size(64.dp))
                        Text("Examen soumis avec succès", style = typo.HeadlineSmall, color = palette.Success)
                        Text("Redirection vers les résultats...", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                    }
                }
            }
        }
        is PassationUiState.LockedOut -> {
            ImmersiveBox(palette) {
                LockoutScreen(
                    retryAfter = uiState.retryAfterSeconds,
                    message = uiState.message,
                    onRetry = { viewModel.submitSession(forceSubmit = true) },
                    palette = palette, spacing = spacing, typo = typo
                )
            }
        }
        is PassationUiState.Success -> {
            val state = uiState
            val epreuve = state.epreuve
            val session = state.session

            ImmersiveBox(palette) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // ── Top Bar : Timer + Alertes + Auto-save status ──
                    TopExamBar(
                        timeRemaining = state.timeRemainingMs,
                        isInGrace = state.isInGracePeriod,
                        autoSaveStatus = if (state.reponses.isNotEmpty()) AutoSaveStatus.SAVED else AutoSaveStatus.IDLE,
                        isOffline = state.isOffline,
                        pendingCaptures = state.pendingCaptures,
                        alerts = state.surveillanceAlerts,
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                    )

                    // ── Question Content ──
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        QuestionContent(
                            epreuve = epreuve,
                            currentIndex = state.currentQuestionIndex,
                            reponses = state.reponses,
                            onAnswer = viewModel::saveReponse,
                            onNavigate = viewModel::goToQuestion,
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }

                    // ── Bottom Bar : Navigation questions + Submit ──
                    BottomExamBar(
                        epreuve = epreuve,
                        currentIndex = state.currentQuestionIndex,
                        answeredCount = state.reponses.size,
                        totalQuestions = epreuve.questions?.size ?: 0,
                        onPrevious = viewModel::previousQuestion,
                        onNext = viewModel::nextQuestion,
                        onSubmit = { showSubmitConfirm = true },
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                    )
                }

                // Modals
                if (showIdentityPhoto) {
                    IdentityPhotoModal(
                        onCapture = { base64 ->
                            viewModel.sendIdentityPhoto(base64, "DEBUT")
                            showIdentityPhoto = false
                        },
                        onDismiss = { showIdentityPhoto = false },
                        palette = palette, spacing = spacing, typo = typo
                    )
                }
                if (showCapture) {
                    CaptureModal(
                        onCapture = { base64, index ->
                            viewModel.sendCapture(base64, index)
                            showCapture = false
                        },
                        onDismiss = { showCapture = false },
                        palette = palette, spacing = spacing, typo = typo
                    )
                }
                if (showSubmitConfirm) {
                    SubmitConfirmModal(
                        answeredCount = state.reponses.size,
                        totalQuestions = epreuve.questions?.size ?: 0,
                        onConfirm = { viewModel.submitSession(); showSubmitConfirm = false },
                        onCancel = { showSubmitConfirm = false },
                        palette = palette, spacing = spacing, typo = typo
                    )
                }
                if (showLockoutDialog) {
                    LockoutDialog(
                        retryAfter = lockoutRetryAfter,
                        onRetry = { viewModel.submitSession(forceSubmit = true); showLockoutDialog = false },
                        onDismiss = { showLockoutDialog = false },
                        palette = palette, spacing = spacing, typo = typo
                    )
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// IMMERSIVE BOX (Fullscreen, no system bars)
// ════════════════════════════════════════════════════════════════

@Composable
fun ImmersiveBox(
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.Background)
            .systemBarsBehavior(androidx.compose.ui.window.SystemBarsBehavior.Translucent)
    ) {
        content()
    }
}

// ════════════════════════════════════════════════════════════════
// TOP EXAM BAR
// ════════════════════════════════════════════════════════════════

@Composable
fun TopExamBar(
    timeRemaining: Long,
    isInGrace: Boolean,
    autoSaveStatus: AutoSaveStatus,
    isOffline: Boolean,
    pendingCaptures: Int,
    alerts: List<SurveillanceAlert>,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val (hours, minutes, seconds) = formatTime(timeRemaining)
    val isCritical = timeRemaining < 5 * 60 * 1000 // < 5 min

    Column {
        // Alertes surveillance (non-dismissible)
        alerts.forEach { alert ->
            AlertBanner(
                message = alert.message,
                severity = alert.severity,
                palette = palette,
                spacing = spacing,
                typo = typo,
            )
        }

        // Main bar
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.ScreenPadding, vertical = spacing.GapSm)
                .background(if (isInGrace) palette.Error.copy(alpha = 0.1f) else palette.Surface)
        ) {
            // Timer
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(spacing.GapMd)
                    .background(
                        color = if (isCritical) palette.Error else if (isInGrace) palette.Warning else palette.Primary,
                        shape = com.sect.mobile.shared.designsystem.sectShapes().Pill
                    )
                    .padding(spacing.GapMd)
            ) {
                Text(
                    text = "${hours}h ${minutes}min ${seconds}s",
                    style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isCritical || isInGrace) palette.OnError else palette.OnPrimary,
                )
            }

            // Grace period badge
            if (isInGrace) {
                androidx.compose.material3.Badge(
                    badgeContent = {
                        Text("GRÂCE", style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnError)
                    },
                    colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = palette.Error),
                ) {
                    Text("Période de grâce", style = typo.LabelMedium, color = palette.Error)
                }
            }

            // Auto-save status
            AutoSaveIndicator(status = autoSaveStatus, palette = palette, spacing = spacing, typo = typo)

            // Offline indicator
            if (isOffline) {
                OfflineIndicator(palette = palette, spacing = spacing, typo = typo)
            }

            // Pending captures
            if (pendingCaptures > 0) {
                PendingCapturesBadge(count = pendingCaptures, palette = palette, spacing = spacing, typo = typo)
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// QUESTION CONTENT
// ════════════════════════════════════════════════════════════════

@Composable
fun QuestionContent(
    epreuve: com.sect.mobile.shared.domain.model.Epreuve,
    currentIndex: Int,
    reponses: Map<String, String>,
    onAnswer: (String, String) -> Unit,
    onNavigate: (Int) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val questions = epreuve.questions ?: emptyList()
    if (questions.isEmpty()) return

    val question = questions[currentIndex]

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
    ) {
        item {
            // Question header
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Question ${currentIndex + 1}/${questions.size}", style = typo.TitleMedium, color = sectColors().OnSurface)
                Text("${question.bareme?.toInt() ?: 0} pts", style = typo.LabelLarge, color = sectColors().Primary)
            }
        }

        item {
            // Enoncé
            Text(question.enonce, style = typo.BodyLarge, color = sectColors().OnSurface)
        }

        item {
            // Réponses selon type
            when (question.type) {
                "QCU" -> QcuAnswer(
                    question = question,
                    selected = reponses[question.id],
                    onSelect = { onAnswer(question.id, it) },
                    palette = palette, spacing = spacing, typo = typo
                )
                "QCM" -> QcmAnswer(
                    question = question,
                    selected = reponses[question.id]?.split(",") ?: emptyList(),
                    onChange = { onAnswer(question.id, it.joinToString(",")) },
                    palette = palette, spacing = spacing, typo = typo
                )
                "QRC" -> QrcAnswer(
                    question = question,
                    text = reponses[question.id] ?: "",
                    onChange = { onAnswer(question.id, it) },
                    palette = palette, spacing = spacing, typo = typo
                )
                "CODE" -> CodeAnswer(
                    question = question,
                    code = reponses[question.id] ?: "",
                    onChange = { onAnswer(question.id, it) },
                    palette = palette, spacing = spacing, typo = typo
                )
            }
        }

        // Question thumbnails (navigation rapide)
        item {
            QuestionThumbnails(
                questions = questions,
                currentIndex = currentIndex,
                answered = reponses.keys.toSet(),
                onClick = onNavigate,
                palette = palette, spacing = spacing, typo = typo
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════
// ANSWER COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun QcuAnswer(
    question: Question,
    selected: String?,
    onSelect: (String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
        question.propositions?.forEachIndexed { index, prop ->
            val isSelected = selected == prop.id
            SectCard(
                onClick = { onSelect(prop.id) },
                variant = if (isSelected) com.sect.mobile.android.ui.components.CardVariant.Filled else com.sect.mobile.android.ui.components.CardVariant.Elevated,
                colors = if (isSelected) com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer) else null,
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth().padding(spacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        androidx.compose.material3.RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                                selectedColor = if (isSelected) palette.OnPrimaryContainer else palette.Primary,
                                unselectedColor = palette.OnSurfaceVariant,
                            ),
                        )
                        Text(prop.texte, style = typo.BodyLarge, color = if (isSelected) palette.OnPrimaryContainer else palette.OnSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun QcmAnswer(
    question: Question,
    selected: List<String>,
    onChange: (List<String>) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
        question.propositions?.forEach { prop ->
            val isSelected = selected.contains(prop.id)
            SectCard(
                onClick = {
                    val newSelected = selected.toMutableList()
                    if (isSelected) newSelected.remove(prop.id) else newSelected.add(prop.id)
                    onChange(newSelected)
                },
                variant = if (isSelected) com.sect.mobile.android.ui.components.CardVariant.Filled else com.sect.mobile.android.ui.components.CardVariant.Elevated,
                colors = if (isSelected) com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer) else null,
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth().padding(spacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                        colors = androidx.compose.material3.CheckboxDefaults.colors(
                            checkedColor = if (isSelected) palette.OnPrimaryContainer else palette.Primary,
                        ),
                    )
                    Text(prop.texte, style = typo.BodyLarge, color = if (isSelected) palette.OnPrimaryContainer else palette.OnSurface)
                }
            }
        }
    }
}

@Composable
fun QrcAnswer(
    question: Question,
    text: String,
    onChange: (String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectTextField(
        value = text,
        onValueChange = onChange,
        label = "Votre réponse",
        placeholder = "Tapez votre réponse courte...",
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun CodeAnswer(
    question: Question,
    code: String,
    onChange: (String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    // TODO: Intégrer CodeEditor (Monaco/CodeMirror)
    androidx.compose.material3.TextField(
        value = code,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().height(300.dp),
        placeholder = { Text("// Votre code ici", color = sectColors().OnSurfaceVariant.copy(alpha = 0.5f)) },
        singleLine = false,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        textStyle = typo.Code,
        colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
            containerColor = palette.SurfaceVariant,
            focusedContainerColor = palette.Surface,
        ),
    )
}

// ════════════════════════════════════════════════════════════════
// QUESTION THUMBNAILS
// ════════════════════════════════════════════════════════════════

@Composable
fun QuestionThumbnails(
    questions: List<Question>,
    currentIndex: Int,
    answered: Set<String>,
    onClick: (Int) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            Text("Navigation", style = typo.LabelLarge, color = palette.OnSurface)
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
            ) {
                questions.forEachIndexed { index, q ->
                    val isCurrent = index == currentIndex
                    val isAnswered = q.id in answered
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = when {
                                    isCurrent -> palette.Primary
                                    isAnswered -> palette.Success
                                    else -> palette.SurfaceVariant
                                },
                                shape = com.sect.mobile.shared.designsystem.sectShapes().Xs
                            )
                            .clickable { onClick(index) }
                            .padding(spacing.GapXs)
                    ) {
                        Text("${index + 1}", style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isCurrent) palette.OnPrimary else if (isAnswered) palette.OnSuccess else palette.OnSurfaceVariant,
                            modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// BOTTOM EXAM BAR
// ════════════════════════════════════════════════════════════════

@Composable
fun BottomExamBar(
    epreuve: com.sect.mobile.shared.domain.model.Epreuve,
    currentIndex: Int,
    answeredCount: Int,
    totalQuestions: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSubmit: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth().padding(spacing.CardPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Previous
            SectButton(
                text = "Précédent",
                onClick = onPrevious,
                variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                enabled = currentIndex > 0,
                leadingIcon = { Icon(Icons.Default.ArrowBack, null) },
            )

            // Progress
            Column(modifier = Modifier.weight(1f)) {
                Text("$answeredCount / $totalQuestions répondues", style = typo.LabelMedium, color = sectColors().OnSurfaceVariant)
                androidx.compose.foundation.layout.ProgressIndicator(
                    progress = if (totalQuestions > 0) answeredCount.toFloat() / totalQuestions else 0f,
                    color = sectColors().Primary,
                    modifier = Modifier.fillMaxWidth().height(4.dp).padding(top = spacing.GapXxs)
                )
            }

            // Next / Submit
            if (currentIndex < totalQuestions - 1) {
                SectButton(text = "Suivant", onClick = onNext, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Medium, trailingIcon = { Icon(Icons.Default.ArrowForward, null) })
            } else {
                SectButton(text = "Soumettre", onClick = onSubmit, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Medium, trailingIcon = { Icon(Icons.Default.CheckCircle, null) }, colors = com.sect.mobile.android.ui.components.ButtonColors(sectColors().Success, sectColors().OnSuccess, sectColors().Success.copy(alpha = 0.8f), sectColors().OnSuccess.copy(alpha = 0.5f)))
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// MODALS
// ═══════════════════════════════════════════════════════════════

@Composable
fun IdentityPhotoModal(
    onCapture: (String) -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Photo d'identité requise", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Prenez une photo de votre visage pour vérification.", style = typo.BodyMedium)
                // TODO: Camera preview
                Box(modifier = Modifier.size(200.dp).background(palette.SurfaceVariant, com.sect.mobile.shared.designsystem.sectShapes().Circle)) {
                    Icon(Icons.Default.Face, contentDescription = "Camera", tint = palette.OnSurfaceVariant, modifier = Modifier.size(64.dp).align(Alignment.Center))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                // TODO: Capture camera
                onCapture("base64_image")
            }) { Text("Prendre la photo", style = typo.LabelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Plus tard", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun CaptureModal(
    onCapture: (String, Int) -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capture d'écran requise", style = typo.TitleLarge) },
        text = {
            Text("Une capture d'écran périodique est nécessaire pour la surveillance.", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp))
        },
        confirmButton = {
            TextButton(onClick = {
                onCapture("base64_capture", 1)
            }) { Text("Capturer", style = typo.LabelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun SubmitConfirmModal(
    answeredCount: Int,
    totalQuestions: Int,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val unanswered = totalQuestions - answeredCount
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Confirmer la soumission", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Vous avez répondu à $answeredCount/$totalQuestions questions.", style = typo.BodyMedium)
                if (unanswered > 0) {
                    Text("$unanswered question(s) sans réponse. Êtes-vous sûr ?", style = typo.BodyMedium, color = sectColors().Warning)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Soumettre définitivement", style = typo.LabelLarge, color = sectColors().Success) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Revenir à l'examen", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun LockoutDialog(
    retryAfter: Int,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Soumission en attente", style = typo.TitleLarge, color = palette.Error) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Trop de soumissions simultanées. Le serveur vous demande de patienter.", style = typo.BodyMedium)
                Text("Réessai automatique dans ${retryAfter}s...", style = typo.TitleMedium, color = palette.Error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onRetry(); onDismiss() }) { Text("Réessayer maintenant", style = typo.LabelLarge, color = palette.Error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Attendre", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun LockoutScreen(
    retryAfter: Int,
    message: String,
    onRetry: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    ImmersiveBox(palette) {
        Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = palette.Error, modifier = Modifier.size(80.dp))
                Text("Soumission en attente", style = typo.HeadlineSmall, color = palette.Error)
                Text(message, style = typo.BodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = palette.OnSurfaceVariant)
                androidx.compose.foundation.layout.ProgressIndicator(progress = 0f, color = palette.Error, modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.ScreenPadding))
                Text("Réessai dans ${retryAfter}s...", style = typo.TitleMedium, color = palette.Error)
                SectButton(text = "Réessayer maintenant", onClick = onRetry, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large, colors = com.sect.mobile.android.ui.components.ButtonColors(palette.Error, palette.OnError, palette.Error.copy(alpha = 0.8f), palette.OnError.copy(alpha = 0.5f)))
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// HELPER COMPONENTS
// ════════════════════════════════════════════════════════════════

enum class AutoSaveStatus { IDLE, SAVING, SAVED, FAILED }

@Composable
fun AutoSaveIndicator(status: AutoSaveStatus, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography) {
    val (icon, color, label) = when (status) {
        AutoSaveStatus.IDLE -> (Icons.Default.RadioButtonUnchecked, palette.OnSurfaceVariant, "Auto-save")
        AutoSaveStatus.SAVING -> (Icons.Default.Sync, palette.Primary, "Sauvegarde...")
        AutoSaveStatus.SAVED -> (Icons.Default.CheckCircle, palette.Success, "Sauvegardé")
        AutoSaveStatus.FAILED -> (Icons.Default.Error, palette.Error, "Échec")
    }
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.padding(horizontal = spacing.GapMd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(spacing.IconSm))
        Text(label, style = typo.LabelSmall, color = color)
    }
}

@Composable
fun OfflineIndicator(palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.padding(horizontal = spacing.GapMd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(palette.Warning)
                .clip(com.sect.mobile.shared.designsystem.sectShapes().Circle)
        )
        Text("Hors ligne", style = typo.LabelSmall, color = palette.Warning)
    }
}

@Composable
fun PendingCapturesBadge(count: Int, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography) {
    androidx.compose.material3.Badge(
        badgeContent = { Text(count.toString(), style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnPrimary) },
        colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = palette.Primary),
    ) {
        Icon(Icons.Default.Camera, contentDescription = "Captures en attente", tint = palette.OnSurfaceVariant)
    }
}

@Composable
fun AlertBanner(
    message: String,
    severity: AlertSeverity,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val color = when (severity) {
        AlertSeverity.CRITICAL -> palette.Error
        AlertSeverity.WARNING -> palette.Warning
        AlertSeverity.INFO -> palette.Info
    }
    SectCard(
        variant = com.sect.mobile.android.ui.components.CardVariant.Filled,
        colors = com.sect.mobile.android.ui.components.CardColors(color.copy(alpha = 0.1f), color),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.ScreenPadding, top = spacing.GapSm)
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                Icon(
                    imageVector = when (severity) {
                        AlertSeverity.CRITICAL -> Icons.Default.Warning
                        AlertSeverity.WARNING -> Icons.Default.Info
                        AlertSeverity.INFO -> Icons.Default.Info
                    },
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(spacing.IconMd)
                )
                Text(message, style = typo.BodyMedium, color = color)
            }
        }
    }
}

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography) {
    ImmersiveBox(palette) {
        Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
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
}

// ════════════════════════════════════════════════════════════════
// TIME FORMAT
// ════════════════════════════════════════════════════════════════

fun formatTime(ms: Long): Triple<Int, Int, Int> {
    val seconds = (ms / 1000).toInt()
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return Triple(hours, minutes, secs)
}

import kotlinx.coroutines.channels.MutableSharedFlow