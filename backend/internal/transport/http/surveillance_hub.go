// Package http — hub WebSocket temps réel pour la surveillance.
//
// SurveillanceHub gère les connexions WebSocket des enseignants surveillants.
// Chaque client s'abonne à des epreuveIds spécifiques. Quand un événement
// survient (session démarrée, soumise, alerte déclenchée), le hub pousse
// immédiatement l'événement aux clients abonnés — éliminant le polling
// TanStack Query (30s) et le SSE surveillanceStream (10s).
//
// OPT-7 : remplace le polling par push WebSocket. Pour N enseignants
// surveillants, au lieu de N×2 requêtes toutes les 30s (sessions + stats),
// seuls les événements réels sont poussés (~0 requêtes en période calme).
package http

import (
	"context"
	"encoding/json"
	"log/slog"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/gorilla/websocket"
	"github.com/jackc/pgx/v5"
	appdb "github.com/udevrard7/sect/backend/internal/db"
	"github.com/udevrard7/sect/backend/internal/middleware"
)

// ============================================================
// MESSAGE TYPE
// ============================================================

// SurveillanceWSMessage represents a message pushed to surveillance clients.
type SurveillanceWSMessage struct {
	Type      string          `json:"type"`      // SESSION_STARTED, SESSION_SUBMITTED, ALERT_TRIGGERED, SESSION_UPDATED
	EpreuveID string          `json:"epreuveId"` // Which exam this relates to
	Payload   json.RawMessage `json:"payload"`   // The actual data
	Timestamp string          `json:"timestamp"`
}

// SurveillanceWSSubscribe is the command sent by the client to subscribe/unsubscribe.
type SurveillanceWSSubscribe struct {
	Action     string   `json:"action"`     // "subscribe" or "unsubscribe"
	EpreuveIDs []string `json:"epreuveIds"` // epreuve IDs to subscribe to
}

// ============================================================
// CLIENT
// ============================================================

// SurveillanceWSClient represents a connected surveillance WebSocket client.
type SurveillanceWSClient struct {
	userID string
	// SECT-AUDIT-2026-12 (H3) : claims du client — nécessaires pour valider
	// chaque epreuveId à la souscription (anti-IDOR multi-tenant).
	claims     appdb.SessionClaims
	epreuveIDs map[string]bool // Which epreuves this client is monitoring
	// SECT-AUDIT-2026-12 (C1 fiabilité) : epreuveIDs est lue par le hub
	// (Run → broadcast) et écrite par ReadPump (subscribe/unsubscribe) depuis
	// DEUX goroutines distinctes — accès concurrent read+write d'une map Go =
	// « fatal error: concurrent map read and map write », NON récupérable →
	// crash du process entier en plein examen. Mutex dédié.
	epreuveMu sync.RWMutex
	// validerEpreuve vérifie via RLS que ce client a le droit de surveiller
	// cette épreuve (closure sur le pool — injectée à la connexion).
	validerEpreuve func(ctx context.Context, claims appdb.SessionClaims, epreuveID string) bool
	conn           *websocket.Conn
	hub            *SurveillanceHub
	send           chan []byte
}

// WritePump pumps messages from the hub to the WebSocket connection.
func (c *SurveillanceWSClient) WritePump() {
	ticker := time.NewTicker(30 * time.Second) // ping
	defer func() {
		ticker.Stop()
		_ = c.conn.Close()
	}()
	for {
		select {
		case message, ok := <-c.send:
			_ = c.conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if !ok {
				_ = c.conn.WriteMessage(websocket.CloseMessage, []byte{})
				return
			}
			if err := c.conn.WriteMessage(websocket.TextMessage, message); err != nil {
				return
			}
		case <-ticker.C:
			_ = c.conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if err := c.conn.WriteMessage(websocket.PingMessage, nil); err != nil {
				return
			}
		}
	}
}

// ReadPump pumps messages from the WebSocket connection to the hub.
// Parses subscribe/unsubscribe commands from the client.
func (c *SurveillanceWSClient) ReadPump() {
	defer func() {
		c.hub.unregister <- c
		_ = c.conn.Close()
	}()
	_ = c.conn.SetReadDeadline(time.Now().Add(60 * time.Second))
	c.conn.SetPongHandler(func(string) error {
		_ = c.conn.SetReadDeadline(time.Now().Add(60 * time.Second))
		return nil
	})
	for {
		_, message, err := c.conn.ReadMessage()
		if err != nil {
			break
		}
		// Parse subscription messages from client
		var cmd SurveillanceWSSubscribe
		if err := json.Unmarshal(message, &cmd); err != nil {
			continue
		}
		switch cmd.Action {
		case "subscribe":
			// SECT-AUDIT-2026-12 (H3) : valider CHAQUE epreuveId via RLS avant
			// l'abonnement — sinon un enseignant de l'établissement A pouvait
			// s'abonner aux épreuves d'un établissement B (fuite temps réel des
			// métadonnées élèves + alertes anti-triche inter-tenant). Les IDs
			// non autorisés sont ignorés silencieusement (log côté serveur).
			for _, id := range cmd.EpreuveIDs {
				if c.validerEpreuve != nil {
					ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
					autorise := c.validerEpreuve(ctx, c.claims, id)
					cancel()
					if !autorise {
						slog.Warn("surveillance WS: subscribe epreuve non autorisé (rejet)",
							"userId", c.userID, "epreuveId", id)
						continue
					}
				}
				c.epreuveMu.Lock()
				c.epreuveIDs[id] = true
				c.epreuveMu.Unlock()
			}
		case "unsubscribe":
			c.epreuveMu.Lock()
			for _, id := range cmd.EpreuveIDs {
				delete(c.epreuveIDs, id)
			}
			c.epreuveMu.Unlock()
		}
	}
}

// estAbonne retourne (sous lock) si ce client surveille l'épreuve donnée.
// SECT-AUDIT-2026-12 (C1 fiabilité) : lecture thread-safe depuis Run.
func (c *SurveillanceWSClient) estAbonne(epreuveID string) bool {
	c.epreuveMu.RLock()
	defer c.epreuveMu.RUnlock()
	return c.epreuveIDs[epreuveID]
}

// ============================================================
// HUB
// ============================================================

// SurveillanceHub manages WebSocket connections for real-time surveillance.
type SurveillanceHub struct {
	clients    map[*SurveillanceWSClient]bool
	broadcast  chan *SurveillanceWSMessage
	register   chan *SurveillanceWSClient
	unregister chan *SurveillanceWSClient
	mu         sync.RWMutex
	logger     *slog.Logger
}

// NewSurveillanceHub creates a new SurveillanceHub.
func NewSurveillanceHub(logger *slog.Logger) *SurveillanceHub {
	return &SurveillanceHub{
		clients:    make(map[*SurveillanceWSClient]bool),
		broadcast:  make(chan *SurveillanceWSMessage, 256),
		register:   make(chan *SurveillanceWSClient),
		unregister: make(chan *SurveillanceWSClient),
		logger:     logger,
	}
}

// Run starts the hub's event loop. Should be called in a goroutine.
// SECT-AUDIT-2026-12 (C1 fiabilité) : si la boucle panique, les channels
// register/unregister (non bufferisés) bloquent tous les handlers à jamais
// → fuite goroutines+fds. Le recover loggue et la boucle redémarre.
func (h *SurveillanceHub) Run() {
	for {
		h.runLoop()
	}
}

func (h *SurveillanceHub) runLoop() {
	defer func() {
		if r := recover(); r != nil {
			h.logger.Error("surveillance hub Run panic (redémarrage de la boucle)", "panic", r)
		}
	}()
	for {
		select {
		case client := <-h.register:
			h.mu.Lock()
			h.clients[client] = true
			h.mu.Unlock()
			h.logger.Info("surveillance WS client connected", "userID", client.userID, "totalClients", len(h.clients))

		case client := <-h.unregister:
			h.mu.Lock()
			if _, ok := h.clients[client]; ok {
				delete(h.clients, client)
				close(client.send)
			}
			h.mu.Unlock()
			h.logger.Info("surveillance WS client disconnected", "userID", client.userID, "totalClients", len(h.clients))

		case msg := <-h.broadcast:
			data, err := json.Marshal(msg)
			if err != nil {
				h.logger.Error("failed to marshal surveillance WS message", "error", err)
				continue
			}
			// SECT-AUDIT-2026-12 (C1) : collecter D'ABORD les destinataires sous
			// RLock (epreuveIDs lus sous le mutex dédié du client — cf.
			// estAbonne), PUIS déconnecter les buffers pleins sous Lock —
			// l'ancien pattern RUnlock→Lock→RLock pendant le range fragilisait
			// l'itération.
			var pleins []*SurveillanceWSClient
			h.mu.RLock()
			for client := range h.clients {
				// Only send to clients monitoring this epreuve
				if client.estAbonne(msg.EpreuveID) {
					select {
					case client.send <- data:
					default:
						// Client buffer full, disconnect after the RUnlock.
						pleins = append(pleins, client)
					}
				}
			}
			h.mu.RUnlock()
			for _, client := range pleins {
				h.mu.Lock()
				if _, ok := h.clients[client]; ok {
					delete(h.clients, client)
					close(client.send)
				}
				h.mu.Unlock()
			}
		}
	}
}

// BroadcastEvent sends a surveillance event to all connected clients watching
// the given epreuve. Non-blocking: drops the message if the broadcast channel
// is full (client will get the next event or a polling refresh).
func (h *SurveillanceHub) BroadcastEvent(msgType, epreuveID string, payload any) {
	if h == nil || epreuveID == "" {
		return
	}
	payloadData, err := json.Marshal(payload)
	if err != nil {
		return
	}
	msg := &SurveillanceWSMessage{
		Type:      msgType,
		EpreuveID: epreuveID,
		Payload:   payloadData,
		Timestamp: time.Now().UTC().Format(time.RFC3339),
	}
	select {
	case h.broadcast <- msg:
	default:
		h.logger.Warn("surveillance broadcast channel full, dropping message")
	}
}

// ClientCount returns the number of connected surveillance WS clients (for monitoring).
func (h *SurveillanceHub) ClientCount() int {
	if h == nil {
		return 0
	}
	h.mu.RLock()
	defer h.mu.RUnlock()
	return len(h.clients)
}

// ============================================================
// WEBSOCKET UPGRADER + HANDLER
// ============================================================

// surveillanceAllowedOrigins : origines autorisées pour l'upgrade WebSocket
// (SECT-AUDIT-2026-12, B4). Initialisées depuis les origines CORS au montage
// du routeur (setSurveillanceWSAllowedOrigins) — une page malveillante d'une
// autre origine ne peut plus ouvrir un WS cross-site avec le cookie d'auth.
var surveillanceAllowedOrigins sync.Map // origin(string) → true

// setSurveillanceWSAllowedOrigins alimente la allowlist (appelé une fois au
// montage du routeur, avant la première connexion).
func setSurveillanceWSAllowedOrigins(origins []string) {
	for _, o := range origins {
		if o = strings.TrimSpace(o); o != "" {
			surveillanceAllowedOrigins.Store(o, true)
		}
	}
}

// checkSurveillanceOrigin : Origin absent (client non-navigateur) → OK ;
// Origin présent → doit être dans la allowlist (mêmes origines que le CORS).
func checkSurveillanceOrigin(r *http.Request) bool {
	origin := r.Header.Get("Origin")
	if origin == "" {
		return true // clients non-navigateurs (curl, tests, mobile)
	}
	_, ok := surveillanceAllowedOrigins.Load(origin)
	return ok
}

// surveillanceUpgrader upgrades HTTP connections to WebSocket for surveillance.
var surveillanceUpgrader = websocket.Upgrader{
	ReadBufferSize:  1024,
	WriteBufferSize: 1024,
	CheckOrigin:     checkSurveillanceOrigin,
}

// validerEpreuveSurveillance vérifie via RLS (claims du client) que
// l'utilisateur a le droit de voir cette épreuve — le même filtrage que la
// page /surveillance elle-même. Retourne false en cas de doute (fail-closed).
func (s *Server) validerEpreuveSurveillance(ctx context.Context, claims appdb.SessionClaims, epreuveID string) bool {
	if epreuveID == "" {
		return false
	}
	var ok bool
	err := appdb.WithTx(ctx, s.dbPool, claims, func(tx pgx.Tx) error {
		return tx.QueryRow(ctx, `SELECT 1 FROM "Epreuve" WHERE "id" = $1`, epreuveID).Scan(&ok)
	})
	if err != nil {
		// no rows = épreuve inconnue OU interdite par RLS → refuser.
		return false
	}
	return ok
}

// handleSurveillanceWS handles WebSocket upgrade for surveillance.
// Mounted at GET /api/surveillance/ws (RequireAuth applied by router).
func (s *Server) handleSurveillanceWS(w http.ResponseWriter, r *http.Request) {
	claims, ok := middleware.ClaimsFromContext(r.Context())
	if !ok || claims.UserID == "" {
		writeJSONError(w, http.StatusUnauthorized, "authentication required")
		return
	}
	// Only teachers, admins, and responsables can use surveillance WS
	if claims.Role != "ENSEIGNANT" && claims.Role != "ADMIN" && claims.Role != "RESPONSABLE" {
		writeJSONError(w, http.StatusForbidden, "surveillance requires ENSEIGNANT, ADMIN or RESPONSABLE role")
		return
	}

	conn, err := surveillanceUpgrader.Upgrade(w, r, nil)
	if err != nil {
		// Upgrade already sends an HTTP error response
		return
	}

	client := &SurveillanceWSClient{
		userID:     claims.UserID,
		claims:     claims,
		epreuveIDs: make(map[string]bool),
		validerEpreuve: func(ctx context.Context, c appdb.SessionClaims, epreuveID string) bool {
			return s.validerEpreuveSurveillance(ctx, c, epreuveID)
		},
		conn: conn,
		hub:  s.surveillanceHub,
		send: make(chan []byte, 256),
	}

	s.surveillanceHub.register <- client

	go client.WritePump()
	go client.ReadPump()
}
