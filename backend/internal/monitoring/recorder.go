// Package monitoring — Event Recorder automatique pour MonitoringEvent.
//
// Bug B1 (CRITICAL, audit monitoring 2025) : la table MonitoringEvent était
// vide à vie car aucun code Go n'écrivait automatiquement d'événements.
//
// Ce package fournit un EventRecorder qui peut être appelé depuis :
//   - middleware HTTP (erreurs 5xx, panics)
//   - workers (échecs IA, timeouts DB)
//   - hooks métier (AIFailoverEvent, échecs auth)
//
// L'écriture est asynchrone (channel bufferé) pour ne jamais bloquer la requête
// HTTP principale. En cas de crash, les événements en attente sont perdus —
// acceptable pour un monitoring best-effort.
package monitoring

import (
	"context"
	"fmt"
	"log/slog"
	"strconv"
	"sync"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

// Event represents un événement de monitoring à enregistrer.
type Event struct {
	Type     string // API | DATABASE | AUTH | EVALUATION | PAYMENT | SYSTEM
	Severite string // INFO | WARNING | ERROR | CRITICAL
	Message  string
	Source   string
	Details  string // JSON stringifié (peut être vide)
	Duree    *int   // durée en ms (optionnel)
}

// Recorder enregistre les événements de monitoring de manière asynchrone.
type Recorder struct {
	pool       *pgxpool.Pool
	logger     *slog.Logger
	queue      chan Event
	ctx        context.Context
	cancel     context.CancelFunc
	wg         sync.WaitGroup
	onCritical func(Event) // ADR-0011 §6 : hook appelé après INSERT CRITICAL (nil-safe)
}

// NewRecorder crée un nouveau Recorder et démarre le worker goroutine.
// Le buffer est de 500 événements — au-delà, les événements sont droppés
// (logged warning) pour éviter la pression mémoire.
func NewRecorder(pool *pgxpool.Pool, logger *slog.Logger) *Recorder {
	ctx, cancel := context.WithCancel(context.Background())
	r := &Recorder{
		pool:   pool,
		logger: logger,
		queue:  make(chan Event, 500),
		ctx:    ctx,
		cancel: cancel,
	}
	r.wg.Add(1)
	go r.worker()
	return r
}

// Record enqueue un événement de monitoring (non-bloquant).
// Si la queue est pleine, l'événement est droppé + log warning.
func (r *Recorder) Record(evt Event) {
	if r == nil {
		return
	}
	select {
	case r.queue <- evt:
	default:
		if r.logger != nil {
			r.logger.Warn("monitoring event dropped (queue full)",
				"type", evt.Type, "severite", evt.Severite, "message", evt.Message)
		}
	}
}

// RecordError raccourci pour enregistrer une erreur (severite ERROR).
func (r *Recorder) RecordError(eventType, message, source string) {
	r.Record(Event{
		Type:     eventType,
		Severite: "ERROR",
		Message:  message,
		Source:   source,
	})
}

// RecordCritical raccourci pour enregistrer un événement critique.
func (r *Recorder) RecordCritical(eventType, message, source string) {
	r.Record(Event{
		Type:     eventType,
		Severite: "CRITICAL",
		Message:  message,
		Source:   source,
	})
}

// RecordWarning raccourci pour enregistrer un avertissement.
func (r *Recorder) RecordWarning(eventType, message, source string) {
	r.Record(Event{
		Type:     eventType,
		Severite: "WARNING",
		Message:  message,
		Source:   source,
	})
}

// RecordInfo raccourci pour enregistrer un événement d'information.
func (r *Recorder) RecordInfo(eventType, message, source string) {
	r.Record(Event{
		Type:     eventType,
		Severite: "INFO",
		Message:  message,
		Source:   source,
	})
}

// Severity — sévérité de l'événement (normalisée, "" si vide).
func (e Event) Severity() string { return e.Severite }

// SetOnCritical installe le hook CRITICAL (appelé de façon asynchrone
// après chaque INSERT réussi d'un événement CRITICAL — ADR-0011 : fini le
// « CRITICAL muet », main.go câble la notification des ADMIN actifs via
// le dispatcher). Nil-safe : sans hook, comportement inchangé.
func (r *Recorder) SetOnCritical(fn func(Event)) {
	if r == nil {
		return
	}
	r.onCritical = fn
}

// worker consomme la queue et écrit les événements en DB.
//
// VIGILANCE 7 (rapport d'audit Phase 1, SECT-PERF-1) : écriture PAR BATCH
// (unnest — patron sampler.go writeBatch) au lieu d'une transaction par
// événement. Flush sur : lot de 20 plein, tick 2 s (latence max d'écriture),
// événement CRITICAL (flush immédiat — la latence d'alerte ADR-0011 §6
// reste inchangée) et shutdown (flush + flushQueue).
func (r *Recorder) worker() {
	defer r.wg.Done()

	const batchSize = 20
	const flushEvery = 2 * time.Second

	batch := make([]Event, 0, batchSize)
	isCritical := func(evt Event) bool { return evt.Severity() == "CRITICAL" }

	flush := func() {
		if len(batch) == 0 {
			return
		}
		if err := r.writeEvents(batch); err != nil {
			if r.logger != nil {
				r.logger.Error("failed to write monitoring events (batch)",
					"error", err, "count", len(batch))
			}
		} else if r.onCritical != nil {
			// ADR-0011 §6 : hook CRITICAL — appelé en goroutine best-effort
			// (jamais bloquant, recover silencieux) après INSERT réussi.
			hook := r.onCritical
			for _, evt := range batch {
				if isCritical(evt) {
					go func(e Event) {
						defer func() { _ = recover() }()
						hook(e)
					}(evt)
				}
			}
		}
		batch = batch[:0]
	}

	ticker := time.NewTicker(flushEvery)
	defer ticker.Stop()

	for {
		select {
		case <-r.ctx.Done():
			// Flush remaining events before shutdown
			flush()
			r.flushQueue()
			return
		case evt := <-r.queue:
			batch = append(batch, evt)
			// Lot plein OU critique (alerte sans attendre le tick) → flush.
			if len(batch) >= batchSize || isCritical(evt) {
				flush()
			}
		case <-ticker.C:
			flush()
		}
	}
}

// flushQueue vide la queue au shutdown (best-effort, 5s timeout).
func (r *Recorder) flushQueue() {
	timeout := time.After(5 * time.Second)
	batch := make([]Event, 0, 64)
	for {
		select {
		case evt := <-r.queue:
			batch = append(batch, evt)
			if len(batch) >= 64 {
				_ = r.writeEvents(batch)
				batch = batch[:0]
			}
		case <-timeout:
			_ = r.writeEvents(batch)
			return
		default:
			_ = r.writeEvents(batch)
			return
		}
	}
}

// writeEvents insère un LOT d'événements en UNE requête (unnest) sous
// claims system-worker (is_system() = true, policy insert_system WITH
// CHECK(true)). VIGILANCE 7 : remplace writeEvent (1 tx/événement) —
// mêmes colonnes/sémantiques : NULLIF pour details/source vides, duree
// optionnelle (*int → NULLIF cast), statut ACTIF, ids « mon-<uuid> ».
func (r *Recorder) writeEvents(events []Event) error {
	if len(events) == 0 {
		return nil
	}
	if r.pool == nil {
		return fmt.Errorf("db pool not initialized")
	}

	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()

	tx, err := r.pool.BeginTx(ctx, pgx.TxOptions{})
	if err != nil {
		return fmt.Errorf("begin tx: %w", err)
	}
	defer func() { _ = tx.Rollback(ctx) }()

	// Claims system-worker pour bypass RLS (policy insert_system WITH CHECK(true))
	if _, err := tx.Exec(ctx, "SELECT set_config('app.claims.user_id', 'system-worker', true), set_config('app.claims.role', 'ADMIN', true)"); err != nil {
		return fmt.Errorf("set claims: %w", err)
	}

	ids := make([]string, len(events))
	types := make([]string, len(events))
	severites := make([]string, len(events))
	messages := make([]string, len(events))
	details := make([]string, len(events))
	sources := make([]string, len(events))
	durees := make([]string, len(events)) // "" → NULL (NULLIF) — duree est *int optionnel
	for i, evt := range events {
		ids[i] = "mon-" + uuid.NewString()
		types[i] = evt.Type
		severites[i] = evt.Severite
		messages[i] = evt.Message
		details[i] = evt.Details
		sources[i] = evt.Source
		if evt.Duree != nil {
			durees[i] = strconv.Itoa(*evt.Duree)
		}
	}

	_, err = tx.Exec(ctx, `
                INSERT INTO "MonitoringEvent" ("id", "type", "severite", "message", "details", "source", "duree", "statut", "createdAt", "updatedAt")
                SELECT i, t, s, m, NULLIF(d, '')::text, NULLIF(src, '')::text, NULLIF(dur, '')::int, 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM unnest($1::text[], $2::text[], $3::text[], $4::text[], $5::text[], $6::text[], $7::text[]) AS x(i, t, s, m, d, src, dur)
        `, ids, types, severites, messages, details, sources, durees)
	if err != nil {
		return fmt.Errorf("insert monitoring events (batch): %w", err)
	}

	return tx.Commit(ctx)
}

// ResolveSource — marque RESOLU (resoluLe = now, resoluPar donné) tous
// les événements ACTIF d'une même « source ». Résolution AUTOMATIQUE d'un
// signal de fond revenu à la normale (SECT-RUST-WORKER-RESILIENCE-1 :
// disjoncteur de délégation refermé) : l'événement reste dans l'historique
// avec sa durée, mais ne pèse plus sur warnings_actifs/errors_actifs.
// Synchrone et best-effort — l'appelant le fait hors de tout verrou, dans
// une goroutine. Claims système (policy modify_admin accepte le rôle
// ADMIN). Nil-safe.
func (r *Recorder) ResolveSource(source, resoluPar string) error {
	if r == nil || r.pool == nil {
		return fmt.Errorf("db pool not initialized")
	}
	if source == "" {
		return fmt.Errorf("source vide")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	tx, err := r.pool.BeginTx(ctx, pgx.TxOptions{})
	if err != nil {
		return fmt.Errorf("begin tx: %w", err)
	}
	defer func() { _ = tx.Rollback(ctx) }()
	if _, err := tx.Exec(ctx, "SELECT set_config('app.claims.user_id', 'system-worker', true), set_config('app.claims.role', 'ADMIN', true)"); err != nil {
		return fmt.Errorf("set claims: %w", err)
	}
	tag, err := tx.Exec(ctx, `
                UPDATE "MonitoringEvent"
                SET "statut" = 'RESOLU', "resoluLe" = CURRENT_TIMESTAMP,
                    "resoluPar" = $2, "updatedAt" = CURRENT_TIMESTAMP
                WHERE "source" = $1 AND "statut" = 'ACTIF'
        `, source, resoluPar)
	if err != nil {
		return fmt.Errorf("resolve monitoring events (source %s): %w", source, err)
	}
	if n := tag.RowsAffected(); n > 0 {
		r.logger.Info("monitoring : événements résolus automatiquement", "source", source, "count", n, "par", resoluPar)
	}
	return tx.Commit(ctx)
}

// Shutdown arrête proprement le recorder (flush la queue).
func (r *Recorder) Shutdown() {
	if r == nil {
		return
	}
	r.cancel()
	r.wg.Wait()
}
