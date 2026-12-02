// Package middleware — middlewares HTTP du backend SECT.
package middleware

import (
	"log/slog"
	"net"
	"net/http"
	"strings"
	"time"
)

// statusRecorder capture le status code pour le logging.
type statusRecorder struct {
	http.ResponseWriter
	status int
}

func (r *statusRecorder) WriteHeader(code int) {
	r.status = code
	r.ResponseWriter.WriteHeader(code)
}

// Unwrap expose le writer sous-jacent à http.ResponseController (SECT-LATENCY-3).
// Sans cette méthode, le wrapper masque le *http.response du serveur qui seul
// sait réarmer le write deadline — les handlers SSE et landing-demo avaient
// leurs écrits tués silencieusement par WriteTimeout=30s (cf. writedeadline.go).
func (r *statusRecorder) Unwrap() http.ResponseWriter {
	return r.ResponseWriter
}

// GetClientIP extrait l'IP RÉELLE du client depuis les headers de proxy.
//
// SECT-AUDIT-2026-12 (H4) — AVANT : CF-Connecting-IP puis X-Forwarded-For[0]
// étaient honorés INCONDITIONNELLEMENT. Or l'origine Render (*.onrender.com)
// reste joignable directement : un attaquant forgeait « CF-Connecting-IP » ou
// un XFF dont il contrôle la PREMIÈRE entrée (les proxies qui ajoutent à la
// fin : « usurpée, vraie_ip ») → contournement de tous les rate-limits par IP
// et pollution des AuditLog.
//
// APRÈS (topologie réelle : Caddy OCI devant le Go en 127.0.0.1, router
// Render en IP privée, Caddy ≥ 2.7 RÉÉCRIT le XFF du client non trusté) :
//  1. Les headers forwardés ne sont honorés QUE si le pair direct
//     (RemoteAddr) est une IP privée/loopback (Caddy local, routeur interne
//     Render, conteneur Docker) ;
//  2. X-Forwarded-For est lu de DROITE à GAUCHE en sautant les IP privées :
//     la dernière IP PUBLIQUE est celle ajoutée par le proxy de confiance
//     le plus proche — inutilisable comme vecteur d'usurpation (une entrée
//     forgée par le client se retrouve à GAUCHE, jamais à droite) ;
//  3. CF-Connecting-IP/X-Real-IP en derniers recours (jamais en premier :
//     un client direct peut les forger) ;
//  4. RemoteAddr sinon (pair public direct = Vercel egress appelant l'API
//     côté serveur, ou client sans proxy).
func GetClientIP(r *http.Request) string {
	// Pair direct : IP de la connexion TCP qui nous arrive.
	peer := remoteHost(r)

	if isPrivateOrLoopback(peer) {
		// 1. X-Forwarded-For — lecture droite→gauche, première IP publique.
		if xff := r.Header.Get("X-Forwarded-For"); xff != "" {
			parts := strings.Split(xff, ",")
			for i := len(parts) - 1; i >= 0; i-- {
				ip := strings.TrimSpace(parts[i])
				if ip == "" || isPrivateOrLoopback(ip) {
					continue
				}
				if net.ParseIP(ip) != nil {
					return ip
				}
			}
		}
		// 2. X-Real-IP (posé par certains proxies internes)
		if xrip := strings.TrimSpace(r.Header.Get("X-Real-IP")); xrip != "" && net.ParseIP(xrip) != nil {
			return xrip
		}
		// 3. CF-Connecting-IP (uniquement si derrière Cloudflare ET pair
		// privé — sinon un client direct peut le forger).
		if cf := strings.TrimSpace(r.Header.Get("CF-Connecting-IP")); cf != "" && net.ParseIP(cf) != nil {
			return cf
		}
	}

	// 4. Pair direct (privé si aucun header exploitable, public sinon).
	return peer
}

// remoteHost retourne l'IP du pair TCP sans le port.
func remoteHost(r *http.Request) string {
	ip, _, err := net.SplitHostPort(r.RemoteAddr)
	if err != nil {
		return strings.TrimSpace(r.RemoteAddr)
	}
	return ip
}

// isPrivateOrLoopback : IP privée (RFC1918), loopback, link-local v6 ou
// unspecified. Ces plages = proxies de confiance de la topologie SECT
// (Caddy 127.0.0.1, réseau Docker interne 172.x, routeur Render 10.x).
func isPrivateOrLoopback(ipStr string) bool {
	ip := net.ParseIP(ipStr)
	if ip == nil {
		return false
	}
	if ip.IsLoopback() || ip.IsPrivate() || ip.IsLinkLocalUnicast() || ip.IsUnspecified() {
		return true
	}
	return false
}

// Logging middleware : log chaque requête HTTP avec method, path, status, durée, IP réelle.
func Logging(logger *slog.Logger) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			start := time.Now()
			rec := &statusRecorder{ResponseWriter: w, status: 200}

			next.ServeHTTP(rec, r)

			logger.Info("request",
				"method", r.Method,
				"path", r.URL.Path,
				"status", rec.status,
				"duration_ms", time.Since(start).Milliseconds(),
				"client_ip", GetClientIP(r),
				"user_agent", r.Header.Get("User-Agent"),
			)
		})
	}
}
