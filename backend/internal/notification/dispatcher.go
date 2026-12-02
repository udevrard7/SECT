// Package notification — dispatcher central pour les notifications in-app,
// web push et email transactionnel.
//
// SECT-NOTIF-DISPATCHER-1 : ce package est LE point d'entrée unique pour tous
// les modules métier qui veulent notifier un utilisateur. Il encapsule les
// 4 canaux de delivery :
//
//  1. In-app (persisté) : INSERT dans NotificationAdmin (table existante,
//     consultée par le bell + la page notifications via /api/notifications/me).
//  2. Temps réel : Broadcast SSE via globalNotificationHub (hub existant dans
//     transport/http/notification_hub.go). Le bell reçoit l'événement instantanément.
//  3. Web push PWA : si l'utilisateur a une PushSubscription active ET sa
//     préférence pushEnabled=true pour la catégorie. Nécessite VAPID configuré
//     (SECT-NOTIF-VAPID-1). Non bloquant si VAPID absent.
//  4. Email transactionnel : si la préférence emailEnabled=true pour la
//     catégorie ET un mailer configuré. Non bloquant.
//  5. FCM mobile push : si FCMSender configuré (Android + iOS).
//  6. (Canal historiquement réservé — cf. SkipInApp pour le fanout diffusion.)
//  7. Telegram (SECT-NOTIF-TELEGRAM-1) : si la préférence telegramEnabled=true
//     pour la catégorie, un chat_id User.telegramChatId lié (deep-link
//     t.me/<bot>?start=<code> → webhook) ET un TelegramSender configuré
//     (TELEGRAM_BOT_TOKEN — bot partagé de l'établissement, gratuit).
//     Non bloquant, non configurable en échec : une erreur Bot API est
//     journalisée et les autres canaux continuent.
//
// L'API est volontairement simple : `dispatcher.Dispatch(ctx, event)`. Les
// modules métier n'ont pas à connaître les canaux — le dispatcher lit les
// préférences utilisateur et décide quoi envoyer.
//
// Toutes les erreurs sont non-bloquantes : si l'INSERT DB échoue, on log + on
// tente quand même le SSE (best-effort). Si le push échoue, on log + on
// continue. La mutation métier (ex: publication d'affectation) ne doit JAMAIS
// échouer à cause d'une notification.
package notification

import (
	"context"
	"encoding/json"
	"fmt"
	"log/slog"
	"strings"
	"time"

	webpush "github.com/SherClockHolmes/webpush-go"
	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/udevrard7/sect/backend/internal/db"
	"github.com/udevrard7/sect/backend/internal/mailer"
)

// Event représente une notification à dispatcher.
//
// Les champs mappent 1:1 la table NotificationAdmin (pour le canal in-app
// persisté) + le payload SSE (pour le temps réel).
//
// UserID est le destinataire (toujours un user spécifique — pas de broadcast
// global pour l'instant). Si vous voulez notifier un rôle entier (ex: tous
// les RESPONSABLES), créez un Event par utilisateur.
type Event struct {
	// Destinataire (requis).
	UserID string

	// Contenu (requis).
	Type    string // "AFFECTATION_PUBLISHED", "CLOTURE_DECISION", "RESULTAT_PUBLIE"…
	Titre   string
	Message string

	// Classification (optionnel, défaut "info" / "general").
	Categorie string // "pedagogique", "evaluation", "admin", "messagerie"…
	Priorite  string // "info", "success", "warning", "error"

	// Action (optionnel) — un bouton dans le bell qui ouvre une URL.
	ActionURL   string // "/mes-enseignants", "/mes-resultats"…
	ActionLabel string // "Voir", "Consulter"…

	// Icône (optionnel) — nom lucide-react (ex: "GraduationCap", "Send").
	Icone string

	// Scoping (optionnel) — pour la RLS NotificationUnified (filiere/épreuve).
	FiliereID string
	EpreuveID string

	// Expiration (optionnel) — la notif disparaît du bell après cette date.
	ExpiresAt *time.Time

	// SkipInApp (optionnel) — SECT-NOTIF-DIFFUSION-1 : quand true, le canal
	// in-app (INSERT NotificationAdmin) est SAUTÉ. Utilisé par le fanout des
	// diffusions : la ligne de diffusion existe déjà en DB (ligne segment/rôle
	// partagée, visible via la VIEW unifiée) — le fanout ne doit PAS re-INSÉRER
	// une copie personnelle par destinataire (doublons dans la cloche).
	SkipInApp bool

	// Email (optionnel) — si fourni + emailEnabled, un email est envoyé.
	// Si non fourni, seul le canal in-app + push sont utilisés.
	Email *EmailContent
}

// EmailContent est le payload email (optionnel) attaché à un Event.
type EmailContent struct {
	Subject string
	Body    string // texte
	HTML    string // HTML optionnel
}

// Dispatcher est le service central de notification. Thread-safe (pool pgx
// est thread-safe, slog aussi). Doit être instancié une fois au démarrage
// (main.go) et passé aux usecases/handlers qui en ont besoin.
type Dispatcher struct {
	pool   *pgxpool.Pool
	mailer mailer.Mailer // peut être nil (LogMailer par défaut)
	logger *slog.Logger

	// SECT-NOTIF-VAPID-1 : clés VAPID pour web push. Vides = push désactivé.
	vapidPublicKey  string
	vapidPrivateKey string
	vapidSubject    string

	// FCM mobile push (canal 5). nil = FCM désactivé (dev mode).
	fcmSender *FCMSender

	// telegramSender (canal 7 — SECT-NOTIF-TELEGRAM-1) : bot Telegram partagé
	// via la Bot API. nil = Telegram désactivé (dev mode). Injecté via
	// WithTelegramSender (évite de casser la signature New historique —
	// remplace l'InstagramSender retiré avec le canal Instagram).
	telegramSender *TelegramSender

	// appBaseURL (SECT-NOTIF-DEVOIR-1) : base absolue du frontend (ex :
	// https://sect.ftci.fr) pour absolutiser les ActionURL relatives des
	// messages Telegram — un chemin nu « /mes-devoirs » n'est pas cliquable
	// depuis un chat externe au navigateur. Vide = les URL restent telles
	// quelles. Injecté via WithAppBaseURL (pattern WithTelegramSender).
	appBaseURL string

	// broadcastSSE est une fonction injectée (pour éviter une dépendance
	// circulaire avec transport/http). Elle est wirée dans main.go après
	// création du hub. nil = pas de SSE (tests unitaires).
	broadcastSSE func(userID string, event SSEEvent)
}

// SSEEvent est le payload poussé via SSE au bell. Miroir de
// transport/http.NotificationEvent mais sans dépendance circulaire.
type SSEEvent struct {
	Type      string          `json:"type"`      // "notification"
	Data      json.RawMessage `json:"data"`      // notification JSON
	Timestamp string          `json:"timestamp"` // RFC3339
}

// New crée un nouveau Dispatcher.
//
// mailer peut être nil (pas d'email). broadcastSSE peut être nil (pas de SSE,
// utile en tests). Le pool est requis (pour l'INSERT NotificationAdmin).
// vapidPublicKey/vapidPrivateKey vides = push désactivé (dev mode).
// fcmSender peut être nil (FCM désactivé, dev mode).
func New(pool *pgxpool.Pool, m mailer.Mailer, logger *slog.Logger, broadcastSSE func(userID string, event SSEEvent), vapidPublicKey, vapidPrivateKey, vapidSubject string, fcmSender *FCMSender) *Dispatcher {
	if logger == nil {
		logger = slog.Default()
	}
	return &Dispatcher{
		pool:            pool,
		mailer:          m,
		logger:          logger,
		broadcastSSE:    broadcastSSE,
		vapidPublicKey:  vapidPublicKey,
		vapidPrivateKey: vapidPrivateKey,
		vapidSubject:    vapidSubject,
		fcmSender:       fcmSender,
	}
}

// WithTelegramSender injecte le canal 7 (bot Telegram partagé) dans le
// dispatcher. nil-safe : un sender nil désactive le canal. Pattern
// WithGeniusPay.
func (d *Dispatcher) WithTelegramSender(sender *TelegramSender) *Dispatcher {
	if d == nil {
		return d
	}
	d.telegramSender = sender
	return d
}

// WithAppBaseURL injecte la base URL absolue du frontend (ex :
// https://sect.ftci.fr), utilisée par sendTelegram UNIQUEMENT pour
// absolutiser les ActionURL relatives (ex : /mes-devoirs →
// https://sect.ftci.fr/mes-devoirs). Les canaux in-app/SSE/push consomment
// des URL RELATIVES — résolues par le navigateur ; seul Telegram est
// externe et a besoin d'un lien absolu cliquable. Nil-safe (pattern
// WithTelegramSender).
func (d *Dispatcher) WithAppBaseURL(baseURL string) *Dispatcher {
	if d == nil {
		return d
	}
	d.appBaseURL = baseURL
	return d
}

// Dispatch envoie un Event via les canaux appropriés (in-app + SSE + push +
// email). Non-bloquant : si un canal échoue, on log et on continue. La
// mutation métier appelante ne doit jamais échouer à cause de Dispatch.
//
// Étapes :
//  1. INSERT NotificationAdmin (persisté, pour le bell + historique).
//  2. Broadcast SSE (temps réel, si broadcastSSE fourni).
//  3. Lecture préférences (pushEnabled / emailEnabled) — non bloquant si absent.
//  4. Web push (si PushSubscription active + pushEnabled) — SECT-NOTIF-VAPID-1.
//  5. Email (si Email fourni + emailEnabled + mailer configuré).
func (d *Dispatcher) Dispatch(ctx context.Context, event Event) {
	if d == nil {
		return // Dispatcher nil = no-op (tests unitaires sans infra)
	}
	if event.UserID == "" {
		d.logger.Warn("notification.Dispatcher: UserID vide, skip")
		return
	}

	// Defaults
	if event.Type == "" {
		event.Type = "GENERIC"
	}
	if event.Categorie == "" {
		event.Categorie = "general"
	}
	if event.Priorite == "" {
		event.Priorite = "info"
	}

	// 1. INSERT NotificationAdmin (avec SystemClaims — bypass RLS, le dispatcher
	// est un service système qui écrit pour le compte des modules métier).
	notifID := uuid.NewString()
	var actionURL, actionLabel, icone, expiresAt any
	if event.ActionURL != "" {
		actionURL = event.ActionURL
	}
	if event.ActionLabel != "" {
		actionLabel = event.ActionLabel
	}
	if event.Icone != "" {
		icone = event.Icone
	}
	if event.ExpiresAt != nil {
		expiresAt = *event.ExpiresAt
	}

	// Payload SSE (on le construit avant l'INSERT pour pouvoir le broadcaster
	// même si l'INSERT échoue — best-effort).
	ssePayload := map[string]any{
		"id":          notifID,
		"type":        event.Type,
		"titre":       event.Titre,
		"message":     event.Message,
		"categorie":   event.Categorie,
		"priorite":    event.Priorite,
		"actionUrl":   event.ActionURL,
		"actionLabel": event.ActionLabel,
		"icone":       event.Icone,
		"unreadCount": -1, // -1 = le bell doit refetch le compte (on ne le calcule pas ici)
		"createdAt":   time.Now().UTC().Format(time.RFC3339),
	}

	// SECT-NOTIF-E2E-VERIFY-1 fix : utiliser context.Background() au lieu du ctx
	// HTTP — une fois la réponse envoyée, le contexte HTTP est annulé et le
	// COMMIT peut échouer silencieusement. Le dispatcher doit vivre sa propre
	// vie (fire-and-forget).
	// SECT-NOTIF-DIFFUSION-1 : SkipInApp=true → pas d'INSERT (le fanout des
	// diffusions persiste déjà UNE ligne partagée ; seuls les canaux SSE/push/
	// email/FCM sont rejoués — fini les doublons par destinataire).
	insertErr := error(nil)
	if !event.SkipInApp {
		insertCtx := context.Background()
		insertErr = db.WithTx(insertCtx, d.pool, db.SystemClaims(), func(tx pgx.Tx) error {
			_, err := tx.Exec(insertCtx, `
                                INSERT INTO "NotificationAdmin"
                                        ("id", "type", "titre", "message", "destinataireId", "destinataireRole",
                                         "lu", "actionUrl", "actionLabel", "priorite", "categorie", "icone",
                                         "expireLe", "createdAt")
                                VALUES ($1, $2, $3, $4, $5, NULL, false, $6, $7, $8, $9, $10, $11, NOW())`,
				notifID, event.Type, event.Titre, event.Message, event.UserID,
				actionURL, actionLabel, event.Priorite, event.Categorie, icone, expiresAt)
			return err
		})
		if insertErr != nil {
			d.logger.Error("notification.Dispatcher: INSERT NotificationAdmin failed (continuing with SSE)",
				"userId", event.UserID, "type", event.Type, "error", insertErr)
			// On continue quand même — le SSE est indépendant
		}
	}

	// 2. Broadcast SSE (temps réel)
	if d.broadcastSSE != nil {
		data, _ := json.Marshal(ssePayload)
		d.broadcastSSE(event.UserID, SSEEvent{
			Type:      "notification",
			Data:      data,
			Timestamp: time.Now().UTC().Format(time.RFC3339),
		})
	}

	// 3→7. Canaux asynchrones (préférences, web push, FCM, email, Telegram).
	// SECT-AUDIT-2026-12 (H5) : AVANT, fetchPreferences/sendPush/SendToUser
	// utilisaient le contexte de la REQUÊTE HTTP appelante : (a) leur latence
	// réseau s'ajoutait à la réponse de la mutation métier ; (b) dès que la
	// réponse partait, r.Context() était ANNULÉ → push web/FCM coupés en
	// plein vol, silencieusement (notifications mobiles aléatoirement perdues).
	// APRÈS : goroutine fire-and-forget avec contexte détaché borné 60s.
	// L'INSERT in-app et le broadcast SSE restent synchrones.
	go func() {
		bgCtx, bgCancel := context.WithTimeout(context.Background(), 60*time.Second)
		defer bgCancel()

		pref := d.fetchPreferences(bgCtx, event.UserID, event.Categorie)
		if pref.pushEnabled {
			d.sendPush(bgCtx, event.UserID, ssePayload)
		}
		if d.fcmSender != nil {
			d.fcmSender.SendToUser(bgCtx, event.UserID, ssePayload)
		}
		// sendEmail est lui-même non bloquant (goroutine interne pour l'envoi) ;
		// le garde pref.emailEnabled est ici (sendEmail ne relit pas la préférence).
		if pref.emailEnabled && event.Email != nil && d.mailer != nil {
			d.sendEmail(event.UserID, *event.Email)
		}
		if pref.telegramEnabled && d.telegramSender != nil {
			d.sendTelegram(bgCtx, event, ssePayload)
		}
	}()
}

// preferenceResult contient les préférences pour une catégorie.
type preferenceResult struct {
	pushEnabled     bool
	emailEnabled    bool
	telegramEnabled bool
}

// fetchPreferences lit NotificationPreference pour (userId, categorie).
// Si aucune ligne n'existe, retourne les défauts (push=true, email=true,
// telegram=true — SECT-NOTIF-TELEGRAM-1 : COALESCE telegramEnabled, la
// migration 000142 pose la colonne avec DEFAULT true).
// Non bloquant : si la lecture échoue (y compris colonne absente pendant
// la fenêtre déploiement→migration), retourne les défauts.
func (d *Dispatcher) fetchPreferences(ctx context.Context, userID, categorie string) preferenceResult {
	def := preferenceResult{pushEnabled: true, emailEnabled: true, telegramEnabled: true}
	var push, email, telegram bool
	err := db.WithSystemTx(ctx, d.pool, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, `
                SELECT "pushEnabled", "emailEnabled", COALESCE("telegramEnabled", true)
                FROM "NotificationPreference"
                WHERE "userId" = $1 AND "categorie" = $2`, userID, categorie).Scan(&push, &email, &telegram)
	})
	if err != nil {
		// Pas de ligne (ou erreur) → défauts
		return def
	}
	return preferenceResult{pushEnabled: push, emailEnabled: email, telegramEnabled: telegram}
}

// sendPush envoie une notification web push à l'utilisateur via les
// PushSubscription actives. Utilise la librairie webpush-go avec les clés
// VAPID. Non bloquant : si VAPID non configuré ou pas de subscription, log + skip.
//
// SECT-NOTIF-VAPID-1.
func (d *Dispatcher) sendPush(ctx context.Context, userID string, payload map[string]any) {
	if d.vapidPrivateKey == "" || d.vapidPublicKey == "" {
		// VAPID non configuré — push désactivé (dev mode).
		return
	}

	// Récupérer les PushSubscription actives pour cet utilisateur.
	// RLS-ACTUAL-SWITCH-1 : lecture via claims système (policy
	// PushSubscription_select_system) — collecte en tx courte, envoi réseau hors tx.
	type pushSub struct{ endpoint, p256dh, auth string }
	var subs []pushSub
	err := db.WithSystemTx(ctx, d.pool, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx,
			`SELECT "endpoint", "p256dh", "auth" FROM "PushSubscription" WHERE "userId" = $1`,
			userID)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var s pushSub
			if err := rows.Scan(&s.endpoint, &s.p256dh, &s.auth); err != nil {
				continue
			}
			subs = append(subs, s)
		}
		return rows.Err()
	})
	if err != nil {
		d.logger.Warn("notification.sendPush: query subscriptions failed",
			"userId", userID, "error", err)
		return
	}

	// Sérialiser le payload en JSON compact.
	payloadBytes, err := json.Marshal(payload)
	if err != nil {
		return
	}

	subCount := 0
	for _, s := range subs {
		endpoint, p256dh, auth := s.endpoint, s.p256dh, s.auth

		sub := webpush.Subscription{
			Endpoint: endpoint,
			Keys: webpush.Keys{
				P256dh: p256dh,
				Auth:   auth,
			},
		}

		// Envoyer le push (timeout 10s par subscription).
		resp, err := webpush.SendNotificationWithContext(ctx, payloadBytes, &sub, &webpush.Options{
			VAPIDPublicKey:  d.vapidPublicKey,
			VAPIDPrivateKey: d.vapidPrivateKey,
			Subscriber:      d.vapidSubject,
			TTL:             30, // 30 secondes (notifications temps réel)
		})
		if err != nil {
			d.logger.Warn("notification.sendPush: send failed",
				"userId", userID, "endpoint", endpoint[:30], "error", err)
			continue
		}
		if resp != nil {
			_ = resp.Body.Close()
		}
		subCount++
	}

	if subCount > 0 {
		d.logger.Debug("notification.sendPush: sent",
			"userId", userID, "subscriptions", subCount, "type", payload["type"])
	}
}

// sendEmail envoie un email via le mailer. Non bloquant.
func (d *Dispatcher) sendEmail(userID string, email EmailContent) {
	// Récupérer l'email du user
	var to string
	err := db.WithSystemTx(context.Background(), d.pool, func(tx pgx.Tx) error {
		return tx.QueryRow(context.Background(),
			`SELECT email FROM "User" WHERE id = $1`, userID).Scan(&to)
	})
	if err != nil {
		d.logger.Warn("notification.Dispatcher: sendEmail user email not found",
			"userId", userID, "error", err)
		return
	}
	if to == "" {
		return
	}

	go func() {
		if err := d.mailer.Send(mailer.Email{
			To:      to,
			Subject: email.Subject,
			Body:    email.Body,
			HTML:    email.HTML,
		}); err != nil {
			d.logger.Warn("notification.Dispatcher: email send failed",
				"userId", userID, "to", to, "subject", email.Subject, "error", err)
		}
	}()
}

// sendTelegram envoie un message Telegram à l'utilisateur (canal 7 —
// SECT-NOTIF-TELEGRAM-1) via le bot partagé de l'établissement, si
// l'utilisateur a lié son compte (User.telegramChatId, deep-link /profil)
// et que le sender est configuré.
//
// Asynchrone (goroutine, comme l'email) : le message ne doit JAMAIS
// retarder la réponse HTTP — un fanout de 200 étudiants se déroule à
// 25 msg/s (~8 s) en arrière-plan. Non bloquant : erreur Bot API → log +
// skip (les autres canaux continuent).
//
// Auto-guérison : si Telegram répond « bot was blocked by the user » /
// « chat not found » / « user is deactivated », le chat_id est périmé — on
// le retire (best-effort) pour ne pas re-échouer à chaque annonce.
//
// Le texte est construit à partir de l'Event (titre + message + lien
// d'action si fourni) — format court adapté à la messagerie Telegram.
func (d *Dispatcher) sendTelegram(ctx context.Context, event Event, payload map[string]any) {
	// Récupérer le chat_id Telegram du user (claims système — service).
	var chatID string
	err := db.WithSystemTx(ctx, d.pool, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx,
			`SELECT COALESCE("telegramChatId", '') FROM "User" WHERE "id" = $1`, event.UserID).Scan(&chatID)
	})
	if err != nil {
		d.logger.Warn("notification.sendTelegram: chat id lookup failed (colonne absente ? migration 000142)",
			"userId", event.UserID, "error", err)
		return
	}
	if chatID == "" {
		return // compte non lié → canal skip (normal)
	}

	// Construire le texte du message (court, avec lien d'action si présent).
	// SECT-NOTIF-DEVOIR-1 : le lien d'action est ABSOLU — un chemin relatif
	// nu (ex : /mes-devoirs) n'est pas cliquable depuis un chat Telegram,
	// externe au navigateur. Les autres canaux (in-app/SSE/push) restent
	// relatifs : le frontend les résout lui-même.
	actionURL := event.ActionURL
	if actionURL != "" && strings.HasPrefix(actionURL, "/") && d.appBaseURL != "" {
		actionURL = strings.TrimSuffix(d.appBaseURL, "/") + actionURL
	}
	text := "🔔 " + event.Titre + "\n" + event.Message
	if actionURL != "" {
		text += "\n\n👉 " + actionURL
	}
	text += "\n\n— SECT"

	go func() {
		// Context détaché de la requête HTTP : l'envoi vit sa propre
		// vie (fire-and-forget), plafond couvrant un backoff 429.
		sendCtx, cancel := context.WithTimeout(context.Background(), 60*time.Second)
		defer cancel()
		if err := d.telegramSender.SendMessage(sendCtx, chatID, text); err != nil {
			d.logger.Warn("notification.sendTelegram: send failed",
				"userId", event.UserID, "chatId", chatID, "type", event.Type, "error", err)
			d.clearStaleTelegramChatID(event.UserID, err)
			return
		}
		d.logger.Info("Telegram message sent",
			"userId", event.UserID, "chatId", chatID, "type", event.Type)
	}()
}

// clearStaleTelegramChatID retire un chat_id périmé (utilisateur a bloqué/
// supprimé le bot) — best-effort, jamais bloquant. Indicateurs d'erreur de
// la Bot API : "bot was blocked by the user", "chat not found",
// "user is deactivated".
func (d *Dispatcher) clearStaleTelegramChatID(userID string, sendErr error) {
	if sendErr == nil {
		return
	}
	msg := sendErr.Error()
	if !strings.Contains(msg, "blocked") &&
		!strings.Contains(msg, "chat not found") &&
		!strings.Contains(msg, "deactivated") {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	err := db.WithSystemTx(ctx, d.pool, func(tx pgx.Tx) error {
		ct, err := tx.Exec(ctx, `
                        UPDATE "User" SET "telegramChatId" = NULL, "updatedAt" = CURRENT_TIMESTAMP
                        WHERE "id" = $1`, userID)
		if err != nil {
			return err
		}
		if ct.RowsAffected() == 0 {
			return fmt.Errorf("user %s introuvable", userID)
		}
		return nil
	})
	if err != nil {
		d.logger.Warn("notification.sendTelegram: clear stale chat id failed",
			"userId", userID, "error", err)
		return
	}
	d.logger.Info("Telegram chat id cleared (utilisateur a bloqué/supprimé le bot)",
		"userId", userID)
}

// FormatRFC3339 helper pour les timestamps (utilisé par les callers).
func FormatRFC3339(t time.Time) string { return t.UTC().Format(time.RFC3339) }

// Error wrapper (au cas où un caller veut vérifier le type d'erreur).
type DispatchError struct {
	Reason string
}

func (e *DispatchError) Error() string { return fmt.Sprintf("dispatch: %s", e.Reason) }
