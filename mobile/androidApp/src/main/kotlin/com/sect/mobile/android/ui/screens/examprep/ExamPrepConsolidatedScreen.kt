package com.sect.mobile.android.ui.screens.examprep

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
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
import com.sect.mobile.shared.presentation.examprep.ExamPrepConsolidatedViewModel
import com.sect.mobile.shared.presentation.examprep.ExamPrepTab
import com.sect.mobile.shared.presentation.examprep.ExamPrepUiEvent
import com.sect.mobile.shared.presentation.examprep.ExamPrepUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT ExamPrep Consolidated Screen — 4 onglets principaux
 *
 * Remplace les 11 écrans précédents par :
 * 1. 🎯 AUJOURD'HUI — SRS dues, sessions planifiées, lacunes
 * 2. 📖 COURS — Documents, lecteur, flashcards
 * 3. 📊 PROGRESSION — Stats, graphiques, heatmap
 * 4. 🛠 OUTILS — Pratique, Q&A, Planning, Audio, Aide
 *
 * Modaux pour : Générer flashcards, Créer session étude, Générer audio, Créer aide
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamPrepConsolidatedScreen(
    onBack: () -> Unit,
    viewModel: ExamPrepConsolidatedViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

    // Observe UI events
    val uiEvents = remember { MutableSharedFlow<ExamPrepUiEvent>() }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { uiEvents.tryEmit(it) }
    }
    androidx.compose.runtime.LaunchedEffect(uiEvents) {
        uiEvents.collect { event ->
            when (event) {
                is ExamPrepUiEvent.NavigateToReview -> { /* Navigate to ReviewScreen */ }
                is ExamPrepUiEvent.NavigateToDocumentReader -> { /* Navigate to ReaderScreen */ }
                is ExamPrepUiEvent.NavigateToFlashcards -> { /* Navigate to FlashcardsScreen */ }
                is ExamPrepUiEvent.NavigateToPractice -> { /* Navigate to PracticeScreen */ }
                is ExamPrepUiEvent.NavigateToQa -> { /* Navigate to QaScreen */ }
                is ExamPrepUiEvent.NavigateToPlanning -> { /* Navigate to PlanningScreen */ }
                is ExamPrepUiEvent.NavigateToAudio -> { /* Navigate to AudioScreen */ }
                is ExamPrepUiEvent.NavigateToHelp -> { /* Navigate to HelpScreen */ }
                is ExamPrepUiEvent.ShowGenerateFlashcards -> { showGenerateFlashcardsModal = true; generateFlashcardsDocId = event.documentId; generateFlashcardsText = event.text }
                is ExamPrepUiEvent.ShowCreateStudySession -> { showCreateStudySessionModal = true }
                is ExamPrepUiEvent.ShowGenerateAudio -> { showGenerateAudioModal = true; generateAudioDocId = event.documentId }
                is ExamPrepUiEvent.ShowCreateHelpThread -> { showCreateHelpThreadModal = true; helpThreadDocId = event.documentId; helpThreadChapterId = event.chapterId }
                is ExamPrepUiEvent.ShowError -> { /* Toast */ }
                is ExamPrepUiEvent.ShowSuccess -> { /* Toast */ }
            }
        }
    }

    // Modal states
    var showGenerateFlashcardsModal by remember { mutableStateOf(false) }
    var generateFlashcardsDocId by remember { mutableStateOf("") }
    var generateFlashcardsText by remember { mutableStateOf("") }
    var showCreateStudySessionModal by remember { mutableStateOf(false) }
    var showGenerateAudioModal by remember { mutableStateOf(false) }
    var generateAudioDocId by remember { mutableStateOf("") }
    var showCreateHelpThreadModal by remember { mutableStateOf(false) }
    var helpThreadDocId by remember { mutableStateOf("") }
    var helpThreadChapterId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text("Prépa Examens", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = { androidx.compose.material3.IconButton(onClick = onBack) { androidx.compose.material.icons.Icons.Default.ArrowBack } },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is ExamPrepUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is ExamPrepUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = viewModel::refresh, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is ExamPrepUiState.Success -> {
                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // Content based on selected tab
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            ExamPrepTab.AUJOURDHUI -> AujourdhuiTab(
                                dashboard = uiState.aujourdhui!!,
                                onStartReview = viewModel::startReview,
                                onDocumentClick = viewModel::onDocumentClick,
                                onFlashcardsClick = viewModel::onFlashcardsClick,
                                onGenerateFlashcardsClick = { docId, text ->
                                    generateFlashcardsDocId = docId
                                    generateFlashcardsText = text
                                    showGenerateFlashcardsModal = true
                                },
                                palette = palette, spacing = spacing, typo = typo, motion = motion
                            )
                            ExamPrepTab.COURS -> CoursTab(
                                dashboard = uiState.cours!!,
                                onDocumentClick = viewModel::onDocumentClick,
                                onFlashcardsClick = viewModel::onFlashcardsClick,
                                onGenerateFlashcardsClick = { docId, text ->
                                    generateFlashcardsDocId = docId
                                    generateFlashcardsText = text
                                    showGenerateFlashcardsModal = true
                                },
                                palette = palette, spacing = spacing, typo = typo
                            )
                            ExamPrepTab.PROGRESSION -> ProgressionTab(
                                dashboard = uiState.progression!!,
                                onExportPdf = viewModel::exportProgressionPdf,
                                palette = palette, spacing = spacing, typo = typo
                            )
                            ExamPrepTab.OUTILS -> OutilsTab(
                                dashboard = uiState.outils!!,
                                onStartPractice = { viewModel.startPractice(null) },
                                onAskQuestion = viewModel::askQuestion,
                                onCreateStudySessionClick = { showCreateStudySessionModal = true },
                                onGenerateAudioClick = { docId ->
                                    generateAudioDocId = docId
                                    showGenerateAudioModal = true
                                },
                                onCreateHelpThreadClick = { docId, chapterId ->
                                    helpThreadDocId = docId
                                    helpThreadChapterId = chapterId
                                    showCreateHelpThreadModal = true
                                },
                                onAudioClick = { /* navigate */ },
                                onHelpThreadClick = { /* navigate */ },
                                palette = palette, spacing = spacing, typo = typo
                            )
                        }
                    }

                    // Bottom Navigation
                    NavigationBar(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = palette.Surface,
                    ) {
                        ExamPrepTab.values().forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(tab.icon, contentDescription = null, tint = if (selectedTab == tab) palette.Primary else palette.OnSurfaceVariant)
                                },
                                label = { Text(tab.label, style = typo.LabelSmall) },
                                alwaysShowLabel = true,
                            )
                        }
                    }
                }
            }
        }

        // Modals
        if (showGenerateFlashcardsModal) {
            GenerateFlashcardsModal(
                documentId = generateFlashcardsDocId,
                initialText = generateFlashcardsText,
                onDismiss = { showGenerateFlashcardsModal = false },
                onGenerate = { text ->
                    viewModel.generateFlashcards(generateFlashcardsDocId, text, null)
                    showGenerateFlashcardsModal = false
                },
                palette = palette, spacing = spacing, typo = typo
            )
        }

        if (showCreateStudySessionModal) {
            CreateStudySessionModal(
                onDismiss = { showCreateStudySessionModal = false },
                onCreate = { params ->
                    viewModel.createStudySession(params)
                    showCreateStudySessionModal = false
                },
                palette = palette, spacing = spacing, typo = typo
            )
        }

        if (showGenerateAudioModal) {
            GenerateAudioModal(
                documentId = generateAudioDocId,
                onDismiss = { showGenerateAudioModal = false },
                onGenerate = { voice, speed ->
                    viewModel.generateAudio(generateAudioDocId, voice, speed)
                    showGenerateAudioModal = false
                },
                palette = palette, spacing = spacing, typo = typo
            )
        }

        if (showCreateHelpThreadModal) {
            CreateHelpThreadModal(
                documentId = helpThreadDocId,
                chapterId = helpThreadChapterId,
                onDismiss = { showCreateHelpThreadModal = false },
                onCreate = { question ->
                    viewModel.createHelpThread(helpThreadDocId, helpThreadChapterId, question)
                    showCreateHelpThreadModal = false
                },
                palette = palette, spacing = spacing, typo = typo
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════
// TAB CONTENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun AujourdhuiTab(
    dashboard: com.sect.mobile.shared.domain.model.examprep.AujourdhuiDashboard,
    onStartReview: (Int, List<String>) -> Unit,
    onDocumentClick: (String) -> Unit,
    onFlashcardsClick: (String) -> Unit,
    onGenerateFlashcardsClick: (String, String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    motion: com.sect.mobile.shared.designsystem.tokens.SectMotion,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
    ) {
        item { KenteDivider(thickness = 3) }

        // ── Aujourd'hui : SRS + Sessions ──
        item {
            Text("🎯 Aujourd'hui", style = typo.TitleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                SectStatCard(value = "${dashboard.cardsDueToday}", label = "Cartes à revoir", icon = { Icon(Icons.Default.School, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                SectStatCard(value = "${dashboard.upcomingSessionsCount}", label = "Sessions prévues", icon = { Icon(Icons.Default.Event, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
            }
        }
        if (dashboard.cardsDueToday > 0) {
            item {
                SectButton(text = "Commencer ma révision", onClick = { onStartReview(20, emptyList()) }, modifier = Modifier.fillMaxWidth(), size = com.sect.mobile.android.ui.components.ButtonSize.Large, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, colors = com.sect.mobile.android.ui.components.ButtonColors(palette.Primary, palette.OnPrimary, palette.Primary.copy(alpha = 0.8f), palette.OnPrimary.copy(alpha = 0.5f)))
            }
        }

        // ── Mes cours ──
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("📖 Mes cours", style = typo.TitleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { /* navigate to documents */ }) { Text("Voir tout", color = palette.Primary) }
            }
        }
        items(dashboard.documents.take(5)) { doc ->
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated, onClick = { onDocumentClick(doc.id) }) {
                    androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, null, tint = palette.Primary, modifier = Modifier.size(spacing.IconLg))
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.nomFichier, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                            doc.uniteEnseignement?.let { Text("${it.code} · ${it.nom}", style = typo.BodySmall, color = palette.OnSurfaceVariant) }
                        }
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                            androidx.compose.material3.TextButton(onClick = { onFlashcardsClick(doc.id) }) { Text("Flashcards", style = typo.LabelSmall) }
                            androidx.compose.material3.TextButton(onClick = { onGenerateFlashcardsClick(doc.id, "") }) { Text("Générer", style = typo.LabelSmall) }
                        }
                    }
                }
            }
        }

        // ── À renforcer (lacunes) ──
        if (dashboard.weakChapters.isNotEmpty()) {
            item {
                Text("⚠️ À renforcer", style = typo.TitleMedium, fontWeight = FontWeight.Bold)
            }
            items(dashboard.weakChapters) { weakness ->
                item {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.Error.copy(alpha = 0.08f), palette.OnSurface)) {
                        Column(modifier = Modifier.padding(spacing.CardPadding)) {
                            Text(weakness.titre, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXs))
                            androidx.compose.foundation.layout.ProgressIndicator(progress = weakness.avgScore.toFloat(), color = if (weakness.avgScore < 0.4) Color(0xFFEF4444) else Color(0xFFD4A017), modifier = Modifier.fillMaxWidth())
                            Text("${(weakness.avgScore * 100).toInt()}% · ${weakness.attempts} tentatives", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        }
                    }
                }
            }
        }

        // ── Sessions à venir ──
        if (dashboard.upcomingSessions.isNotEmpty()) {
            item { Text("📅 Sessions à venir", style = typo.TitleMedium, fontWeight = FontWeight.Bold) }
            items(dashboard.upcomingSessions) { session ->
                item {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, null, tint = palette.Secondary)
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                            Column {
                                Text(session.type.replaceFirstChar { it.uppercase() }, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                                Text(session.dateDebut.take(16), style = typo.BodySmall, color = palette.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // ── Actions rapides ──
        item { KenteDivider(thickness = 2) }
        item { Text("Actions rapides", style = typo.TitleMedium, fontWeight = FontWeight.Bold) }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🧠 Réviser", Icons.Default.Psychology, { onStartReview(20, emptyList()) }, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("🎯 S'entraîner", Icons.Default.AutoAwesome, { /* navigate practice */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🃏 Flashcards", Icons.Default.Style, { /* navigate flashcards */ }, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("📊 Progression", Icons.Default.TrendingUp, { /* navigate progression */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🤖 Q&A IA", Icons.Default.QuestionAnswer, { /* navigate qa */ }, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("📅 Planning", Icons.Default.Event, { /* navigate planning */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🎧 Audio", Icons.Default.Headphones, { /* navigate audio */ }, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("👨‍🏫 Aide", Icons.Default.Help, { /* navigate help */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }

        item { KenteDivider(thickness = 3) }
    }
}

@Composable
fun CoursTab(
    dashboard: com.sect.mobile.shared.domain.model.examprep.CoursDashboard,
    onDocumentClick: (String) -> Unit,
    onFlashcardsClick: (String) -> Unit,
    onGenerateFlashcardsClick: (String, String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("📖 Mes cours (${dashboard.totalDocuments})", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
        items(dashboard.documents) { doc ->
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated, onClick = { onDocumentClick(doc.id) }) {
                    androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, null, tint = palette.Primary, modifier = Modifier.size(spacing.IconXl))
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.nomFichier, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                            doc.uniteEnseignement?.let { Text("${it.code} · ${it.nom}", style = typo.BodySmall, color = palette.OnSurfaceVariant) }
                            Text("${doc.chapters.size} chapitres · ${doc.themesDetectes.joinToString(", ")}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        }
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                            androidx.compose.material3.TextButton(onClick = { onFlashcardsClick(doc.id) }) { Text("Flashcards (${dashboard.flashcardsCount})", style = typo.LabelSmall) }
                            androidx.compose.material3.TextButton(onClick = { onGenerateFlashcardsClick(doc.id, "") }) { Text("Générer", style = typo.LabelSmall) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressionTab(
    dashboard: com.sect.mobile.shared.domain.model.examprep.ProgressionDashboard,
    onExportPdf: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("📊 Progression", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                SectButton(text = "Exporter PDF", onClick = onExportPdf, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Small)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                SectStatCard(value = "%.1f/20".format(dashboard.scoreMoyen), label = "Moyenne", icon = { Icon(Icons.Default.TrendingUp, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
                SectStatCard(value = dashboard.totalAttempts.toString(), label = "Tentatives", icon = { Icon(Icons.Default.Assessment, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                SectStatCard(value = "${dashboard.tauxReussite}%", label = "Réussite", icon = { Icon(Icons.Default.CheckCircle, null, tint = palette.Success) }, modifier = Modifier.weight(1f))
                SectStatCard(value = "${dashboard.tempsRevision} min", label = "Révision", icon = { Icon(Icons.Default.Timer, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
            }
        }
        // Heatmap placeholder
        item {
            Text("Activité (30j)", style = typo.TitleMedium, fontWeight = FontWeight.Bold)
            SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                    dashboard.heatmapData.forEach { day ->
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight().background(
                                color = when (day.level) {
                                    0 -> palette.SurfaceVariant
                                    1 -> palette.Primary.copy(alpha = 0.2f)
                                    2 -> palette.Primary.copy(alpha = 0.4f)
                                    3 -> palette.Primary.copy(alpha = 0.6f)
                                    else -> palette.Primary
                                },
                                shape = com.sect.mobile.shared.designsystem.sectShapes().Xs
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OutilsTab(
    dashboard: com.sect.mobile.shared.domain.model.examprep.OutilsDashboard,
    onStartPractice: () -> Unit,
    onAskQuestion: (String, List<String>) -> Unit,
    onCreateStudySessionClick: () -> Unit,
    onGenerateAudioClick: (String) -> Unit,
    onCreateHelpThreadClick: (String, String?) -> Unit,
    onAudioClick: (com.sect.mobile.shared.domain.model.examprep.DocumentAudio) -> Unit,
    onHelpThreadClick: (com.sect.mobile.shared.domain.model.examprep.HelpThread) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapLg)) {
        item { Text("🛠 Outils", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) }

        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🎯 S'entraîner", Icons.Default.AutoAwesome, onStartPractice, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("🤖 Q&A IA", Icons.Default.QuestionAnswer, { /* navigate QA */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("📅 Planning", Icons.Default.Event, onCreateStudySessionClick, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("🎧 Audio", Icons.Default.Headphones, { /* navigate audio */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionButton("🃏 Flashcards", Icons.Default.Style, { /* navigate flashcards */ }, Modifier.weight(1f), palette, spacing, typo)
                QuickActionButton("👨‍🏫 Aide", Icons.Default.Help, { /* navigate help */ }, Modifier.weight(1f), palette, spacing, typo)
            }
        }

        // Practice stats
        item {
            Text("Pratique récente", style = typo.TitleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    SectStatCard(value = dashboard.practiceStats.totalSessions.toString(), label = "Sessions", icon = { Icon(Icons.Default.Assessment, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = "%.1f/20".format(dashboard.practiceStats.avgScore), label = "Score moyen", icon = { Icon(Icons.Default.TrendingUp, null, tint = palette.Success) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = dashboard.practiceStats.totalQuestions.toString(), label = "Questions", icon = { Icon(Icons.Default.Help, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                }
            }
        }

        // Sessions à venir
        if (dashboard.studySessions.isNotEmpty()) {
            item { Text("Sessions planifiées", style = typo.TitleMedium, fontWeight = FontWeight.Bold) }
            items(dashboard.studySessions.take(3)) { session ->
                item {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Event, null, tint = palette.Secondary)
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.titre, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                                Text("${session.type} · ${session.dateDebut.take(16)}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Audio
        if (dashboard.audioList.isNotEmpty()) {
            item { Text("Podcasts", style = typo.TitleMedium, fontWeight = FontWeight.Bold) }
            items(dashboard.audioList.take(3)) { audio ->
                item {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Headphones, null, tint = palette.Tertiary, modifier = Modifier.size(spacing.IconLg))
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Podcast - ${audio.durationSec/60} min", style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                                Text(audio.status, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Aide
        if (dashboard.helpThreads.isNotEmpty()) {
            item { Text("Demandes d'aide", style = typo.TitleMedium, fontWeight = FontWeight.Bold) }
            items(dashboard.helpThreads.take(3)) { thread ->
                item {
                    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Help, null, tint = palette.Info, modifier = Modifier.size(spacing.IconLg))
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(thread.sujet, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                                Text(thread.statut, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// MODALS
// ════════════════════════════════════════════════════════════════

@Composable
fun GenerateFlashcardsModal(
    documentId: String,
    initialText: String,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    var text by remember { mutableStateOf(initialText) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Générer des flashcards", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Sélectionnez un passage dans le document, puis collez-le ici :", style = typo.BodyMedium)
                androidx.compose.material3.TextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texte à convertir") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 10,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onGenerate(text); onDismiss() }) { Text("Générer", style = typo.LabelLarge) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun CreateStudySessionModal(
    onDismiss: () -> Unit,
    onCreate: (com.sect.mobile.shared.domain.usecase.examprep.CreateStudySessionParams) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    var titre by remember { mutableStateOf("") }
    var typeSeance by remember { mutableStateOf("REVISION") }
    var dateDebut by remember { mutableStateOf("") }
    var dateFin by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Planifier une session", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                androidx.compose.material3.TextField(value = titre, onValueChange = { titre = it }, label = { Text("Titre *") }, modifier = Modifier.fillMaxWidth())
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    androidx.compose.material3.Text(text = "Type", style = typo.LabelMedium)
                    androidx.compose.foundation.layout.Row {
                        listOf("LECTURE" to "Lecture", "EXERCICES" to "Exercices", "REVISION" to "Révision").forEach { (val, label) ->
                            androidx.compose.material3.RadioButton(selected = typeSeance == val, onClick = { typeSeance = val }, modifier = Modifier.padding(end = spacing.GapMd))
                            Text(label, style = typo.BodySmall)
                        }
                    }
                }
                androidx.compose.material3.TextField(value = dateDebut, onValueChange = { dateDebut = it }, label = { Text("Début (ISO) *") }, modifier = Modifier.fillMaxWidth())
                androidx.compose.material3.TextField(value = dateFin, onValueChange = { dateFin = it }, label = { Text("Fin (ISO) *") }, modifier = Modifier.fillMaxWidth())
                androidx.compose.material3.TextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                onCreate(com.sect.mobile.shared.domain.usecase.examprep.CreateStudySessionParams(titre, typeSeance, dateDebut, dateFin, emptyList(), notes.ifBlank { null }))
                onDismiss()
            }) { Text("Créer", style = typo.LabelLarge) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun GenerateAudioModal(
    documentId: String,
    onDismiss: () -> Unit,
    onGenerate: (String, Float) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    var voice by remember { mutableStateOf("default") }
    var speed by remember { mutableStateOf(1.0f) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Générer un podcast", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Voix : $voice", style = typo.BodyMedium)
                androidx.compose.foundation.layout.Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2.0f, steps = 6)
                Text("Vitesse : ${speed}x", style = typo.BodyMedium)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onGenerate(voice, speed); onDismiss() }) { Text("Générer", style = typo.LabelLarge) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) }
        },
    )
}

@Composable
fun CreateHelpThreadModal(
    documentId: String,
    chapterId: String?,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    var question by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Demander de l'aide", style = typo.TitleLarge) },
        text = {
            Column(modifier = Modifier.padding(spacing.CardPadding).width(300.dp), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Text("Votre question sera envoyée à l'enseignant responsable du document.", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                androidx.compose.material3.TextField(value = question, onValueChange = { question = it }, label = { Text("Votre question *") }, modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 8)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onCreate(question); onDismiss() }) { Text("Envoyer", style = typo.LabelLarge) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Annuler", style = typo.LabelLarge) }
        },
    )
}

// ═════════════════════════════════════════════════════════════════
// HELPER COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun QuickActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(onClick = onClick, modifier = modifier.fillMaxWidth().height(100.dp), variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing.CardPadding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = palette.Primary, modifier = Modifier.size(spacing.IconXl))
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            Text(label, style = typo.LabelLarge.copy(fontWeight = FontWeight.Medium), color = palette.Primary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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

// ═════════════════════════════════════════════════════════════════
// EXAM PREP TAB EXTENSIONS
// ════════════════════════════════════════════════════════════════

import com.sect.mobile.shared.domain.model.examprep.ExamPrepTab

val ExamPrepTab.icon: androidx.compose.ui.graphics.vector.ImageVector
    get() = when (this) {
        ExamPrepTab.AUJOURDHUI -> Icons.Default.Home
        ExamPrepTab.COURS -> Icons.Default.Book
        ExamPrepTab.PROGRESSION -> Icons.Default.TrendingUp
        ExamPrepTab.OUTILS -> Icons.Default.Build
    }

val ExamPrepTab.label: String
    get() = when (this) {
        ExamPrepTab.AUJOURDHUI -> "Aujourd'hui"
        ExamPrepTab.COURS -> "Cours"
        ExamPrepTab.PROGRESSION -> "Progression"
        ExamPrepTab.OUTILS -> "Outils"
    }

import kotlinx.coroutines.channels.MutableSharedFlow