# ADR-0014 : Worker Rust — file de jobs PostgreSQL pour les traitements lourds asynchrones

| Champ | Valeur |
|---|---|
| **Statut** | Proposé (tutorat) → **DÉCIDÉ (exploitant, 18/12/2026 — « je valide tous selon tes recommandations ») et LIVRÉ en prod (18/12, SECT-RUST-WORKER-1 ; 19/12, SECT-RUST-WORKER-2 — §5)** |
| **Date** | 18 décembre 2026 |
| **Décideurs** | Ulrich EVRARD (exploitant), Z.ai Code (tutorat) |
| **Parent** | ADR-0006 (backend OCI), ADR-0013 (BD hybride Neon × OCI — cadences §11.4), FIX-5 (similarity), SECT-OCI-DEPLOY-NATIVE (pipeline binaire natif) |

## 1. Question posée

L'exploitant a prescrit l'introduction d'un worker Rust : « Go garde 100 %
du routage HTTP, de l'authentification, du CRUD simple et des connexions
clients ; Rust prend le calcul lourd (parsing, traitement massif de
fichiers/données, crypto, compression, moteurs de règles complexes,
CPU/RAM intensif). Canal principal = une table jobs PostgreSQL asynchrone
(JSONB, pending/processing/done/failed, attempts, lastError) — exception
gRPC/Protobuf uniquement si une opération lourde devait devenir
synchrone < 50-100 ms. »

La Phase 1 (audit read-only, SECT-AUDIT-2026-12) avait livré le bottleneck
map : 17 workers Go, dont 6 files événementielles IA (IO-bound, dépendances
API externes) et un worker de **calcul pur** — `similarity_worker.go`
(FIX-5) : détection de fraude post-exam, paires n·(n−1)/2, trigrammes
Jaccard / token sets — exactement la catégorie « CPU/RAM intensif »
prescrite pour Rust.

## 2. Décision

1. **File générique `jobs`** (migration 000144) : `id/type/payload JSONB/
   status/priority/attempts/maxAttempts/lastError/runAfter/lockedAt/
   lockedBy/…`, RLS system-only (`jobs_all_system`, pattern 000108), claim
   `FOR UPDATE SKIP LOCKED` (pattern promotion_worker §13).
2. **Worker Rust `worker-rs/`** (binaire `sect-worker`, systemd
   `sect-worker.service` sur VM2) : claim → process (transaction dédiée,
   claims RLS identiques au Go : `SET LOCAL app.claims.user_id=
   'system-worker'` + `role='ADMIN'`) → finalize done/failed/retry-backoff ;
   **reaper** des `processing` orphelins (> 20 min), purge des `done` > 7 j,
   **cadence adaptative portée de cadence.go** (ADR-0013 §11.4 : planchers
   nuit/jour, grille horaire — le compute Neon peut suspendre la nuit).
3. **Première tâche migrée : `similarity.epreuve`** — port à l'identique de
   similarity_worker.go (algorithmes byte-level identiques, insertion
   `SimilarityReport` idempotente ON CONFLICT). Amélioration audit : les
   réponses sont chargées en UNE requête agrégée (`jsonb_object_agg`) au lieu
   du N+1 session→réponses du Go.
4. **Feature flag `USE_RUST_WORKER`** (défaut **false**) : true → le worker
   Go similarity enfile des jobs (avec filtre ≥ 2 sessions comparables +
   dédoublonnage 24 h) ; false → le path Go **complet est conservé** —
   retour arrière immédiat (`sect.env` + `systemctl restart sect-api`),
   sans perte (la file survit, les jobs non-`done` restent traitables).
5. **gRPC délibérément absent** (aucune opération lourde ne nécessite de
   réponse synchrone < 100 ms — l'anti-plagiat post-exam est asynchrone par
   nature). Le canal resterait l'exception à évaluer par ADR dédiée.

## 3. Déploiement & exploitation

- `deploy-oci.yml` : job `deploy-rust-worker` — build amd64+arm64 (cross
  gcc-aarch64 pour ring/rustls — parité MIGRATION-A1.md), scp, unité
  systemd (source de vérité `deploy/oci/sect-worker.service`), swap avec
  backup `.prev` + rollback auto, `changes` (dorny/paths-filter) : un push
  `worker-rs/**` seul ne redémarre PAS sect-api (et inversement) ;
  `workflow_dispatch` force les deux.
- Premier déploiement : seed-once `USE_RUST_WORKER=true` dans sect.env.
- Render (standby) : **non concerné** — API-only (`WORKERS_ENABLED=false`),
  le worker Rust n'y est pas déployé ; la file est vidée par l'unique
  primaire VM2 (pas de double-consommation possible : claims SKIP LOCKED
  verrouillent, mais un seul consommateur de toute façon).
- Rollback complet : `USE_RUST_WORKER=false` + restart sect-api (retour
  Go 100 %) ; `systemctl stop/disable sect-worker` si retrait total ;
  migration 000144 `.down.sql` fournie (après bascule + arrêt du service).

## 4. Conséquences

- **+** Le calcul pur quitte le process sect-api (GOMEMLIMIT 512 MiB :
  une grosse épreuve n'éclipse plus l'API) ; consommation mesurable de la
  file (pending/processing/done/failed + lastError par job) ;
- **+** Toute future tâche lourde a un chemin balisé (type + payload +
  handler Rust) sans toucher au routage Go ;
- **−** Un binaire et un service de plus à opérer (unité, logs, .prev) —
  couverts par le pipeline CI existant ;
- **−** Latence end-to ajoutée = un tick d'enqueue (≤ 15 min VM2) + un
  poll (≤ 15 min, planchers ADR-0013) — acceptable pour de l'asynchrone
  post-exam, documenté pour ne pas dégrader le budget CU Neon (le poll
  nocturne reste aligné sur la grille des autres workers).

## 5. Candidatures suivantes — statut après audit (décision exploitant)

L'audit Phase 1 listait : extraction de documents (R2/PDF —
`document_extraction.go`), audio/lecture vocale (IO + transcode),
agrégats analytiques. La même autorisation (« je valide tous selon tes
recommandations… execute l'ensemble des tâches ») a couvert l'audit ET
l'exécution ; conclusions (SECT-RUST-WORKER-2, 18-19/12) :

1. **Extraction de documents — MIGRÉE (SECT-RUST-WORKER-2)** : c'était le
   gourmand le plus visible (budget 45 s en SYNCHRONE dans la requête
   HTTP d'upload, sous-processus qpdf/pdftotext + parsing 50 Mo en RAM
   du process API). Job `document.extract` (URL présignée R2 24 h) →
   Rust extrait (port byte-identique) → chaîne `document.analyze`
   consommée par le worker Go (l'IA et son failover restent Go — IO-bound).
   Repli Go automatique par upload si présignature/enqueue échouent.
2. **Audio/lecture vocale — RESTE GO** : la chaîne est IO-bound (script
   LLM + synthèse TTS Gemini/MeloTTS/Voxtral) avec machine à états
   failover/cooldown/quota couplée aux providers en base ; le « calcul »
   (concat WAV/MP3 = memcpy, durée = estimation bitrate) est trivial.
   La lecture vocale est de plus une requête client SYNCHRONE — Go garde
   les connexions clients (prescription).
3. **Agrégats analytiques — RESTENT SQL/Go** : le calcul vit dans
   Postgres (COUNT/AVG/GROUP BY, fonctions SECURITY DEFINER « agrégats
   année courante ») et les lectures analytiques routent déjà vers la
   réplique locale `sect_replica` (ADR-0013 §6 Phase 3). Rapatrier des
   lignes vers un worker Rust serait strictement pire (bande passante +
   CU Neon).

Toute future migration suit le même protocole : audit d'abord, feature
flag, path Go conservé, E2E vérifié. **Nouvel invariant issu de -2 : les
claims sont TYPÉS** — chaque consommateur (Rust comme Go) ne claim que
les types qu'il sait traiter (`RUST_HANDLED_TYPES` côté Rust, filtre
`type='…'` côté Go) : jamais de claim croisé entre consommateurs.

## 6. SECT-PERF-1 — vigilances du rapport d'audit Phase 1 + durabilité des corrections IA (19 décembre 2026)

Le rapport d'audit Phase 1 (§ « Vigilances SQL/Go rapides ») listait 7
points à corriger en dehors de toute migration Rust, plus la
recommandation : « Corrections IA — l'insertion devrait migrer vers la
table jobs pour la durabilité (suppression du drop silencieux) ». État
après SECT-RUST-WORKER-1/-2, application intégrale :

1. **SetClaimsTx — 1 aller-retour au lieu de 3-5** (`db.go`) : un seul
   `SELECT set_config(...)×N` (littéraux échappés, is_local=true —
   patron prouvé en prod dans correction_worker) remplace les SET LOCAL
   successifs. ~482 sites `WithTx` bénéficient d'office. Équivalence
   sémantique vérifiée E2E sur Neon (filière absente → NULL ;
   post-transaction → `''`, normalisé par `current_user_id()` =
   `NULLIF(current_setting(...), '')` — même comportement que SET LOCAL).
2. **Submit — batch des scores auto-gradés** (`UpdateReponseScores`,
   1 transaction `unnest` au lieu de ~40 × 6 aller-retours au pic de
   fin d'épreuve). Claims étudiant posés une fois, erreurs non bloquantes
   comme l'ancien `_ =` par réponse.
3. **Migration 000145** : index `AIFailoverEvent(createdAt)` +
   `Question(auteurId)` + policy `AIFailoverEvent_delete_system`
   (is_system()) — la purge de rétention 90 j est implémentée côté Go
   (`cleanup_worker.purgeAIFailoverEvents`, même cycle 24 h) : la table
   n'est plus append-only à vie (« le pire constat » de l'audit).
4. **Q&A RAG exam-prep — troncature du prompt** à 80 000 caractères
   (`examPrepQAMaxDocChars`, rune-safe, marqueur explicite) : le
   document entier (jusqu'à 400 k caractères) ne part plus dans chaque
   prompt étudiant.
5. **Corrections IA — file DURABLE `correction.grade`** (la
   recommandation centrale) : les deux sites de push `CorrectionQueue`
   (certificat + correction_enhanced — les seuls encore en drop
   silencieux, les autres files avaient déjà leur 503) insèrent dans la
   table `jobs` quand `USE_JOBS_CORRECTION=true` (flag, défaut false) ;
   le consommateur Go `CorrectionWorker.StartJobsConsumer` (miroir du
   consommateur `document.analyze` prouvé en prod) claim typé
   `FOR UPDATE SKIP LOCKED` → `processCorrectionJob` inchangé (IO-bound
   LLM, failover Go) → `done`. L'exécution ne migre PAS (rapport :
   « RESTENT EN GO ») — seule l'INSERTION devient durable : un INSERT
   échoue visiblement et survit aux redémarrages. Retour arrière :
   env + restart (le consommateur draine la file résiduelle).
   Invariant claims typés respecté : `correction.grade` n'est pas dans
   `RUST_HANDLED_TYPES` — jamais claimé par Rust.
6. **Repli d'extraction — lecture stream bornée** :
   `EnsureContenuTexte` (voie flag-off/fallback) lit via
   `DownloadStream` + `io.LimitReader` plafonné 50 Mo (fini le
   `io.ReadAll` non borné de `Download`) — objet anormalement gros =
   note explicite au lieu d'épuiser la RAM du process API.
7. **MonitoringEvent — batch `unnest`** (`Recorder.writeEvents`) :
   lot de 20 / tick 2 s / flush immédiat sur CRITICAL (latence
   d'alerte ADR-0011 §6 inchangée) — 1 transaction par lot au lieu
   de 1 par événement. Mêmes sémantiques NULLIF/duree/statut.

**Vigilances restantes explicites** (écartées en conscience, pas
oubliées) : TTS bytes → Rust (rejeté par audit §5.2 — chaîne IO-bound
synchrone client) ; purge bibliothèque + deletes R2 → Rust (« plus
tard » du rapport — candidat SECT-RUST-WORKER-3 le jour où le volume
le justifiera) ; promotion N+1 et SSE-poll enseignant (hors périmètre
des vigilances listées).

## 7. SECT-RUST-WORKER-RESILIENCE-1 — résilience de la délégation Go → Rust (décembre 2026)

L'ADR ci-dessus livrait le canal et la première migration ; il restait à
parer l'indisponibilité du worker lui-même (processus arrêté, VM suspendue,
backlog qui ne recule plus) : jusqu'ici les jobs s'empilaient sans que Go
sache que la file était morte. Quatre décisions, sans changement visible
pour les utilisateurs ni suppression de chemin :

1. **Contrat d'enveloppe VERSIONNÉ** : chaque payload porte `"version": 1`
   (jobs.ContractVersion côté Go, `handlers::CONTRACT_VERSION` côté Rust).
   Le worker applique `contract_gate` AVANT tout dispatch : version inconnue
   ou illisible = échec PERMANENT explicite (un contrat incompris ne se retry
   pas à l'infini), absence de `version` = version 1 (transition sans
   rupture pour les jobs en file pendant un déploiement croisé). Les
   producteurs Go sont typés + `encoding/json` (le `%q` Go n'est pas de
   l'échappement JSON).
2. **Statut final CONFIRMÉ en base** : un INSERT réussi ne prouve rien sur
   une exécution asynchrone. `jobs.LookupJob` / `AwaitOutcome` (lecture du
   statut terminal par identifiant, attente bornée par le contexte) et
   `jobs.ConfirmOutcome` (UPDATE garde : un statut terminal reçu deux fois
   est IGNORÉ — pas de second `finishedAt`, pas de double comptage). Les
   consommateurs Go (`document.analyze`, `correction.grade`) finalisent
   désormais par `ConfirmOutcome`.
3. **Disjoncteur côté Go** (`jobs/breaker.go`, `github.com/sony/gobreaker`) :
   fermé / ouvert / semi-ouvert, autour des enfilements Rust. Signal de
   panne = SONDAGE DE LA FILE (job Rust `pending` dont `runAfter` est passé
   de > 30 min, ou `processing` depuis > 30 min — un worker vivant, avec
   poll ≤ 15 min, `job_timeout` 300 s et reaper 20 min, n'en laisse jamais ;
   aucun heartbeat Rust, aucun schéma neuf). Ouverture : 5 échecs consécutifs
   OU > 50 % d'échecs sur 60 s (à partir de 5 requêtes). Ouvert → Go prend
   SEUL ses replis (plus de sonde ni d'INSERT pendant 2 min) ; semi-ouvert →
   la prochaine délégation EST la sonde, un succès referme. Pas de boucle de
   fond : la sonde est portée par les appels de délégation eux-mêmes pour ne
   pas empêcher Neon de suspendre (ADR-0013 §11.4) ; résultat caché 15 s.
   Tout est surchargeable par env (`RUST_BREAKER_*`, `RUST_WORKER_STALL`,
   `RUST_PROBE_TTL`). Exposé dans /monitoring : `rust_breaker_open` (0/1) et
   `rust_jobs_stalled` (catalogue des règles d'alerte, ADR-0012).
4. **Repli seulement pour les capacités critiques** (classification en tête
   de `internal/jobs/jobs.go`) : `document.extract` et `correction.grade`
   gardent un repli OBLIGATOIRE (extraction Go synchrone ; canal
   CorrectionQueue) ; `similarity.epreuve` — la FILE SUFFIT, pas de repli
   complet : le tick n'enfile rien, les jobs en file attendent le retour du
   worker. Le path Go complet reste le retour arrière MANUEL
   (`USE_RUST_WORKER=false`), jamais un repli automatique pour la similarité.

**Seuils en production — DÉCISION (exploitant, 28 décembre 2026, « corriger
et améliorer les points signalés ») : valeurs de départ CONSERVÉES** :
30 min de staleness (couvrent les planchers nocturnes de 15 min et le reaper
de 20 min), 5 échecs consécutifs, 2 min avant la sonde semi-ouverte. Des
seuils plus courts réagiraient plus vite mais ouvriraient sur un worker
simplement lent. Nuance importante : l'ouverture du disjoncteur N'EST PAS
ce qui protège l'utilisateur — dès la PREMIÈRE sonde en échec (fermé), aucun
job n'est enfilé et le repli s'exécute (extraction Go immédiate). Les
« ~25 min » quand seuls les ticks similarity pilotent ne concernent que la
formalisation (arrêt des sondes + alerte), jamais la prise en charge. Les
seuils EFFECTIFS sont journalisés au démarrage (`disjoncteur de délégation
… configuré`) et lisables dans `/overview` → `rustDelegation` (état, comptes,
seuils) ; restent surchargeables par env sans redéploiement.

### 7.1 Dispositif d'alerte et visibilité (même date)

- **Règle système `rust-breaker-ouvert`** (migration 000149, pattern
  000133/000136 : claims, ON CONFLICT DO NOTHING, ASSERTs) : métrique
  `rust_breaker_open` SUP_EGAL 1, sévérité ERROR (replis actifs, aucune
  coupure utilisateur — pas CRITICAL), canaux in-app + Discord, cooldown 6 h.
  Round-trip UP/DOWN/UP validé sur la base réelle dans une transaction
  annulée, puis appliquée via golang-migrate (version 149 propre).
  Elle se désarme seule à la fermeture du disjoncteur.
- **Événements de monitoring** : chaque ouverture dépose un WARNING
  (source `rust-delegation`), la fermeture dépose un INFO et RÉSOUT
  automatiquement les événements ACTIF de cette source
  (`Recorder.ResolveSource`) — la panne et sa durée restent lisibles dans
  l'historique sans peser à vie sur `warnings_actifs`. Pour
  `similarity.epreuve`, la consigne « la file suffit » est conservée (aucun
  repli complet) : la visibilité remplace le calcul — l'exploitant est
  alerté, les jobs en file attendent le worker, le tick réenfile à son retour.
