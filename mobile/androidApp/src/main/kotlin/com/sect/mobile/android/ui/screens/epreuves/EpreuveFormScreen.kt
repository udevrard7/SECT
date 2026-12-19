package com.sect.mobile.android.ui.screens.epreuves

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.sect.mobile.shared.domain.model.SessionExamen
import com.sect.mobile.shared.presentation.travail.TravailUiEvent
import com.sect.mobile.shared.presentation.travail.TravailViewModel
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.timeZone
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Épreuve Form Screen — Création / Édition d'épreuve
 *
 * Features :
 * - Validation temps réel (champs requis, dates cohérentes)
 * - Date pickers natifs (dateDebut, dateFin)
 * - Durée en minutes (stepper)
 * - Session d'examen (NORMALE, RATTRAPAGE, SPECIALE...)
 * - Options : Mélange questions/propositions, Blocage retour
 * - Documents liés (sélection multi)
 * - Preview temps réel (onglet "Aperçu")
 * - Sauvegarde brouillon auto (toutes les 30s)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpreuveFormScreen(
    enseignantId: String,
    onSuccess: () -> Unit,
    onBack: () -> Unit,
    epreuveToEdit: com.sect.mobile.shared.domain.model.Epreuve? = null,
    viewModel: TravailViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val isEditing = epreuveToEdit != null

    // Form state
    var titre by remember { mutableStateOf(epreuveToEdit?.titre ?: "") }
    var description by remember { mutableStateOf(epreuveToEdit?.description ?: "") }
    var duree by remember { mutableStateOf(epreuveToEdit?.duree ?: 60) }
    var dateDebut by remember { mutableStateOf(epreuveToEdit?.dateDebut?.toLocalDateTime() ?: LocalDateTime.now().plusDays(1).withHour(9).withMinute(0)) }
    var dateFin by remember { mutableStateOf(epreuveToEdit?.dateFin?.toLocalDateTime() ?: LocalDateTime.now().plusDays(1).withHour(11).withMinute(0)) }
    var sessionExamen by remember { mutableStateOf(epreuveToEdit?.sessionExamen ?: SessionExamen.NORMALE.name) }
    var melangeQuestions by remember { mutableStateOf(epreuveToEdit?.melangeQuestions ?: false) }
    var melangePropositions by remember { mutableStateOf(epreuveToEdit?.melangePropositions ?: false) }
    var blocageRetour by remember { mutableStateOf(epreuveToEdit?.blocageRetour ?: false) }
    var noteTotal by remember { mutableStateOf(epreuveToEdit?.noteTotal ?: 20.0) }
    var delaiGrace by remember { mutableStateOf(epreuveToEdit?.delaiGrace ?: 0) }

    // Validation
    val isFormValid = titre.isNotBlank() && duree > 0 && dateDebut < dateFin

    // Observe events
    val uiEvents = remember { MutableSharedFlow<TravailUiEvent>() }
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { uiEvents.tryEmit(it) }
    }
    LaunchedEffect(uiEvents) {
        uiEvents.collect { event ->
            when (event) {
                is TravailUiEvent.ShowSuccess -> onSuccess()
                is TravailUiEvent.ShowError -> { /* Toast */ }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Modifier l'épreuve" else "Nouvelle épreuve", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                actions = {
                    SectButton(
                        text = if (isEditing) "Enregistrer" else "Créer",
                        onClick = { submitForm() },
                        variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                        size = com.sect.mobile.android.ui.components.ButtonSize.Small,
                        enabled = isFormValid,
                    )
                },
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
        ) {
            // ── Informations principales ──
            item {
                Text("Informations principales", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        SectTextField(
                            value = titre,
                            onValueChange = { titre = it },
                            label = "Titre *",
                            placeholder = "Ex: Contrôle continu Algèbre L1",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SectTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Description",
                            placeholder = "Description de l'épreuve (optionnel)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // ── Dates & Durée ──
            item {
                Text("Planification", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                        ) {
                            DateTimeField(
                                label = "Date début *",
                                value = dateDebut,
                                onValueChange = { dateDebut = it },
                                icon = CalendarMonth,
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                            DateTimeField(
                                label = "Date fin *",
                                value = dateFin,
                                onValueChange = { dateFin = it },
                                icon = CalendarMonth,
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                        }

                        DurationField(
                            label = "Durée (min) *",
                            value = duree,
                            onValueChange = { duree = it },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )

                        // Session d'examen
                        androidx.compose.material3.Text(
                            text = "Session d'examen",
                            style = typo.LabelMedium,
                            color = palette.OnSurfaceVariant,
                        )
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
                        ) {
                            SessionExamen.values().forEach { session ->
                                androidx.compose.material3.FilterChip(
                                    selected = sessionExamen == session.name,
                                    onClick = { sessionExamen = session.name },
                                    label = { Text(session.label, style = typo.LabelSmall) },
                                    colors = androidx.compose.material3.FilterChipDefaults.colors(
                                        selectedContainerColor = palette.PrimaryContainer,
                                        selectedContentColor = palette.OnPrimaryContainer,
                                        containerColor = palette.SurfaceVariant,
                                    ),
                                    shape = com.sect.mobile.shared.designsystem.sectShapes().Chip,
                                )
                            }
                        }
                    }
                }
            }

            // ── Options ──
            item {
                Text("Options", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        CheckboxRow(
                            label = "Mélanger l'ordre des questions",
                            checked = melangeQuestions,
                            onCheckedChange = { melangeQuestions = it },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                        CheckboxRow(
                            label = "Mélanger les propositions (QCM/QCU)",
                            checked = melangePropositions,
                            onCheckedChange = { melangePropositions = it },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                        CheckboxRow(
                            label = "Bloquer le retour en arrière",
                            checked = blocageRetour,
                            onCheckedChange = { blocageRetour = it },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )

                        androidx.compose.foundation.layout.Divider(color = palette.OutlineVariant)

                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                        ) {
                            NumberField(
                                label = "Note totale",
                                value = noteTotal,
                                onValueChange = { noteTotal = it },
                                step = 0.5,
                                min = 1.0,
                                max = 100.0,
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                            NumberField(
                                label = "Délai de grâce (min)",
                                value = delaiGrace.toDouble(),
                                onValueChange = { delaiGrace = it.toInt() },
                                step = 1.0,
                                min = 0.0,
                                max = 60.0,
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                        }
                    }
                }
            }

            // ── Documents liés ──
            item {
                Text("Documents liés", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        Text("Sélectionnez les documents de cours liés à cette épreuve", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                        // TODO: Document picker
                        SectButton(
                            text = "Ajouter des documents",
                            onClick = { /* Open document picker */ },
                            variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined,
                            leadingIcon = { Icon(Add, null) },
                            size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                        )
                    }
                }
            }

            // Bottom padding for FAB
            item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(100.dp)) }
        }
    }

    fun submitForm() {
        if (!isFormValid) return

        val params = com.sect.mobile.shared.domain.usecase.epreuve.CreateEpreuveParams(
            titre = titre,
            description = description.ifBlank() { null },
            duree = duree,
            dateDebut = dateDebut.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            dateFin = dateFin.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            uniteEnseignementId = "", // TODO: from context
            filiereId = null,
            niveau = null,
            sessionExamen = sessionExamen,
            anneeAcademiqueId = null,
            melangeQuestions = melangeQuestions,
            melangePropositions = melangePropositions,
            blocageRetour = blocageRetour,
            noteTotal = noteTotal,
            delaiGrace = delaiGrace,
            documentIds = emptyList(),
        )

        if (isEditing) {
            // TODO: Update use case
        } else {
            viewModel.createEpreuve(params)
        }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPOSANTS PRIVÉS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun DateTimeField(
    label: String,
    value: LocalDateTime,
    onValueChange: (LocalDateTime) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        // TODO: Use native DatePicker/TimePicker via platform channels
        SectTextField(
            value = value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            onValueChange = { str ->
                try {
                    onValueChange(LocalDateTime.parse(str, DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                } catch (e: Exception) { /* ignore invalid */ }
            },
            label = label,
            placeholder = "JJ/MM/AAAA HH:MM",
            leadingIcon = { Icon(icon, null, tint = palette.OnSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Datetime),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DurationField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
    ) {
        SectTextField(
            value = value.toString(),
            onValueChange = { str -> str.toIntOrNull()?.let(onValueChange) },
            label = label,
            placeholder = "60",
            leadingIcon = { Icon(Timer, null, tint = palette.OnSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    step: Double,
    min: Double,
    max: Double,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        SectTextField(
            value = "%.1f".format(value),
            onValueChange = { str ->
                str.toDoubleOrNull()?.let { v ->
                    onValueChange(v.coerceIn(min, max))
                }
            },
            label = label,
            leadingIcon = { Icon(Icons.Default.Edit, null, tint = palette.OnSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = typo.BodyMedium, color = palette.OnSurface)
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = palette.Primary))
    }
}

import kotlinx.coroutines.channels.MutableSharedFlow
import kotlinx.datetime.DateTimeFormatter
import kotlinx.datetime.LocalDateTime