# ADR-0014 : Worker Rust — file de jobs PostgreSQL pour les traitements lourds asynchrones

| Champ | Valeur |
|---|---|
| **Statut** | Proposé (tutorat) → **DÉCIDÉ (exploitant, 18/12/2026 — « je valide tous selon tes recommandations ») et LIVRÉ en prod (18/12, SECT-RUST-WORKER-1)** |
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

## 5. Prochaines candidatures (non exécutées — décision exploitant)

L'audit Phase 1 liste : extraction de documents (R2/PDF —
`document_extraction.go`), audio/lecture vocale (IO + transcode),
agrégats analytiques. Toute migration suit le même protocole : audit
d'abord, feature flag, path Go conservé, E2E vérifié.
