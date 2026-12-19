package com.sect.mobile.android.ui.screens.corrections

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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import com.sect.mobile.shared.domain.model.CorrectionSession
import com.sect.mobile.shared.domain.model.QuestionForGrading
import com.sect.mobile.shared.presentation.correction.CorrectionDetailViewModel
import com.sect.mobile.shared.presentation.correction.CorrectionDetailUiEvent
import com.sect.mobile.shared.presentation.correction.CorrectionDetailUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Correction Detail Screen — Notation question par question
 *
 * Features :
 * - Header: Étudiant, épreuve, progression, actions (IA Grade, Finaliser, Retourner)
 * - Question actuelle: Enoncé + Réponse étudiant + Bareme
 * - Saisie note (0 à bareme) + commentaire
 * - IA Grading Assist (bouton baguette magique → pré-remplit note + commentaire)
 * - Navigation questions (thumbnails + précédent/suivant)
 * - Actions: Sauvegarder note, Finaliser correction, Retourner à l'étudiant
 * - Auto-save draft local
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorrectionDetailScreen(
    sessionId: String,
    viewModel: CorrectionDetailViewModel = koinViewModel(),
    onBackClick: () -> Unit,
    onReturned: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showFinalizeConfirm by remember { mutableStateOf(false) }
    var showReturnConfirm by remember { mutableStateOf(false) }

    // Observe events
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is CorrectionDetailUiEvent.NavigateBack -> onBackClick()
                is CorrectionDetailUiEvent.NavigateToResults -> onReturned()
                is CorrectionDetailUiEvent.ShowError -> { /* Toast */ }
                is CorrectionDetailUiEvent.ShowSuccess -> { /* Toast */ }
                is CorrectionDetailUiEvent.AiGradeRequested -> { /* Loading handled in state */ }
                is CorrectionDetailUiEvent.QuestionNavigated -> { /* Smooth scroll */ }
            }
        }
    }

    when (uiState) {
        is CorrectionDetailUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ProgressIndicator(color = palette.Primary)
            }
        }
        is CorrectionDetailUiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(uiState.message, style = typo.BodyMedium, color = palette.Error)
            }
        }
        is CorrectionDetailUiState.Success -> {
            val state = uiState
            val session = state.session
            val questions = state.questions
            val currentIndex = state.currentQuestionIndex
            val grades = state.grades

            if (questions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Aucune question à corriger", style = typo.TitleMedium, color = palette.OnSurfaceVariant)
                }
            } else {
                val currentQuestion = questions[currentIndex]
                val currentGrade = grades[currentQuestion.id]

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(session.etudiantNom ?: "Étudiant", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                                }
                            },
                            navigationIcon = { IconButton(onClick = onBackClick) { Icon(ArrowBack, contentDescription = "Retour") } },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                            actions = {
                                // IA Grade Assist
                                IconButton(
                                    onClick = { viewModel.requestAiGrade(currentQuestion.id) },
                                    enabled = !state.isSaving
                                ) {
                                    Icon(Psychology, contentDescription = "Note IA", tint = if (state.isSaving) palette.OnSurfaceVariant.copy(alpha = 0.4f) else palette.Primary)
                                }
                                // Finaliser
                                IconButton(
                                    onClick = { showFinalizeConfirm = true },
                                    enabled = !state.isFinalizing
                                ) {
                                    Icon(Send, contentDescription = "Finaliser", tint = palette.Success)
                                }
                                // Retourner
                                IconButton(
                                    onClick = { showReturnConfirm = true },
                                    enabled = !state.isFinalizing
                                ) {
                                    Icon(Reply, contentDescription = "Retourner", tint = palette.Warning)
                                }
                            },
                        )
                    }
                } { paddingValues ->
                    Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                        // ── Progress Bar ──
                        ProgressBar(
                            current = currentIndex + 1,
                            total = questions.size,
                            gradedCount = grades.count { it.value.score != null },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )

                        // ── Question Content ──
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                        ) {
                            // Question Header
                            item {
                                QuestionHeader(
                                    question = currentQuestion,
                                    index = currentIndex,
                                    total = questions.size,
                                    grade = grades[currentQuestion.id],
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }

                            // Enoncé
                            item {
                                Text(currentQuestion.enonce, style = typo.BodyLarge, color = palette.OnSurface)
                            }

                            // Réponse étudiant
                            item {
                                StudentAnswerCard(
                                    answer = currentQuestion.reponseEtudiant,
                                    type = currentQuestion.type,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }

                            // Bareme + Réponse correcte (enseignant)
                            item {
                                CorrectAnswerCard(
                                    correctAnswer = currentQuestion.reponseCorrecte,
                                    bareme = currentQuestion.bareme,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }

                            // Grade Input
                            item {
                                GradeInputCard(
                                    question = currentQuestion,
                                    grade = grades[currentQuestion.id],
                                    onScoreChange = { score -> viewModel.setGrade(currentQuestion.id, score, currentGrade?.commentaire) },
                                    onCommentChange = { comment -> viewModel.setGrade(currentQuestion.id, currentGrade?.score, it) },
                                    onSave = { viewModel.saveGrade(currentQuestion.id) },
                                    onAiGrade = { viewModel.requestAiGrade(currentQuestion.id) },
                                    isSaving = state.isSaving,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }

                            // Question thumbnails
                            item {
                                QuestionThumbnails(
                                    questions = questions,
                                    currentIndex = currentIndex,
                                    graded = grades.filter { it.value.score != null }.keys.toSet(),
                                    onClick = viewModel::goToQuestion,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }
                        }

                        // ── Bottom Actions ──
                        BottomActions(
                            session = state.session,
                            currentIndex = currentIndex,
                            total = questions.size,
                            onPrevious = viewModel::previousQuestion,
                            onNext = viewModel::nextQuestion,
                            onFinalize = { showFinalizeConfirm = true },
                            onReturn = { showReturnConfirm = true },
                            isFinalizing = state.isFinalizing,
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }

                    // Modals
                    if (showFinalizeConfirm) {
                        FinalizeConfirmModal(
                            onConfirm = { viewModel.finalizeCorrection(); showFinalizeConfirm = false },
                            onDismiss = { showFinalizeConfirm = false },
                            palette = palette, spacing = spacing, typo = typo
                        )
                    }
                    if (showReturnConfirm) {
                        ReturnConfirmModal(
                            onConfirm = { viewModel.retournerCorrection(); showReturnConfirm = false },
                            onDismiss = { showReturnConfirm = false },
                            palette = palette, spacing = spacing, typo = typo
                        )
                    }
                }
            }
        }
        is CorrectionDetailUiState.Finalized -> {
            FinalizedScreen(
                session = uiState.session,
                onBack = onBackClick,
                palette = palette, spacing = spacing, typo = typo
            )
        }
        is CorrectionDetailUiState.Returned -> {
            ReturnedScreen(
                session = uiState.session,
                onBack = onReturned,
                palette = palette, spacing = spacing, typo = typo
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun ProgressBar(
    current: Int,
    total: Int,
    gradedCount: Int,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Question $current / $total", style = typo.LabelLarge, color = palette.OnSurface)
                Text("$gradedCount / $total notées", style = typo.LabelLarge, color = palette.Primary)
            }
            androidx.compose.foundation.layout.ProgressIndicator(
                progress = if (total > 0) current.toFloat() / total else 0f,
                color = palette.Primary,
                modifier = Modifier.fillMaxWidth().padding(top = spacing.GapXs)
            )
        }
    }
}

@Composable
fun QuestionHeader(
    question: QuestionForGrading,
    index: Int,
    total: Int,
    grade: com.sect.mobile.shared.presentation.correction.GradeInput?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
            Text("Q${index + 1}", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.Primary)
            Text("${question.type} · ${question.bareme?.toInt() ?: 0} pts", style = typo.LabelMedium, color = palette.OnSurfaceVariant)
        }
        grade?.score?.let { score ->
            val color = if (score >= question.bareme!! * 0.5) palette.Success else palette.Error
            Text("${score}/${question.bareme?.toInt() ?: 0}", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }
}

@Composable
fun StudentAnswerCard(
    answer: String?,
    type: String,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(sectColors().SurfaceVariant, sectColors().OnSurfaceVariant)) {
        Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth()) {
            Text("Réponse de l'étudiant", style = typo.LabelMedium, color = sectColors().OnSurfaceVariant)
            Text(answer ?: "Aucune réponse", style = typo.BodyMedium, color = sectColors().OnSurface)
        }
    }
}

@Composable
fun CorrectAnswerCard(
    correctAnswer: String?,
    bareme: Double?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    correctAnswer?.let {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(sectColors().Success.copy(alpha = 0.1f), sectColors().Success)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth()) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Réponse correcte / Grille", style = typo.LabelMedium, color = sectColors().Success)
                    Text("Bareme: ${bareme?.toInt() ?: 0} pts", style = typo.LabelSmall, color = sectColors().OnSurfaceVariant)
                }
                Text(it, style = typo.BodyMedium, color = sectColors().OnSurface)
            }
        }
    }
}

@Composable
fun GradeInputCard(
    question: QuestionForGrading,
    grade: com.sect.mobile.shared.presentation.correction.GradeInput?,
    onScoreChange: (Double?) -> Unit,
    onCommentChange: (String?) -> Unit,
    onSave: () -> Unit,
    onAiGrade: () -> Unit,
    isSaving: Boolean,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val currentScore = grade?.score
    val currentComment = grade?.commentaire

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Score input
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Note:", style = typo.LabelLarge, color = palette.OnSurface)
                androidx.compose.material3.TextField(
                    value = currentScore?.toString() ?: "",
                    onValueChange = { str -> onScoreChange(str.toDoubleOrNull()) },
                    modifier = Modifier.width(80.dp),
                    placeholder = { Text("0", color = palette.OnSurfaceVariant.copy(alpha = 0.5f)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    textStyle = typo.BodyLarge,
                )
                Text("/ ${question.bareme?.toInt() ?: 0}", style = typo.BodyLarge, color = palette.OnSurfaceVariant)
            }

            // Comment
            androidx.compose.material3.TextField(
                value = currentComment ?: "",
                onValueChange = onCommentChange,
                modifier = Modifier.fillMaxWidth().padding(top = spacing.GapMd),
                label = { Text("Commentaire", style = typo.LabelMedium) },
                placeholder = { Text("Commentaire (optionnel)", color = palette.OnSurfaceVariant.copy(alpha = 0.5f)) },
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                textStyle = typo.BodyMedium,
            )

            // Actions
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.GapMd),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectButton(
                    text = "Note IA",
                    onClick = onAiGrade,
                    variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                    leadingIcon = { Icon(Icons.Default.Psychology, null) },
                    size = com.sect.mobile.android.ui.components.ButtonSize.Small,
                    enabled = !isSaving,
                )
                SectButton(
                    text = "Enregistrer",
                    onClick = onSave,
                    variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                    size = com.sect.mobile.android.ui.components.ButtonSize.Small,
                    enabled = currentScore != null && !isSaving,
                    trailingIcon = { Icon(Icons.Default.Save, null) },
                )
            }
        }
    }
}

@Composable
fun QuestionThumbnails(
    questions: List<QuestionForGrading>,
    currentIndex: Int,
    graded: Set<String>,
    onClick: (Int) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            Text("Questions", style = typo.LabelLarge, color = palette.OnSurface)
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
            ) {
                questions.forEachIndexed { index, q ->
                    val isCurrent = index == currentIndex
                    val isGraded = q.id in graded
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = when {
                                    isCurrent -> palette.Primary
                                    isGraded -> palette.Success
                                    else -> palette.SurfaceVariant
                                },
                                shape = com.sect.mobile.shared.designsystem.sectShapes().Xs
                            )
                            .clickable { onClick(index) }
                            .padding(spacing.GapXs)
                    ) {
                        Text("${index + 1}", style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isCurrent) palette.OnPrimary else if (isGraded) palette.OnSuccess else palette.OnSurfaceVariant,
                            modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BottomActions(
    session: CorrectionSession,
    currentIndex: Int,
    total: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinalize: () -> Unit,
    onReturn: () -> Unit,
    isFinalizing: Boolean,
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
            SectButton(
                text = "Précédent",
                onClick = onPrevious,
                variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                enabled = currentIndex > 0,
                leadingIcon = { Icon(Icons.Default.ArrowBack, null) },
            )

            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f))

            SectButton(
                text = "Finaliser",
                onClick = onFinalize,
                variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                colors = com.sect.mobile.android.ui.components.ButtonColors(sectColors().Success, sectColors().OnSuccess, sectColors().Success.copy(alpha = 0.8f), sectColors().OnSuccess.copy(alpha = 0.5f)),
                trailingIcon = { Icon(Icons.Default.Send, null) },
                enabled = !isFinalizing,
            )

            SectButton(
                text = "Retourner",
                onClick = onReturn,
                variant = com.sect.mobile.android.ui.components.ButtonVariant.FilledTonal,
                trailingIcon = { Icon(Icons.Default.Reply, null) },
                enabled = !isFinalizing,
            )

            if (currentIndex < total - 1) {
                SectButton(
                    text = "Suivant",
                    onClick = onNext,
                    variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                    trailingIcon = { Icon(Icons.Default.ArrowForward, null) },
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// MODALS & RESULT SCREENS
// ════════════════════════════════════════════════════════════════

@Composable
fun FinalizeConfirmModal(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finaliser la correction", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("La correction sera marquée comme terminée et la note finale calculée.", style = typo.BodyMedium)
                Text("L'étudiant pourra voir son résultat.", style = typo.BodyMedium, color = palette.Success)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm() }) { Text("Finaliser", style = typo.LabelLarge, color = palette.Success) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) } },
    )
}

@Composable
fun ReturnConfirmModal(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retourner la copie", style = typo.TitleLarge, color = palette.Warning) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("La copie sera retournée à l'étudiant sans note finale.", style = typo.BodyMedium)
                Text("L'étudiant pourra la modifier et la resoumettre.", style = typo.BodyMedium, color = palette.Warning)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm() }) { Text("Retourner", style = typo.LabelLarge, color = palette.Warning) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) } },
    )
}

@Composable
fun FinalizedScreen(
    session: CorrectionSession,
    onBack: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.Success.copy(alpha = 0.1f), palette.Success)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.Success, modifier = Modifier.size(80.dp))
                Text("Correction finalisée", style = typo.HeadlineSmall, color = palette.Success)
                Text("La note de ${session.etudiantNom} a été publiée.", style = typo.BodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectButton(text = "Retour à la liste", onClick = onBack, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large)
            }
        }
    }
}

@Composable
fun ReturnedScreen(
    session: CorrectionSession,
    onBack: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Box(modifier = Modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.Warning.copy(alpha = 0.1f), palette.Warning)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
                Icon(Icons.Default.Reply, contentDescription = null, tint = palette.Warning, modifier = Modifier.size(80.dp))
                Text("Copie retournée", style = typo.HeadlineSmall, color = palette.Warning)
                Text("${session.etudiantNom} pourra modifier et resoumettre.", style = typo.BodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectButton(text = "Retour à la liste", onClick = onBack, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large)
            }
        }
    }
}