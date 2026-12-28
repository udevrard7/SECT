package http

import (
	"encoding/json"
	"net/http"
	"os"
	"strconv"

	"log/slog"
)

// SECT-MOBILE-RESTORE-2 — distribution directe de l'app mobile SANS Stores.
//
// Sans compte Google Play / Apple Developer (décision exploitant, 28 déc.
// 2026), l'app Android est distribuée DIRECTEMENT depuis la web app :
// la page /download du frontend et le mécanisme de mise à jour in-app de
// l'app mobile pointent sur CET endpoint — la version courante vit au
// même endroit que le binaire (l'URL GitHub Release du dernier build),
// mise à jour à chaque release mobile (bump des défauts = le changement
// unique à faire par release, cf. docs/mobile-roadmap-production.md).
//
// GET /api/app/android — PUBLIC (pas d'auth : l'app le consulte AVANT le
// login pour proposer la mise à jour ; la page /download du web aussi).
// Statique par conception (même discipline que /health) : aucune
// dépendance DB — la sonde de mise à jour de l'app doit rester légère.
// Les valeurs par défaut vivent dans le code (source de vérité = ce
// dépôt) et sont surchargeables par env sans redéployer le code :
// APP_ANDROID_VERSION_CODE / APP_ANDROID_VERSION_NAME / APP_ANDROID_APK_URL.
func (s *Server) androidAppVersion(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(s.androidAppVersionPayload())
}

func (s *Server) androidAppVersionPayload() map[string]any {
	// Les B2B (memory-cache léger côté exploitant) : la web app /download
	// et l'app mobile in-app update consultent la même source.
	versionCode := 4 // versionCode du build courant (mobile-v1.0.0-rc3)
	if raw := os.Getenv("APP_ANDROID_VERSION_CODE"); raw != "" {
		if v, err := strconv.Atoi(raw); err == nil && v > 0 {
			versionCode = v
		} else {
			slog.Warn("APP_ANDROID_VERSION_CODE invalide — défaut conservé", "valeur", raw)
		}
	}
	versionName := "1.0.0-rc3"
	if raw := os.Getenv("APP_ANDROID_VERSION_NAME"); raw != "" {
		versionName = raw
	}
	// URL stable du binaire signé (GitHub Release — pré-release
	// mobile-v1.0.0-rc3 ; l'URL est déterministe, créée AVANT le déploiement).
	// NOTE rc3 : nouvelle clé de signature (l'ancienne keystore a été perdue) —
	// rc2 installé doit être désinstallé avant rc3 (documenté dans les notes
	// de release + /download).
	apkURL := "https://github.com/udevrard7/SECT/releases/download/mobile-v1.0.0-rc3/SECT-android-1.0.0-rc3-release.apk"
	if raw := os.Getenv("APP_ANDROID_APK_URL"); raw != "" {
		apkURL = raw
	}
	payload := map[string]any{
		"versionCode": versionCode,
		"versionName": versionName,
		"apkUrl":      apkURL,
		// Page d'installation (permissions, étapes, iOS indisponible) —
		// le frontend la sert, l'app n'en a pas besoin mais l'API reste
		// auto-documentée.
		"downloadPageUrl": "https://sect.ftci.fr/download",
	}
	if raw := os.Getenv("APP_ANDROID_NOTES_URL"); raw != "" {
		payload["notesUrl"] = raw
	}
	return payload
}
