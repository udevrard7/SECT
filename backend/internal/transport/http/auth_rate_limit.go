// Package http — SECT-AUDIT-2026-12 (H2) : rate limiting des endpoints
// d'authentification et de souscription publics.
//
// AVANT : /api/auth/login, /api/auth/refresh, /api/auth/password-reset(+/confirm)
// et /api/subscriptions/* n'avaient AUCUNE limite par IP. Le lockout login
// (5 essais/15 min) est par COMPTE — il ne stoppe ni le credential stuffing
// multi-comptes, ni le DoS de verrouillage ciblé (5 mauvais mots de passe sur
// l'email d'un directeur → compte bloqué, renouvelable à l'infini), ni
// l'email bombing via password-reset (chaque email existant déclenche un
// envoi Resend), ni la création de comptes en masse.
//
// APRÈS : limiteur à fenêtre fixe par clé (IP, ou IP+identité pour le login)
// — pattern identique à studentSignupAllow/landingDemoAllow, généralisé.
//
// ⚠️ CONTRAINTE PRODUIT (Afrique de l'Ouest) : les écoles/cybercafés partagent
// une IP NAT, et le frontend Vercel proxifie /api/* (egress Vercel partagé).
// Les plafonds par IP « purs » sont donc GÉNÉREUX ; la précision anti-abus
// vient de la clé composite (IP + email) sur le login.
package http

import (
	"bytes"
	"encoding/json"
	"io"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/udevrard7/sect/backend/internal/middleware"
)

// ============================================================
// LIMITEUR GÉNÉRIQUE (fenêtre fixe, en mémoire)
// ============================================================

type rlEntry struct {
	count    int
	windowSt time.Time
}

type rateLimiter struct {
	mu        sync.Mutex
	buckets   map[string]*rlEntry
	max       int
	window    time.Duration
	maxKeys   int // plafond mémoire (purge des expirées au-delà)
	lastPurge time.Time
}

func newRateLimiter(max int, window time.Duration) *rateLimiter {
	return &rateLimiter{
		buckets:   make(map[string]*rlEntry),
		max:       max,
		window:    window,
		maxKeys:   20000,
		lastPurge: time.Now(),
	}
}

// allow incrémente le compteur de la clé et indique si la requête passe.
func (rl *rateLimiter) allow(key string) bool {
	rl.mu.Lock()
	defer rl.mu.Unlock()

	now := time.Now()
	// Purge périodique (toutes les 5 min) des fenêtres expirées — borne la
	// mémoire face aux IP forgées/rotées (la clé IP+email des limites composites
	// croît avec le nombre d'identités testées).
	if now.Sub(rl.lastPurge) > 5*time.Minute || len(rl.buckets) > rl.maxKeys {
		for k, e := range rl.buckets {
			if now.Sub(e.windowSt) > rl.window {
				delete(rl.buckets, k)
			}
		}
		rl.lastPurge = now
	}

	e, ok := rl.buckets[key]
	if !ok || now.Sub(e.windowSt) > rl.window {
		rl.buckets[key] = &rlEntry{count: 1, windowSt: now}
		return true
	}
	if e.count >= rl.max {
		return false
	}
	e.count++
	return true
}

// ============================================================
// MIDDLEWARES (montés dans router.go sur les routes publiques)
// ============================================================

// writeRateLimited répond 429 + Retry-After (secondes restantes).
func writeRateLimited(w http.ResponseWriter, retryAfter time.Duration) {
	w.Header().Set("Retry-After", retryAfter.String())
	writeJSONError(w, http.StatusTooManyRequests, "trop de requêtes — réessayez dans quelques instants")
}

// withIPLimit applique un plafond par IP à un handler.
func withIPLimit(rl *rateLimiter) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			ip := middleware.GetClientIP(r)
			if !rl.allow("ip:" + ip) {
				writeRateLimited(w, rl.window)
				return
			}
			next.ServeHTTP(w, r)
		})
	}
}

// withLoginLimit : plafond composite (IP + email) — stoppe le credential
// stuffing UN compte depuis UNE IP, sans pénaliser les écoles NAT (les
// étudiants distincts ont des emails distincts → clés distinctes). Le
// plafond par IP seul reste GÉNÉREUX (rush de rentrée derrière un NAT).
func withLoginLimit(perIdentity, perIP *rateLimiter) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			ip := middleware.GetClientIP(r)
			if !perIP.allow("ip:" + ip) {
				writeRateLimited(w, perIP.window)
				return
			}
			if email := loginEmailFromRequest(r); email != "" {
				if !perIdentity.allow(ip + "|" + strings.ToLower(email)) {
					writeRateLimited(w, perIdentity.window)
					return
				}
			}
			next.ServeHTTP(w, r)
		})
	}
}

// loginEmailFromRequest lit l'email du body JSON SANS le consommer (le body
// est restauré pour le handler — le login lit email+password du même JSON).
func loginEmailFromRequest(r *http.Request) string {
	if r.Body == nil || r.ContentLength == 0 {
		return ""
	}
	body, err := io.ReadAll(io.LimitReader(r.Body, 8192))
	if err != nil {
		return ""
	}
	// Restaurer le body pour le handler.
	r.Body = io.NopCloser(bytes.NewReader(body))
	var payload struct {
		Email string `json:"email"`
	}
	if err := json.Unmarshal(body, &payload); err != nil {
		return ""
	}
	return strings.TrimSpace(payload.Email)
}

// ============================================================
// INSTANCES (plafonds calibrés — cf. contrainte NAT/egress)
// ============================================================

var (
	// Login : 15 essais / 10 min par (IP, email) ; 600 / 10 min par IP
	// (200 étudiants qui se connectent en 10 min derrière le même egress
	// passent ; un spray massif d'un compte depuis une IP est bloqué bien
	// avant le plafond IP).
	loginIdentityLimiter = newRateLimiter(15, 10*time.Minute)
	loginIPLimiter       = newRateLimiter(600, 10*time.Minute)

	// Refresh : automatique côté client (401 → refresh) — plafond anti-hammer
	// uniquement, très généreux pour le NAT.
	refreshIPLimiter = newRateLimiter(1000, 10*time.Minute)

	// Password reset : 5 / 10 min par IP — l'anti-énumération renvoie
	// toujours 200, mais chaque email existant déclenche un envoi Resend :
	// c'est le plafond anti email-bombing. Un utilisateur légitime qui
	// demande 2-3 resets passe.
	passwordResetIPLimiter = newRateLimiter(5, 10*time.Minute)

	// Confirm reset : 20 / 10 min par IP (token 256 bits — le brute force
	// est de toute façon impossible ; le plafond est un garde-fou).
	passwordResetConfirmIPLimiter = newRateLimiter(20, 10*time.Minute)

	// Création de souscriptions B2C/B2B : 10 / heure par IP — stoppe la
	// création de comptes en masse (1 enseignant = 1 souscription).
	subscriptionIPLimiter = newRateLimiter(10, time.Hour)
)
