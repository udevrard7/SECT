// SECT Mobile — Écrans Android Connectés aux ViewModels
package com.sect.mobile.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.sect.mobile.android.BuildConfig
import com.sect.mobile.android.ui.viewmodel.*
import org.koin.androidx.compose.koinViewModel
import com.sect.mobile.shared.domain.enum.Role
import com.sect.mobile.shared.domain.enum.StatutEpreuve
import com.sect.mobile.shared.domain.model.Epreuve

@OptIn(ExperimentalMaterial3Api::class)

// ══════════════════════════════════════════════════
// SPLASH SCREEN
// ══════════════════════════════════════════════════

@Composable
fun SplashScreen(
    authState: AuthState,
    onNavigateToLogin: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToWebRedirect: () -> Unit = {}
) {
    LaunchedEffect(authState) {
        when (authState) {
            is AuthState.Authenticated -> onNavigateToDashboard()
            is AuthState.RedirectToWeb -> onNavigateToWebRedirect()
            is AuthState.Unauthenticated -> onNavigateToLogin()
            is AuthState.Error -> onNavigateToLogin()
            // SECT-MOBILE-PARITY-P0 : défensif — le paiement bloquant ne survient
            // qu'au login interactif ; au démarrage on retombe sur l'écran de login.
            is AuthState.PaymentRequired -> onNavigateToLogin()
            AuthState.CheckingToken -> { /* Afficher splash */ }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SECT", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Système d'Évaluation", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator()
        }
    }
}

// ══════════════════════════════════════════════════
// WEB REDIRECT SCREEN — pour ADMIN / RESPONSABLE
// L'app mobile est réservée aux enseignants et étudiants
// ══════════════════════════════════════════════════

@Composable
fun WebRedirectScreen(
    userName: String,
    role: String,
    onBackToLogin: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val intent = remember {
        android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("https://sect-app.vercel.app")
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Bonjour $userName",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Votre rôle ($role) nécessite l'interface web",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "L'application mobile SECT est réservée aux enseignants et étudiants.\n" +
                "Pour accéder à toutes les fonctionnalités d'administration, utilisez la version web.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = { context.startActivity(intent) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ouvrir l'interface web")
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBackToLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Retour à la connexion")
            }
        }
    }
}

// ══════════════════════════════════════════════════
// LOGIN SCREEN
// ══════════════════════════════════════════════════

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateToPayment: (abonnementId: String, reason: String) -> Unit = { _, _ -> },
) {
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPasswordReset by remember { mutableStateOf(false) }

    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.loginError.collectAsState()
    val authState by viewModel.authState.collectAsState()

    // SECT-MOBILE-RESTORE-2 : distribution directe — sonde de mise à jour au
    // démarrage (best-effort silencieux) + bannière si version plus récente.
    val updateAvailable by viewModel.updateAvailable.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.checkAppUpdate(BuildConfig.VERSION_CODE) }

    // SECT-MOBILE-PARITY-P0 : garde anti-boucle — l'état PaymentRequired est
    // collant (StateFlow) ; sans garde, le retour système depuis l'écran de
    // paiement (popBackStack → LOGIN recomposé) re-déclencherait la navigation.
    // (val local : les propriétés déléguées interdisent le smart cast.)
    var handledPaymentRequired by remember { mutableStateOf<AuthState.PaymentRequired?>(null) }
    val currentAuthState = authState

    LaunchedEffect(currentAuthState) {
        when (currentAuthState) {
            is AuthState.Authenticated -> onLoginSuccess()
            is AuthState.RedirectToWeb -> onLoginSuccess() // Navigue vers WebRedirect via SPLASH
            // SECT-MOBILE-PARITY-P0 : 402 PAYMENT_REQUIRED → écran de paiement
            is AuthState.PaymentRequired -> {
                if (handledPaymentRequired != currentAuthState) {
                    handledPaymentRequired = currentAuthState
                    onNavigateToPayment(currentAuthState.abonnementId, currentAuthState.reason)
                }
            }
            else -> {}
        }
    }

    if (showPasswordReset) {
        PasswordResetSheet(
            viewModel = viewModel,
            onDismiss = { showPasswordReset = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // SECT-MOBILE-RESTORE-2 : bannière mise à jour (distribution directe
            // SANS Store — le téléchargement se fait depuis la page du dépôt).
            updateAvailable?.let { version ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Nouvelle version ${version.versionName} disponible",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "L'application se met à jour en téléchargeant la nouvelle version.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                // Ouvre la page de téléchargement (navigateur) :
                                // l'installation d'un APK relève du gestionnaire
                                // de fichiers Android, pas de l'app elle-même.
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(version.apkUrl))
                                )
                            }
                        ) {
                            Text("Télécharger la mise à jour")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Logo
            Text("SECT", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Système d'Évaluation Casse-Tête", style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(48.dp))

            // Form
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text("Email ou Matricule") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Mot de passe") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading
            )

            error?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { viewModel.login(identifier, password) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                enabled = !isLoading && identifier.isNotBlank() && password.isNotBlank()
            ) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("Se connecter")
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = { showPasswordReset = true }) {
                Text("Mot de passe oublié ?")
            }
        }
    }
}

@Composable
private fun PasswordResetSheet(
    viewModel: AuthViewModel,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var success by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mot de passe oublié") },
        text = {
            if (success) {
                Text("Si un compte existe avec cet email, un lien de réinitialisation a été envoyé.")
            } else {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            if (!success) {
                TextButton(
                    onClick = {
                        viewModel.requestPasswordReset(email) { success = true }
                    },
                    enabled = email.isNotBlank()
                ) { Text("Envoyer") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

// ══════════════════════════════════════════════════
// DASHBOARD SCREEN
// ══════════════════════════════════════════════════

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToEpreuves: () -> Unit,
    onNavigateToMessagerie: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToResultats: () -> Unit = {},
    onNavigateToCorrections: () -> Unit = {},
    onNavigateToTravail: () -> Unit = {}
) {
    val user by viewModel.user.collectAsState()
    val upcomingEpreuves by viewModel.upcomingEpreuves.collectAsState()
    // Stats dérivées des épreuves à venir (le VM expose enseignantStats / etudiantStats séparément,
    // non fusionnés en une seule propriété `stats`).
    val upcomingList = (upcomingEpreuves as? UiState.Success)?.data ?: emptyList()
    val totalEpreuves = upcomingList.size
    val enCours = upcomingList.count { it.statut == StatutEpreuve.EN_COURS }
    val planifiees = upcomingList.count { it.statut == StatutEpreuve.PLANIFIEE }
    val isEnseignant = viewModel.isEnseignant

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // ── En-tête : bienvenue + avatar (navigue vers Profil) ──
        // SECT-MOBILE-NAV-PHASE-A : Profil n'est plus dans la bottom bar.
        // L'avatar dans la TopBar du Dashboard est le point d'entrée principal.
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Bonjour, ${user?.name?.split(" ")?.firstOrNull() ?: "..."}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isEnseignant) "Enseignant" else "Étudiant",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Avatar cliquable → Profil
                IconButton(onClick = onNavigateToProfile) {
                    Icon(Icons.Default.AccountCircle, "Profil", modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // ── Stats rapides ──
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Épreuves", totalEpreuves.toString(), Modifier.weight(1f))
                StatCard("En cours", enCours.toString(), Modifier.weight(1f))
                StatCard("À venir", planifiees.toString(), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // ── Documents de cours (ENSEIGNANT — SECT-MOBILE-PARITY-P0, upload R2) ──
        if (isEnseignant) {
            item { DocumentUploadCard() }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        // ── Titre section ──
        item {
            Text(
                if (isEnseignant) "Épreuves à surveiller" else "Mes épreuves à venir",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // ── Liste des épreuves ──
        when (upcomingEpreuves) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(
                    (upcomingEpreuves as UiState.Error).message,
                    color = MaterialTheme.colorScheme.error
                )
            }
            is UiState.Success -> {
                val epreuves = (upcomingEpreuves as UiState.Success).data
                if (epreuves.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.EventBusy,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Aucune épreuve à venir",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(epreuves, key = { it.id }) { epreuve ->
                        EpreuveCard(epreuve, onClick = onNavigateToEpreuves)
                    }
                }
            }
        }

        // ── Raccourci vers Travail (Épreuves + Devoirs) ──
        // SECT-MOBILE-NAV-PHASE-A : remplace "Voir toutes les épreuves"
        item {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onNavigateToTravail,
                modifier = Modifier.fillMaxWidth()
            ) {
 Text("Mon travail académique")
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }

        // ── Raccourci rôle-spécifique (SECT-MOBILE-NAV-1) ──
        // Étudiant → "Mes résultats" | Enseignant → "Corrections en attente"
        item {
            Spacer(modifier = Modifier.height(8.dp))
            if (isEnseignant) {
                OutlinedButton(
                    onClick = onNavigateToCorrections,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Corrections en attente")
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            } else {
                OutlinedButton(
                    onClick = onNavigateToResultats,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mes résultats")
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EpreuveCard(epreuve: Epreuve, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(epreuve.titre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${epreuve.duree} min · ${epreuve.questionCount ?: "?"} questions",
                    style = MaterialTheme.typography.bodySmall)
            }
            AssistChip(
                onClick = {},
                label = { Text(epreuve.statut.name, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

// ══════════════════════════════════════════════════
// EPREUVES LIST SCREEN
// ══════════════════════════════════════════════════

@Composable
fun EpreuvesScreen(
    viewModel: EpreuveViewModel,
    onEpreuveClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val epreuves by viewModel.epreuves.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.onSearchChanged(it) },
            label = { Text("Rechercher une épreuve...") },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            singleLine = true,
            leadingIcon = { Icon(androidx.compose.material.icons.Icons.Default.Search, null) }
        )

        // Filtres par statut
        ScrollableTabRow(selectedTabIndex = 0) {
            viewModel.statutOptions.forEachIndexed { index, (_, label) ->
                Tab(selected = false, onClick = { viewModel.onStatutFilterChanged(viewModel.statutOptions[index].first) },
                    text = { Text(label) })
            }
        }

        // Liste
        when (epreuves) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text((epreuves as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val list = (epreuves as UiState.Success).data
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(list, key = { it.id }) { epreuve ->
                        EpreuveCard(epreuve, onClick = { onEpreuveClick(epreuve.id) })
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════
// EPREUVE DETAIL / PASSATION / MESSAGERIE / PROFILE / SETTINGS
// (Ces écrans utilisent maintenant les ViewModels)
// ══════════════════════════════════════════════════

@Composable
fun EpreuveDetailScreen(
    epreuveId: String,
    viewModel: EpreuveViewModel,
    onStartPassation: () -> Unit,
    onBack: () -> Unit
) {
    val epreuveState by viewModel.selectedEpreuve.collectAsState()

    LaunchedEffect(epreuveId) { viewModel.loadEpreuveDetail(epreuveId) }

    when (val state = epreuveState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val epreuve = state.data
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text(epreuve.titre, style = MaterialTheme.typography.headlineMedium)
                Text("${epreuve.duree} min · ${epreuve.questionCount ?: 0} questions · ${epreuve.noteTotal} pts",
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(16.dp))

                epreuve.description?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Button(onClick = onStartPassation,
                    modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Commencer l'épreuve")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassationScreen(
    epreuveId: String,
    viewModel: PassationViewModel,
    onFinish: () -> Unit,
    onBack: () -> Unit
) {
    val session by viewModel.session.collectAsState()
    val remainingSeconds by viewModel.remainingSeconds.collectAsState()
    val currentIdx by viewModel.currentQuestionIndex.collectAsState()
    val localReponses by viewModel.localReponses.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val isTimeWarning by viewModel.isTimeWarning.collectAsState()
    // SECT-MOBILE-PARITY-P0 : photo d'identité pre-exam (verificationIdentite)
    val identityPhoto by viewModel.identityPhoto.collectAsState()

    // ═══ Capture photo d'identité (caméra système) ═══
    val context = LocalContext.current
    // Fichier temporaire exposé à l'app caméra via FileProvider (content://).
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<java.io.File?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            // Lecture + compression JPEG (max 1024px, qualité 85 — assez pour
            // l'identification, léger pour la base64 du POST identity-photo).
            val jpeg = readAndCompressJpeg(context, uri)
            if (jpeg != null) viewModel.uploadIdentityPhoto(jpeg)
            else viewModel.resetIdentityPhoto()
        }
        pendingCaptureFile?.delete()
        pendingCaptureFile = null
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(pendingCaptureUri ?: return@rememberLauncherForActivityResult)
        else viewModel.resetIdentityPhoto() // reste Pending : l'utilisateur peut retenter
    }

    /** Crée le fichier de capture et ouvre (après permission) l'app caméra. */
    val launchCapture: () -> Unit = {
        val (uri, file) = createIdentityCaptureFile(context)
        pendingCaptureUri = uri
        pendingCaptureFile = file
        cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    LaunchedEffect(epreuveId) { viewModel.startSession(epreuveId) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Timer bar
        TopAppBar(
            title = {
                Text(viewModel.formatTime(remainingSeconds),
                    color = if (isTimeWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(androidx.compose.material.icons.Icons.Default.Close, "Quitter")
                }
            }
        )

        // Question courante
        when (val s = session) {
            is UiState.Success -> {
                val epreuve = s.data.epreuve
                val questions = epreuve?.questions ?: emptyList()

                // SECT-MOBILE-PARITY-P0 : porte de vérification d'identité —
                // miroir du web (passation-page.tsx) : obligatoire si
                // proctoringActif && verificationIdentite, contournable
                // (« sera signalé »). Les questions restent masquées derrière.
                val photoRequired = epreuve?.proctoringActif == true &&
                        epreuve?.verificationIdentite == true
                val gateOpen = photoRequired &&
                        identityPhoto !is IdentityPhotoState.Done &&
                        identityPhoto !is IdentityPhotoState.Skipped

                if (gateOpen) {
                    IdentityPhotoGate(
                        state = identityPhoto,
                        onCapture = launchCapture,
                        onSkip = viewModel::skipIdentityPhoto,
                    )
                } else if (questions.isNotEmpty() && currentIdx < questions.size) {
                    val question = questions[currentIdx]
                    Column(modifier = Modifier.weight(1f).padding(16.dp)) {
                        Text("Question ${currentIdx + 1}/${questions.size}",
                            style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(question.enonce, style = MaterialTheme.typography.bodyLarge)

                        Spacer(modifier = Modifier.height(16.dp))

                        // Zone de réponse
                        val currentReponse = localReponses[question.id] ?: ""
                        OutlinedTextField(
                            value = currentReponse,
                            onValueChange = { viewModel.onReponseChanged(question.id, it) },
                            label = { Text("Votre réponse") },
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                    }

                    // Navigation
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.previousQuestion() },
                            enabled = currentIdx > 0, modifier = Modifier.weight(1f)) {
                            Text("Précédent")
                        }
                        if (currentIdx < questions.size - 1) {
                            Button(onClick = { viewModel.nextQuestion(questions.size) },
                                modifier = Modifier.weight(1f)) { Text("Suivant") }
                        } else {
                            Button(onClick = { viewModel.submitSession() },
                                enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                                if (isSubmitting) CircularProgressIndicator(strokeWidth = 2.dp)
                                else Text("Soumettre")
                            }
                        }
                    }
                }
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
fun MessagerieScreen(
    viewModel: MessagerieViewModel,
    onConversationClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsState()

    // SECT-MOBILE-PARITY-T1-ACTIVATION : démarrer le SSE temps réel à l'ouverture
    // de l'écran Messagerie (et l'arrêter à la fermeture). Avant ce fix, startRealtime()
    // existait mais n'était jamais appelé → pas de messages temps réel.
    DisposableEffect(Unit) {
        viewModel.startRealtime()
        onDispose {
            viewModel.stopRealtime()
        }
    }

    when (val state = conversations) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
        is UiState.Success -> {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.data, key = { it.id }) { conv ->
                    ListItem(
                        headlineContent = { Text(conv.titre ?: "Conversation") },
                        supportingContent = { Text(conv.type.name) },
                        leadingContent = {
                            Icon(androidx.compose.material.icons.Icons.Default.Chat, null)
                        },
                        modifier = Modifier.clickable { onConversationClick(conv.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    // SECT-ACCOUNT-SELF-DELETE-1 : compte supprimé → déconnexion locale +
    // retour au login (les sessions serveur sont déjà révoquées par le backend).
    onAccountDeleted: () -> Unit = {},
) {
    val userState by viewModel.user.collectAsState()
    val deletionState by viewModel.deletion.collectAsState()

    LaunchedEffect(deletionState) {
        if (deletionState is AccountDeletionState.Deleted) onAccountDeleted()
    }

    when (val state = userState) {
        is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
        is UiState.Success -> {
            val user = state.data
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // ── En-tête profil ──
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(user.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            AssistChip(onClick = {}, label = { Text(user.role.name) })
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // ── Infos ──
                item {
                    Text("Informations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            user.etablissement?.let { InfoRow("Établissement", it.nom) }
                            user.filiere?.let { InfoRow("Filière", it.nom) }
                            user.matricule?.let { InfoRow("Matricule", it) }
                            InfoRow("Rôle", user.role.name)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // ── Paramètres ──
                item {
                    Text("Paramètres", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("SECT Mobile v1.0.0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Système d'Évaluation Casse-Tête", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // ── SECT-ACCOUNT-SELF-DELETE-1 : suppression de compte (RGPD) ──
                item {
                    DeleteAccountSection(
                        deletionState = deletionState,
                        onRequestDelete = viewModel::deleteOwnAccount,
                        onDismiss = viewModel::dismissDeletion,
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════
// SECT-ACCOUNT-SELF-DELETE-1 : suppression de compte self-service
// ══════════════════════════════════════════════════

@Composable
private fun DeleteAccountSection(
    deletionState: AccountDeletionState,
    onRequestDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    val failed = deletionState as? AccountDeletionState.Failed

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Supprimer mon compte",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Vous pouvez supprimer votre compte à tout moment (RGPD). " +
                    "Vos données sont conservées 90 jours dans la corbeille " +
                    "RGPD puis purgées définitivement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    password = ""
                    showConfirm = true
                },
                enabled = deletionState !is AccountDeletionState.Deleting,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) { Text("Supprimer mon compte") }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = {
                if (deletionState !is AccountDeletionState.Deleting) {
                    showConfirm = false
                    onDismiss()
                }
            },
            title = { Text("Confirmer la suppression") },
            text = {
                Column {
                    Text(
                        "Cette action est définitive. Saisissez votre mot de passe " +
                            "pour confirmer la suppression de votre compte.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            onDismiss()
                        },
                        label = { Text("Mot de passe") },
                        singleLine = true,
                        enabled = deletionState !is AccountDeletionState.Deleting,
                        isError = failed != null,
                        supportingText = failed?.let { { Text(it.message) } },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                if (deletionState is AccountDeletionState.Deleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).padding(horizontal = 8.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    TextButton(
                        onClick = { onRequestDelete(password) },
                        enabled = password.isNotBlank(),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) { Text("Supprimer définitivement") }
                }
            },
            dismissButton = {
                if (deletionState !is AccountDeletionState.Deleting) {
                    TextButton(onClick = {
                        showConfirm = false
                        onDismiss()
                    }) { Text("Annuler") }
                }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

// ══════════════════════════════════════════════════
// SETTINGS SCREEN
// ══════════════════════════════════════════════════

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit
) {
    var isDarkTheme by remember { mutableStateOf(false) }
    var isBiometricEnabled by remember { mutableStateOf(false) }
    var isNotificationEnabled by remember { mutableStateOf(true) }
    var isAutoSaveEnabled by remember { mutableStateOf(true) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("Paramètres", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(24.dp))
        }

        // ── Apparence ──
        item {
            Text("Apparence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.material.icons.Icons.Default.DarkMode, "Thème sombre")
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Thème sombre")
                    }
                    Switch(checked = isDarkTheme, onCheckedChange = { isDarkTheme = it })
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }

        // ── Sécurité ──
        item {
            Text("Sécurité", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.material.icons.Icons.Default.Fingerprint, "Biométrie")
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Authentification biométrique")
                            Text("Face ID / Empreinte digitale", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = isBiometricEnabled, onCheckedChange = { isBiometricEnabled = it })
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }

        // ── Examens ──
        item {
            Text("Examens", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.material.icons.Icons.Default.Notifications, "Notifications")
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Notifications examens")
                    }
                    Switch(checked = isNotificationEnabled, onCheckedChange = { isNotificationEnabled = it })
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.material.icons.Icons.Default.Save, "Auto-save")
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Sauvegarde automatique")
                            Text("Toutes les 30 secondes pendant l'examen", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = isAutoSaveEnabled, onCheckedChange = { isAutoSaveEnabled = it })
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }

        // ── Informations ──
        item {
            Text("Informations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.material.icons.Icons.Default.Info, "Version")
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("SECT Mobile v1.0.0")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Système d'Évaluation Casse-Tête", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }

        // ── Déconnexion ──
        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(androidx.compose.material.icons.Icons.Default.Logout, "Déconnexion")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Déconnexion")
            }
        }
    }
}

// ══════════════════════════════════════════════════
// RESULTS SCREEN
// ══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    epreuveId: String,
    viewModel: PassationViewModel,
    onBack: () -> Unit
) {
    val session by viewModel.session.collectAsState()

    LaunchedEffect(epreuveId) {
        // La session est déjà chargée depuis la passation
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Résultats") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                }
            }
        )

        when (val s = session) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(onClick = onBack) { Text("Retour") }
                    }
                }
            }
            is UiState.Success -> {
                val sessionData = s.data
                LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    // Score principal
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Note obtenue", style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(modifier = Modifier.height(8.dp))
                                val note = sessionData.note ?: 0.0
                                val noteTotal = sessionData.epreuve?.noteTotal ?: 20.0
                                Text(
                                    "${"%.1f".format(note)}/$noteTotal",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (note >= noteTotal / 2) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val percentage = if (noteTotal > 0) (note / noteTotal * 100).toInt() else 0
                                Text("$percentage%", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Détails session
                    item {
                        Text("Détails de la session", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Statistiques rapides
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val reponses = sessionData.reponses ?: emptyList()
                            val answered = reponses.count { it.contenu != null }
                            val totalQ = sessionData.epreuve?.questionCount ?: reponses.size
                            StatCard("Répondu", "$answered/$totalQ", Modifier.weight(1f))
                            StatCard("Alertes", "${sessionData.proctoringAlerts}", Modifier.weight(1f))
                            StatCard("Pénalité", "${"%.1f".format(sessionData.penaliteProctoring ?: 0.0)}pt", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Détail par question
                    if (sessionData.reponses?.isNotEmpty() == true) {
                        item {
                            Text("Détail par question", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        items(sessionData.reponses!!, key = { it.id }) { reponse ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Question ${reponse.questionId.takeLast(4)}",
                                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        reponse.contenu?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        reponse.feedbackAi?.let {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("IA : $it", style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        val noteQ = reponse.note ?: reponse.noteAi
                                        if (noteQ != null) {
                                            Text("${"%.1f".format(noteQ)} pt",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (noteQ > 0) MaterialTheme.colorScheme.primary
                                                       else MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════
// CONVERSATION SCREEN
// ══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    conversationId: String,
    viewModel: MessagerieViewModel,
    onBack: () -> Unit
) {
    val messages by viewModel.messages.collectAsState()
    val messageText by viewModel.messageText.collectAsState()
    val isSending by viewModel.isSending.collectAsState()

    LaunchedEffect(conversationId) { viewModel.selectConversation(conversationId) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        TopAppBar(
            title = { Text("Conversation") },
            navigationIcon = {
                IconButton(onClick = {
                    viewModel.backToConversations()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                }
            }
        )

        // Messages
        when (val state = messages) {
            is UiState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    reverseLayout = true
                ) {
                    items(state.data, key = { it.id }) { message ->
                        val isMe = message.expediteurId == viewModel.selectedConversationId.value
                        MessageBubble(
                            message = message,
                            isMe = isMe
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        // Input zone
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { viewModel.onMessageTextChanged(it) },
                    placeholder = { Text("Écrire un message...") },
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                    enabled = !isSending
                )
                IconButton(
                    onClick = { viewModel.sendMessage() },
                    enabled = messageText.isNotBlank() && !isSending
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, "Envoyer",
                            tint = if (messageText.isNotBlank()) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: com.sect.mobile.shared.domain.model.Message, isMe: Boolean) {
    val alignment = if (isMe) Alignment.End else Alignment.Start
    val color = if (isMe) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer
                   else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = color,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (!isMe) {
                    message.expediteur?.name?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
                Text(message.contenu, style = MaterialTheme.typography.bodyMedium, color = textColor)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    message.createdAt.toString().take(19),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.6f)
                )
            }
        }
    }
}

// Extension pour clickable sur ListItem — déjà importé via androidx.compose.foundation.clickable

// ══════════════════════════════════════════════════
// SECT-MOBILE-PARITY-P0 : VÉRIFICATION D'IDENTITÉ (pre-exam)
// ══════════════════════════════════════════════════

/**
 * Porte affichée avant les questions quand l'épreuve exige une photo
 * d'identité (proctoringActif + verificationIdentite). Miroir du web :
 * capture obligatoire pour commencer, refus possible (« sera signalé »).
 */
@Composable
private fun IdentityPhotoGate(
    state: IdentityPhotoState,
    onCapture: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Vérification d'identité",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Cette épreuve exige une photo d'identité avant de commencer. " +
                        "Elle sert uniquement à la surveillance de l'examen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))

                when (state) {
                    is IdentityPhotoState.Uploading -> {
                        CircularProgressIndicator(strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Envoi de la photo…", style = MaterialTheme.typography.bodySmall)
                    }

                    is IdentityPhotoState.Failed -> {
                        Text(
                            state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onCapture,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Réessayer") }
                    }

                    else -> {
                        Button(
                            onClick = onCapture,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text("Prendre ma photo") }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onSkip) {
                    Text("Plus tard — sera signalé", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/**
 * Fichier temporaire (cache/identity) + URI FileProvider pour l'app caméra.
 * Le même couple (uri, fichier) est conservé par l'appelant pour lecture/nettoyage.
 */
private fun createIdentityCaptureFile(
    context: android.content.Context,
): Pair<Uri, java.io.File> {
    val dir = java.io.File(context.cacheDir, "identity").apply { mkdirs() }
    val file = java.io.File(dir, "photo_${System.currentTimeMillis()}.jpg")
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    return uri to file
}

/**
 * Lit l'image capturée et la compresse en JPEG (max 1024 px, qualité 85) —
 * assez fin pour l'identification, assez léger pour le base64 du POST.
 */
private fun readAndCompressJpeg(context: android.content.Context, uri: Uri): ByteArray? {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return null
        val maxDim = maxOf(bmp.width, bmp.height)
        val scale = if (maxDim > 1024) 1024f / maxDim else 1f
        val scaled = if (scale < 1f) {
            android.graphics.Bitmap.createScaledBitmap(
                bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true
            )
        } else {
            bmp
        }
        val out = java.io.ByteArrayOutputStream()
        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    } catch (_: Exception) {
        null
    }
}

// ══════════════════════════════════════════════════
// SECT-MOBILE-PARITY-P0 : DOCUMENTS DE COURS (enseignant, upload R2)
// ══════════════════════════════════════════════════

/** Types de fichiers acceptés — miroir du backend (PDF, DOCX, TXT, MD…). */
private val DocumentMimeTypes = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "text/plain",
    "text/markdown",
    "text/csv",
)

/**
 * Carte du dashboard enseignant : import d'un document de cours.
 * POST /api/documents (multipart) → R2 côté serveur + notification
 * des étudiants de la filière de l'UE rattachée.
 */
@Composable
private fun DocumentUploadCard() {
    val uploadVM: DocumentUploadViewModel = koinViewModel()
    val state by uploadVM.state.collectAsState()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            // Nom d'affichage (SAF) + type MIME réels du document choisi.
            var fileName = "document"
            context.contentResolver.query(
                uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) fileName = cursor.getString(0) ?: fileName
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val bytes = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (_: Exception) {
                null
            }
            if (bytes != null && bytes.isNotEmpty()) {
                uploadVM.upload(fileName, mime, bytes)
            } else {
                uploadVM.localError("Impossible de lire le fichier sélectionné")
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.UploadFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Documents de cours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Publiez un PDF pour vos étudiants (le texte est extrait pour l'Exam-Prep).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (val st = state) {
                is DocumentUploadState.Uploading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Envoi de « ${st.fileName} »…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                is DocumentUploadState.Success -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "« ${st.fileName} » publié — ${st.message}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = uploadVM::reset) { Text("Importer un autre document") }
                }

                is DocumentUploadState.Error -> {
                    Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { picker.launch(DocumentMimeTypes) },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) { Text("Réessayer") }
                }

                DocumentUploadState.Idle -> {
                    OutlinedButton(
                        onClick = { picker.launch(DocumentMimeTypes) },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) { Text("Importer un document") }
                }
            }
        }
    }
}
