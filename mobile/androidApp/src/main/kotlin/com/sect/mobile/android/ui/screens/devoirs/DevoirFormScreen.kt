package com.sect.mobile.android.ui.screens.devoirs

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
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
import com.sect.mobile.shared.domain.model.TypeDevoir
import com.sect.mobile.shared.presentation.travail.TravailUiEvent
import com.sect.mobile.shared.presentation.travail.TravailViewModel
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.timeZone
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Devoir Form Screen — Création / Édition de devoir
 *
 * Features :
 * - Titre, description
 * - Dates début/fin (DateTime pickers)
 * - Type : INDIVIDUEL / GROUPE
 * - Note max
 * - Consignes
 * - Fichiers autorisés (extensions) + taille max
 * - Validation temps réel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevoirFormScreen(
    onSuccess: () -> Unit,
    onBack: () -> Unit,
    devoirToEdit: com.sect.mobile.shared.domain.model.Devoir? = null,
    viewModel: TravailViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val isEditing = devoirToEdit != null

    // Form state
    var titre by remember { mutableStateOf(devoirToEdit?.titre ?: "") }
    var description by remember { mutableStateOf(devoirToEdit?.description ?: "") }
    var dateDebut by remember { mutableStateOf(devoirToEdit?.dateDebut?.toLocalDateTime() ?: LocalDateTime.now().plusDays(1).withHour(9).withMinute(0)) }
    var dateFin by remember { mutableStateOf(devoirToEdit?.dateFin?.toLocalDateTime() ?: LocalDateTime.now().plusDays(7).withHour(23).withMinute(59)) }
    var typeDevoir by remember { mutableStateOf(devoirToEdit?.typeDevoir ?: TypeDevoir.INDIVIDUEL.name) }
    var noteMax by remember { mutableStateOf(devoirToEdit?.noteMax ?: 20.0) }
    var consignes by remember { mutableStateOf(devoirToEdit?.consignes ?: "") }
    var fichiersAutorises by remember { mutableStateOf(devoirToEdit?.fichiersAutorises?.joinToString(", ") ?: "pdf,docx,zip") }
    var tailleMaxMo by remember { mutableStateOf(devoirToEdit?.tailleMaxMo ?: 50) }

    val isFormValid = titre.isNotBlank() && dateDebut < dateFin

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
                title = { Text(if (isEditing) "Modifier le devoir" else "Nouveau devoir", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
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
            // ── Infos principales ──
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
                            placeholder = "Ex: Devoir maison Algorithmes",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SectTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Description",
                            placeholder = "Description du devoir (optionnel)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // ── Dates ──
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
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                            DateTimeField(
                                label = "Date fin *",
                                value = dateFin,
                                onValueChange = { dateFin = it },
                                palette = palette,
                                spacing = spacing,
                                typo = typo,
                            )
                        }
                    }
                }
            }

            // ── Type & Note ──
            item {
                Text("Type & Notation", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        // Type devoir
                        androidx.compose.material3.Text(text = "Type de devoir", style = typo.LabelMedium, color = palette.OnSurfaceVariant)
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
                        ) {
                            TypeDevoir.values().forEach { type ->
                                androidx.compose.material3.FilterChip(
                                    selected = typeDevoir == type.name,
                                    onClick = { typeDevoir = type.name },
                                    label = { Text(type.label, style = typo.LabelSmall) },
                                    colors = androidx.compose.material3.FilterChipDefaults.colors(
                                        selectedContainerColor = palette.PrimaryContainer,
                                        selectedContentColor = palette.OnPrimaryContainer,
                                        containerColor = palette.SurfaceVariant,
                                    ),
                                    shape = com.sect.mobile.shared.designsystem.sectShapes().Chip,
                                )
                            }
                        }

                        // Note max
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
                        NumberField(
                            label = "Note maximale",
                            value = noteMax,
                            onValueChange = { noteMax = it },
                            step = 0.5,
                            min = 1.0,
                            max = 100.0,
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }
                }
            }

            // ── Consignes & Fichiers ──
            item {
                Text("Consignes & Fichiers", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
            }
            item {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                    Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                        SectTextField(
                            value = consignes,
                            onValueChange = { consignes = it },
                            label = "Consignes",
                            placeholder = "Consignes pour les étudiants...",
                            modifier = Modifier.fillMaxWidth(),
                        )

                        SectTextField(
                            value = fichiersAutorises,
                            onValueChange = { fichiersAutorises = it },
                            label = "Extensions autorisées (séparées par des virgules)",
                            placeholder = "pdf,docx,zip",
                            modifier = Modifier.fillMaxWidth(),
                        )

                        NumberField(
                            label = "Taille max par fichier (Mo)",
                            value = tailleMaxMo.toDouble(),
                            onValueChange = { tailleMaxMo = it.toInt() },
                            step = 1.0,
                            min = 1.0,
                            max = 500.0,
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }
                }
            }

            // Bottom padding
            item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(100.dp)) }
        }
    }

    fun submitForm() {
        if (!isFormValid) return

        val params = com.sect.mobile.shared.domain.usecase.devoir.CreateDevoirParams(
            titre = titre,
            description = description.ifBlank() { null },
            dateDebut = dateDebut.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            dateFin = dateFin.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            uniteEnseignementId = "", // TODO
            filiereId = null,
            typeDevoir = typeDevoir,
            noteMax = noteMax,
            consignes = consignes.ifBlank() { null },
            fichiersAutorises = fichiersAutorises.split(",").map { it.trim() }.filter { it.isNotBlank() },
            tailleMaxMo = tailleMaxMo,
        )

        if (isEditing) {
            // TODO: Update use case
        } else {
            viewModel.createDevoir(params)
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
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        // TODO: Native DateTimePicker
        SectTextField(
            value = value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            onValueChange = { str ->
                try { onValueChange(LocalDateTime.parse(str, DateTimeFormatter.ISO_LOCAL_DATE_TIME)) } catch (e: Exception) {}
            },
            label = label,
            placeholder = "JJ/MM/AAAA HH:MM",
            leadingIcon = { Icon(Icons.Default.CalendarMonth, null, tint = palette.OnSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Datetime),
            modifier = Modifier.fillMaxWidth(),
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
                str.toDoubleOrNull()?.let { v -> onValueChange(v.coerceIn(min, max)) }
            },
            label = label,
            leadingIcon = { Icon(Icons.Default.Edit, null, tint = palette.OnSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

import kotlinx.coroutines.channels.MutableSharedFlow
import kotlinx.datetime.DateTimeFormatter
import kotlinx.datetime.LocalDateTime