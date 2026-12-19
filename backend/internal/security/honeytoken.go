// Package security — contrôles de détection sécurité SECT.
//
// ADR-0015 (SECT-HONEYTOKEN-1) : honeytokens — détection d'exfiltration.
//
// Un honeytoken est un identifiant SYNTHÉTIQUE planté dans le dépôt (fichiers
// de configuration « de sauvegarde », archives ops) qui ressemble à un secret
// de production. Aucun service réel ne le connaît : sa seule utilité est que
// TOUTE requête qui le présente contre l'API prouve qu'une personne (ou un
// agent) a lu le dépôt et tente de s'en servir — signal d'exfiltration.
//
// Contrairement au « code leurre » (rejeté — ADR-0015 §2), l'honeytoken
// détecte au lieu d'embrouiller : il ne trompe personne, il alerte.
//
// Deux kinds de leurres, chargés depuis la variable d'environnement
// HONEYTOKENS (format : « label=kind:value », séparés par des virgules) :
//
//	key  — identifiant littéral (clé de service factice). Alerte dès qu'il
//	       apparaît dans un header « Authorization: Bearer » ou le cookie
//	       « access_token », indépendamment de la réponse de l'endpoint.
//	jwt  — faux JWT_SECRET. Un voleur de configuration tentera de FORGER des
//	       tokens avec le secret volé : tout JWT dont la signature HMAC
//	       vérifie avec ce secret déclenche l'alerte (les claims forgées —
//	       role, sub — sont incluses à titre forensique).
//
// Comportement côté attaquant : INDISCERNABLE d'un token invalide ordinaire.
// Le middleware alerte puis laisse la requête suivre son cours normal (le
// middleware Auth rejette ensuite avec le 401 habituel) — aucune différence
// de latence ou de réponse ne permet de conclure à la détection.
//
// Canaux d'alerte (réutilisent la configuration alerting existante, ADR-0012) :
// webhook Discord (DISCORD_WEBHOOK_URL) + email dédié (ALERTING_EMAIL_TO via
// le mailer Resend/SMTP/Log). Anti-spam : une alerte par label et par fenêtre
// de cooldown (défaut 15 min) ; les occurrences supprimées restent journalisées
// côté serveur (le volume de probing reste observable dans les logs).
//
// Fail-open : aucune erreur de ce package ne doit jamais casser une requête
// légitime. Canaux non configurés → journalisation honnête (jamais silencieux).
package security

import (
	"bytes"
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"log/slog"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/udevrard7/sect/backend/internal/mailer"
)

// ─── Définition des leurres ───

// honeyKind distingue les deux familles de leurres.
type honeyKind string

const (
	// kindKey : identifiant littéral (match exact sur le token présenté).
	kindKey honeyKind = "key"
	// kindJWT : faux secret de signature JWT (détection de tokens forgés).
	kindJWT honeyKind = "jwt"
)

// honeyEntry est un leurre individuel chargé depuis HONEYTOKENS.
type honeyEntry struct {
	Label string // identifie le fichier source du leurre (ex: legacy-config-bak)
	Kind  honeyKind
	Value string
}

// ParseHoneytokens parse la variable HONEYTOKENS.
//
//	Format : « label=kind:value », entrées séparées par des virgules.
//	Exemple : legacy-bak=jwt:<hex64>,legacy-bak-admin=key:sect_sk_<hex32>
//
// Les entrées invalides sont journalisées en erreur et ignorées (fail-open :
// une coquille ne doit jamais empêcher le boot — mais elle reste VISIBLE).
// Retourne les entrées valides.
func ParseHoneytokens(raw string, logger *slog.Logger) []honeyEntry {
	if strings.TrimSpace(raw) == "" {
		return nil
	}
	var entries []honeyEntry
	for i, part := range strings.Split(raw, ",") {
		part = strings.TrimSpace(part)
		if part == "" {
			continue
		}
		eq := strings.Index(part, "=")
		if eq <= 0 {
			logger.Error("HONEYTOKENS: entrée ignorée (format label=kind:value attendu)", "index", i, "entry", redactEntry(part))
			continue
		}
		label := strings.TrimSpace(part[:eq])
		rest := strings.TrimSpace(part[eq+1:])
		colon := strings.Index(rest, ":")
		if colon <= 0 || colon == len(rest)-1 {
			logger.Error("HONEYTOKENS: entrée ignorée (kind:value attendu)", "label", label, "entry", redactEntry(part))
			continue
		}
		kind := honeyKind(strings.TrimSpace(rest[:colon]))
		value := strings.TrimSpace(rest[colon+1:])
		if kind != kindKey && kind != kindJWT {
			logger.Error("HONEYTOKENS: kind inconnu (key|jwt)", "label", label, "kind", string(kind))
			continue
		}
		if len(value) < 16 {
			logger.Error("HONEYTOKENS: valeur trop courte (min 16)", "label", label)
			continue
		}
		entries = append(entries, honeyEntry{Label: label, Kind: kind, Value: value})
	}
	return entries
}

// redactEntry n'affiche jamais une valeur de leurre dans les logs.
func redactEntry(s string) string {
	if i := strings.Index(s, ":"); i >= 0 && i < len(s)-1 {
		return s[:i+1] + "…"
	}
	return "…"
}

// ─── Alerter (Discord + email, anti-spam) ───

// Event décrit une utilisation détectée d'un honeytoken.
type Event struct {
	Label            string // leurre déclenché (identifie le fichier fuité)
	Kind             string // "key" | "jwt-forgery"
	Source           string // "Authorization: Bearer" | "cookie access_token"
	IP               string
	Method           string
	Path             string
	UserAgent        string
	ForgedRole       string // jwt-forgery seulement : role prétendu
	ForgedSub        string // jwt-forgery seulement : subject prétendu
	TokenFingerprint string // sha256 du token présenté, 8 premiers hex
}

// Alerter dispatche les alertes honeytoken sur les canaux externes.
type Alerter struct {
	discordURL string
	emailTo    string
	mailer     mailer.Mailer
	logger     *slog.Logger
	client     *http.Client

	cooldown time.Duration
	mu       sync.Mutex
	lastSent map[string]time.Time
}

// NewAlerter construit l'alerter. Les canaux vides sont journalisés au
// déclenchement (dégradation honnête — jamais de silence feint).
func NewAlerter(discordURL, emailTo string, m mailer.Mailer, logger *slog.Logger) *Alerter {
	return &Alerter{
		discordURL: discordURL,
		emailTo:    emailTo,
		mailer:     m,
		logger:     logger,
		client:     &http.Client{Timeout: 10 * time.Second},
		cooldown:   15 * time.Minute,
		lastSent:   make(map[string]time.Time),
	}
}

// Trigger journalise + dispatche une alerte (anti-spam par label).
// Ne bloque jamais : l'envoi effectif part en goroutine.
func (a *Alerter) Trigger(evt Event) {
	a.mu.Lock()
	last, seen := a.lastSent[evt.Label]
	cool := a.cooldown
	if cool <= 0 {
		cool = 15 * time.Minute
	}
	if seen && time.Since(last) < cool {
		a.mu.Unlock()
		a.logger.Warn("honeytoken déclenché (alerte externe en cooldown, occurrence journalisée)",
			"label", evt.Label, "kind", evt.Kind, "ip", evt.IP,
			"path", evt.Path, "source", evt.Source)
		return
	}
	a.lastSent[evt.Label] = time.Now()
	a.mu.Unlock()

	a.logger.Error("HONEYTOKEN DÉCLENCHÉ — exfiltration présumée",
		"label", evt.Label, "kind", evt.Kind, "ip", evt.IP,
		"method", evt.Method, "path", evt.Path, "source", evt.Source,
		"user_agent", evt.UserAgent, "fingerprint", evt.TokenFingerprint,
		"forged_role", evt.ForgedRole, "forged_sub", evt.ForgedSub)

	go a.dispatch(evt)
}

func (a *Alerter) dispatch(evt Event) {
	ts := time.Now().UTC().Format("2006-01-02 15:04:05 UTC")
	desc := fmt.Sprintf(
		"**Leurre :** %s\n**Type :** %s\n**IP :** %s\n**Requête :** %s %s\n**Vecteur :** %s\n**User-Agent :** %s\n**Empreinte token :** %s",
		evt.Label, evt.Kind, evt.IP, evt.Method, evt.Path, evt.Source,
		truncate(evt.UserAgent, 120), evt.TokenFingerprint)
	if evt.ForgedRole != "" || evt.ForgedSub != "" {
		desc += fmt.Sprintf("\n**Claims forgées :** role=%s sub=%s", evt.ForgedRole, truncate(evt.ForgedSub, 40))
	}
	desc += "\n\n*Runbook : ADR-0015 §6 — identifier le fichier source, faire tourner les secrets réels, auditer les accès.*"

	// Canal 1 : webhook Discord (embed rouge, footer distinct du monitoring).
	if a.discordURL == "" {
		a.logger.Warn("honeytoken: Discord non configuré (DISCORD_WEBHOOK_URL) — alerte journalisée seulement")
	} else {
		payload, _ := json.Marshal(map[string]any{
			"embeds": []map[string]any{{
				"title":       "SECT Security — Honeytoken déclenché : " + evt.Label,
				"description": desc,
				"color":       0xC0392B,
				"footer":      map[string]string{"text": "SECT Security"},
				"timestamp":   time.Now().UTC().Format(time.RFC3339),
			}},
		})
		resp, err := a.client.Post(a.discordURL, "application/json", bytes.NewReader(payload))
		if err != nil {
			a.logger.Error("honeytoken: envoi Discord échoué", "error", err.Error())
		} else {
			_ = resp.Body.Close()
			if resp.StatusCode >= 300 {
				a.logger.Error("honeytoken: Discord a répondu", "status", resp.StatusCode)
			}
		}
	}

	// Canal 2 : email dédié (via le mailer existant Resend > SMTP > Log).
	if a.emailTo == "" {
		a.logger.Warn("honeytoken: email d'alerte non configuré (ALERTING_EMAIL_TO) — alerte journalisée seulement")
	} else if a.mailer != nil {
		subject := "[SECT SECURITY] Honeytoken déclenché : " + evt.Label
		body := fmt.Sprintf(
			"ALERTE SÉCURITÉ — SECT\n\n"+
				"Un honeytoken (identifiant leurre planté dans le dépôt) a été utilisé contre l'API.\n"+
				"Cela indique qu'une personne a lu le dépôt et tente d'exploiter des secrets volés.\n\n"+
				"Leurre déclenché : %s\n"+
				"Type : %s\n"+
				"Date : %s\n"+
				"IP : %s\n"+
				"Requête : %s %s\n"+
				"Vecteur : %s\n"+
				"User-Agent : %s\n"+
				"Empreinte du token : %s\n",
			evt.Label, evt.Kind, ts, evt.IP, evt.Method, evt.Path,
			evt.Source, evt.UserAgent, evt.TokenFingerprint)
		if evt.ForgedRole != "" || evt.ForgedSub != "" {
			body += fmt.Sprintf("Claims JWT forgées : role=%s sub=%s\n", evt.ForgedRole, evt.ForgedSub)
		}
		body += "\nRunbook : ADR-0015 §6 (docs/desktop/ADR/0015-honeytokens-detection-exfiltration.md)\n" +
			"1. Identifier le fichier source du leurre (tableau §4 de l'ADR).\n" +
			"2. Faire tourner les secrets RÉELS concernés par ce fichier.\n" +
			"3. Auditer les accès au dépôt et les logs de l'API autour de l'IP source.\n"
		if err := a.mailer.Send(mailer.Email{To: a.emailTo, Subject: subject, Body: body}); err != nil {
			a.logger.Error("honeytoken: envoi email échoué", "error", err.Error(), "to", a.emailTo)
		}
	}
}

func truncate(s string, n int) string {
	if len(s) <= n {
		return s
	}
	return s[:n] + "…"
}

// ─── Détecteur (middleware HTTP) ───

// Detector inspecte chaque requête entrante à la recherche de honeytokens.
type Detector struct {
	literals   map[string]string // valeur → label (kind=key)
	jwtSecrets []honeyEntry      // kind=jwt
	alerter    *Alerter
	logger     *slog.Logger
}

// NewDetector construit le détecteur depuis la valeur brute de HONEYTOKENS.
func NewDetector(raw string, alerter *Alerter, logger *slog.Logger) *Detector {
	entries := ParseHoneytokens(raw, logger)
	d := &Detector{
		literals: make(map[string]string),
		alerter:  alerter,
		logger:   logger,
	}
	for _, e := range entries {
		switch e.Kind {
		case kindKey:
			d.literals[e.Value] = e.Label
		case kindJWT:
			d.jwtSecrets = append(d.jwtSecrets, e)
		}
	}
	logger.Info("honeytokens chargés (ADR-0015)",
		"litteraux", len(d.literals), "secrets_jwt", len(d.jwtSecrets))
	return d
}

// Enabled indique si au moins un leurre est actif.
func (d *Detector) Enabled() bool {
	return d != nil && (len(d.literals) > 0 || len(d.jwtSecrets) > 0)
}

// Middleware inspecte la requête puis la laisse suivre son cours normal.
// L'inspection ne modifie JAMAIS la réponse (indiscernabilité de la détection).
func (d *Detector) Middleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if d.Enabled() {
			d.inspect(r)
		}
		next.ServeHTTP(w, r)
	})
}

func (d *Detector) inspect(r *http.Request) {
	token, source := extractPresentedToken(r)
	if token == "" {
		return
	}
	evt := Event{
		Source:           source,
		IP:               clientIP(r),
		Method:           r.Method,
		Path:             r.URL.Path,
		UserAgent:        r.UserAgent(),
		TokenFingerprint: fingerprint(token),
	}

	// 1. Match littéral (clé de service leurre).
	if label, ok := d.literals[token]; ok {
		evt.Label = label
		evt.Kind = "key"
		d.alerter.Trigger(evt)
		return
	}

	// 2. JWT forgé avec un faux secret (signature HMAC valide sous un secret leurre).
	if len(d.jwtSecrets) > 0 && strings.Count(token, ".") == 2 {
		if label, role, sub := matchForgedJWT(token, d.jwtSecrets); label != "" {
			evt.Label = label
			evt.Kind = "jwt-forgery"
			evt.ForgedRole = role
			evt.ForgedSub = sub
			d.alerter.Trigger(evt)
		}
	}
}

// extractPresentedToken reprend la logique exacte du middleware Auth
// (cookie access_token prioritaire, puis Authorization: Bearer) pour
// inspecter le même token que celui qui serait vérifié.
func extractPresentedToken(r *http.Request) (token, source string) {
	if cookie, err := r.Cookie("access_token"); err == nil && cookie.Value != "" {
		return cookie.Value, "cookie access_token"
	}
	authHeader := r.Header.Get("Authorization")
	if parts := strings.SplitN(authHeader, " ", 2); len(parts) == 2 && parts[0] == "Bearer" {
		return parts[1], "Authorization: Bearer"
	}
	return "", ""
}

// matchForgedJWT vérifie la signature du token contre chaque secret leurre.
// Retourne le label du leurre correspondant + les claims forgées (forensique).
func matchForgedJWT(token string, secrets []honeyEntry) (label, role, sub string) {
	parts := strings.SplitN(token, ".", 3)
	sig, err := base64.RawURLEncoding.DecodeString(parts[2])
	if err != nil {
		return "", "", ""
	}
	signingInput := []byte(parts[0] + "." + parts[1])
	for _, e := range secrets {
		mac := hmac.New(sha256.New, []byte(e.Value))
		mac.Write(signingInput)
		if hmac.Equal(mac.Sum(nil), sig) {
			role, sub = decodeForgedClaims(parts[1])
			return e.Label, role, sub
		}
	}
	return "", "", ""
}

// decodeForgedClaims extrait role/sub du payload (best-effort, forensique).
func decodeForgedClaims(payloadB64 string) (role, sub string) {
	payload, err := base64.RawURLEncoding.DecodeString(payloadB64)
	if err != nil {
		return "", ""
	}
	var c struct {
		Role string `json:"role"`
		Sub  string `json:"sub"`
	}
	if json.Unmarshal(payload, &c) == nil {
		return c.Role, c.Sub
	}
	return "", ""
}

// clientIP — X-Forwarded-For (Caddy) puis X-Real-IP puis RemoteAddr.
func clientIP(r *http.Request) string {
	if xff := r.Header.Get("X-Forwarded-For"); xff != "" {
		return strings.TrimSpace(strings.Split(xff, ",")[0])
	}
	if xrip := r.Header.Get("X-Real-IP"); xrip != "" {
		return xrip
	}
	host, _, err := net.SplitHostPort(r.RemoteAddr)
	if err != nil {
		return r.RemoteAddr
	}
	return host
}

// fingerprint — sha256 du token, 8 premiers hex (jamais le token en clair).
func fingerprint(token string) string {
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:4])
}
