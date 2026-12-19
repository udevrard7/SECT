# sect-worker (worker-rs)

Worker Rust de SECT — consomme la file de jobs PostgreSQL (table `"jobs"`,
migration `backend/db/db/migrations/000144_jobs_queue`) et exécute les
traitements lourds asynchrones. **ADR-0014** — partage prescrit :

| Rôle | Langage | Responsabilité |
|---|---|---|
| API HTTP, auth, CRUD simple, connexions clients | **Go** (`backend/`) | 100 % inchangé |
| Calcul lourd asynchrone (CPU/RAM) | **Rust** (ici) | file `jobs` |

## Handlers

| Type de job | Payload | Effet |
|---|---|---|
| `similarity.epreuve` | `{"epreuveId": TEXT, "etablissementId": TEXT?, "seuilSimilarite": FLOAT}` | Port intégral de `backend/internal/worker/similarity_worker.go` (FIX-5) : paires n²/2, trigrammes Jaccard / tokens / exact, insère `SimilarityReport` (idempotent ON CONFLICT) |
| `document.extract` | `{"documentId": TEXT, "url": TEXT (URL présignée R2 24 h), "filename": TEXT, "force": BOOL}` | SECT-RUST-WORKER-2 — port de `backend/internal/usecase/document_extraction.go` (extractTextV2) : GET HTTPS de l'URL (plafond 50 Mo), qpdf (best-effort) + `pdftotext -layout` (45 s) + OOXML zip/XML (DOCX/PPTX) + normalisation 400 k car. — byte-identique au Go. Met à jour `Document` (contenuTexte + EN_COURS, ou EN_ATTENTE + note), **chaîne `document.analyze` dans la même transaction** (consommé par le worker Go `doc_analyzer_worker` — l'IA et son failover restent Go) |
| `rust.echo` | libre | Sonde E2E du pipeline (claim → process → done) |

**Types enregistrés vs types claimés** : le claim (`db.rs claim_next`) ne porte
QUE sur les types ci-dessus (`RUST_HANDLED_TYPES`, `main.rs`) — un job d'un
AUTRE type (ex `document.analyze`, consommateur Go) reste `pending` pour son
consommateur légitime. Chaque consommateur filtre par type : jamais de claim
croisé.

Types consommés côté **Go** (documentés ici pour l'invariant claims typés —
le Rust ne les claimera JAMAIS) : `document.analyze`
(`doc_analyzer_worker`) et `correction.grade` (`correction_worker`,
SECT-PERF-1 — payload `{"reponseId","sessionId","questionId","enseignantId"}`,
file DURABLE des corrections IA ; l'exécution reste Go : IO-bound LLM).

## Mécanique

- **Claim** atomique : `SELECT ... FOR UPDATE SKIP LOCKED` → `UPDATE ... 'processing'`
  (+`attempts`, `lockedAt`, `lockedBy`) — multi-instance safe ;
- **Process** dans SA transaction avec claims RLS `system-worker` (identiques
  au Go : `SET LOCAL app.claims.user_id/role`) — rollback = zéro effet partiel ;
- **Finalize** : `done` / `failed` / retry avec backoff 30 s × tentative
  (maxAttempts par job, défaut 3) ;
- **Reaper** : jobs `processing` orphelins (> `WORKER_STUCK_MINUTES`, défaut 20)
  repassés `pending` — jamais de perte (la file est la source de vérité) ;
- **Purge** : `done` > 7 jours ;
- **Cadence** (port de `cadence.go`, ADR-0013 §11.4) : mêmes planchers
  nocturne/jour que les workers Go, ticks alignés grille horaire → le compute
  Neon peut suspendre la nuit.

## Configuration (sect.env — tout optionnel sauf la connexion)

```
NEON_DATABASE_URL=...        # DSN pooler sect_app (sslmode=require ; channel_binding retiré automatiquement)
WORKER_RUST_POLL_INTERVAL=5s # base jour (plancher jour/nuit s'applique par-dessus)
WORKER_JOB_TIMEOUT_SECS=300  # backstop d'un job
WORKER_STUCK_MINUTES=20      # reaper
WORKER_NIGHT_ENABLED=true    # + _START_HOUR=22 _END_HOUR=6 _TZ=Africa/Abidjan _MIN_INTERVAL=15m
WORKER_DAY_MIN_INTERVAL=0s   # seedé 15m sur VM2 (décision exploitant ADR-0013 §13)
```

## Déploiement (VM2)

`deploy-oci.yml` (job `deploy-rust-worker`) : build amd64+arm64 (CI) → scp →
swap `/opt/sect/bin/sect-worker` (backup `.prev`) → unité
`deploy/oci/sect-worker.service` installée → `systemctl enable/restart` →
vérification active/logs + rollback `.prev`. **Premier déploiement : seed-once
`USE_RUST_WORKER=true` dans `/opt/sect/sect.env`.**

Retour arrière : `USE_RUST_WORKER=false` + `systemctl restart sect-api`
(le calcul repart 100 % Go — le path est conservé intégralement) ; la file
n'est jamais perdue.

## Développement

```
cargo build --release
DATABASE_URL="postgresql://..." WORKER_NIGHT_ENABLED=false WORKER_RUST_POLL_INTERVAL=2s ./target/release/sect-worker
```

Sonde : `INSERT INTO "jobs" ("id","type","payload") VALUES (gen_random_uuid()::text,'rust.echo','{}')`
(sous `neondb_owner` — propriétaire, RLS non applicable).
