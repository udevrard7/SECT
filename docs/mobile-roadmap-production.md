# SECT Mobile — Feuille de route de mise en production (KMP Android + iOS)

| Champ | Valeur |
|---|---|
| **Date** | 28 décembre 2026 (SECT-MOBILE-RESTORE-1, à la suite de SECT-RUST-WORKER-RESILIENCE-1) |
| **Auteur** | Z.ai Code (tutorat) — à valider par l'exploitant |
| **Statut** | Mise à jour 28 déc. (soir) : **distribution directe SANS Stores opérationnelle** (SECT-MOBILE-RESTORE-2) — l'exploitant n'a pas de comptes Play/App Store pour l'instant : la Phase 3 est réaménagée autour de la web app (voir §3.6). Les décisions marquées [DÉCISION] restent ouvertes pour l'ouverture des Stores. |
| **Périmètre** | `mobile/` (Kotlin Multiplatform : module `shared`, app Android Jetpack Compose, app iOS SwiftUI), CI GitHub Actions, publication Play Store / App Store |

## 0. État des lieux (audit du 28 décembre 2026)

### 0.1 Ce qui est solide

| Composant | État | Preuve |
|---|---|---|
| **App Android** (`com.ftci.sect`, Compose) | ✅ Compile, APK release signé | run 52216955813 (`assembleRelease`), 76 tests unitaires (0 échec), APK 14,4 Mo minifié (R8), 4 ABIs, minSdk 26 / targetSdk 36 |
| **Module partagé KMP** (Ktor 3.6, kotlinx.serialization, SQLDelight 2.4, Koin 4.1) | ✅ Compile Android + iOS simulateur, `allTests` verts | job « Vérifier Shared KMP » du même run |
| **Sécurité de base** | ✅ `allowBackup=false`, cleartext interdit, `network_security_config`, EncryptedSharedPreferences (tokens), biométrie (`androidx.biometric`) | `AndroidManifest.xml`, `AndroidCertificatePinning.kt` (voir 0.3) |
| **Push** | ✅ Bout en bout prévu : FCM (`MyFirebaseMessagingService`) → `POST /api/push/mobile/register` → backend `notification/fcm_sender.go` | `PushApi.kt` |
| **CI/CD** | ✅ `mobile-ci.yml` (vérification + APK + iOS + Appetize), `mobile-release.yml` (Release GitHub sur tag `v*`), `mobile-deploy.yml` (Stores via Fastlane, SECT-MOBILE-PROD-5) | 0.3 pour les manques |
| **Métadonnées Stores** | ✅ Textes fr-FR / en-US (Play : titre, descriptions, contact ; App Store : nom, sous-titre, mots-clés, notes de version) — URLs alignées sur `https://sect.ftci.fr` | `mobile/fastlane/metadata` |
| **Backend** | ✅ API mobile cohérente (36 endpoints couverts : auth JWT + refresh, épreuves, sessions/soumissions, exam-prep, messagerie + SSE, corrections, devoirs, résultats, stats, upload présigné, invitations) | `shared/.../network/api` |

### 0.2 Ce qui a cassé — et ce qui a été fait

La livraison du 19 décembre (`9cc58ff7..2882f491`, +25 903 lignes : « rebuild iOS/SwiftUI Phase 1-9 »,
couche offline-first SQLDelight, SECT-MOBILE-PROD-1..7) **n'a jamais été compilée** : génération
SQLDelight en échec (commentaires `//`, virgules traînantes) puis **2 501 erreurs Kotlin** sur ~70
fichiers (API inexistantes, fichiers manquants, erreurs de syntaxe). La CI mobile échouait sur chaque
push depuis cette date (7 runs) et la dernière Release datait du 29 septembre.

Décision appliquée (`9121948b`) : **restaurer `mobile/` au dernier état compilable de `main`
(`6a4bfea4`, 27 octobre, CI verte, invariant jusqu'à la livraison)** et archiver la livraison sur
la branche **`archive/mobile-offline-first-2026-12`** (avec le correctif SQLDelight) pour une
réintégration INCREMENTALE, feature par feature, compilée à chaque étape. Fastlane + métadonnées
Stores ont été conservés.

### 0.3 Points bloquants ou à risque constatés

| # | Point | Impact | Référence |
|---|---|---|---|
| B1 | **Runner macOS 14 retiré** : le job iOS était annulé à l'instant même (« configuration 'macos-14-arm64-us-default' is not supported ») | Aucun build iOS en CI | ✅ corrigé (`macos-15`) — CI mobile verte 5 jobs le 28 déc. (run 52218980710, 52250508259) |
| B2 | **Secrets Apple absents** (`APPLE_CERT_B64`, `APPLE_CERT_PASSWORD`, `APPLE_PROVISION_PROFILE_B64`, `APPLE_PROVISION_UUID`), `DEVELOPMENT_TEAM` vide dans le projet Xcode, `teamID` vide dans `ExportOptions.plist` | Aucun .ipa signé, aucun TestFlight | §3.2 |
| B3 | **Compte Google Play : clé API absente** (`PLAY_STORE_JSON_KEY_BASE64`) | Aucun téléversement Play (pistes fermées/production) | §3.2 |
| B4 | **Certificate pinning = placeholder inactif** (Android et iOS, fail-open) | Le durcissement annoncé (SECT-MOBILE-PROD-4) n'existe pas en pratique | ✅ résolu par la restauration (les placeholders faisaient partie de la livraison cassée, retirés du code) — pinnage réels : à NE PAS activer tant que la distribution est directe (pas de mise à jour auto en cas de rotation Let's Encrypt) ; empreintes documentées §1.3 pour l'ère des Stores |
| B5 | **Page de politique de confidentialité absente du site web** | Exigée par les stores ET par la distribution directe | ✅ créées : `/privacy` (complète, RGPD + loi ivoirienne 2013-450) et `/cgu` — à déployer sur Vercel |
| B6 | **Suppression de compte** : parcours in-app + endpoint self-service | Livré (SECT-ACCOUNT-SELF-DELETE-1) : DELETE /api/users/me (mot de passe vérifié, corbeille RGPD 90 j, révocation sessions) + section Profil + /privacy §7 à jour | ✅ |
| B7 | **`network_security_config` unique** : l'autorisation cleartext « debug » aussi dans la config RELEASE | Faible mais inutile en prod | ✅ corrigé (overlay `src/debug`, release = HTTPS strict) |
| B8 | **Permissions déclarées non justifiées par le manifeste** : `SCHEDULE_EXACT_ALARM`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` sans `<service android:foregroundServiceType>` | Avertissement/Politique Play ; à retirer ou justifier | §3.3 |
| B9 | **Collecte Firebase activée par défaut** (`firebase_analytics_collection_enabled=true`, auto-init FCM) | Consentement RGPD/Côte d'Ivoire requis avant initialisation (audience UE) | §3.3 |
| B10 | **Versions de plugins incohérentes** : `plugin.serialization` 2.3.21 | Dette technique | ✅ aligné 2.4.21 (AGP 9 / compileSdk 37 : resté à planifier) |
| B11 | **Perte fonctionnelle de la livraison du 19 déc.** : paiement Wave, upload R2 + photo d'identité, écrans Exam-Prep consolidés, tests UI, captures d'écran Fastlane (PROD-2/3/6) | Parité mobile/web incomplète | §2 |

---

## 1. Phase 0 — Stabiliser la base (1 semaine)

Objectif : une base Android verte, reproductible et durcie, servant de socle à la réintégration.

1.1 **CI mobile verte Android** — ✅ fait (run 52216955813).
1.2 **CI iOS rétablie** — `macos-15` ; à valider par un run (le job doit compiler `Shared.framework`
    simulateur + app SwiftUI comme le 27 oct.).
1.3 **Durcissement Android** :
   - `network_security_config` : config cleartext localhost déplacée dans `src/debug/res/xml` uniquement.
   - **Certificate pinning** [DÉCISION] : empreintes calculées le 28 déc. pour `api.sect.ftci.fr`
     (chaîne Let's Encrypt « YE1 ») :
     - intermédiaire `sha256/brzvtCELCIZUo4sD/qPX0ccRtPsd3DY6RfmxpOU9oB4=` (valide jusqu'en sept. 2028),
     - racine `sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=` (2032),
     - feuille `sha256/kH0zActPDpJhLfpoS/Js9yAp9UdkDevKt7BvIM0rJCs=` (expire le 9 mars 2027 — **à ne PAS pincer seule**).
     Recommandation : pincer **intermédiaire + racine** (survit au renouvellement de 90 jours de la
     feuille), en release uniquement, avec code de secours ; ne pincer que si l'exploitant accepte
     qu'une rotation d'autorité impose une mise à jour de l'app. À défaut : retirer le code
     placeholder pour ne pas laisser croire à une protection.
   - iOS : le pinning réel doit se faire au niveau `NSURLSession` (`URLSessionDelegate`), pas
     seulement dans le client Ktor — ou être abandonné.
1.4 **Alignement des versions** : `plugin.serialization` → 2.4.21 ; planifier la migration
    AGP 9 + compileSdk 37 pour revenir à navigation-compose 2.10 ; retirer le forçage okhttp 5.4.0.
1.5 **Règle de fusion mobile** : aucune livraison sur `main` sans CI mobile verte ; pas de
    « livraison générée sans compilation » (la cause de la panne de décembre). Les PR Dependabot
    mobile restent en « vérification » (APK debug) tant que non mergées.

## 2. Phase 1 — Parité fonctionnelle avec le web (2-3 semaines)

Réintégrer depuis `archive/mobile-offline-first-2026-12` **feature par feature**, en compilant à
chaque étape, dans l'ordre de priorité suivant :

| Priorité | Fonctionnalité | État actuel (app restaurée) | Source archivée |
|---|---|---|---|
| P0 | **Abonnement / paiement** (Wave, GeniusPay, factures) | Livré (SECT-MOBILE-PARITY-P0-1) : 402 PAYMENT_REQUIRED typé au login → PaiementScreen (téléphone Wave, navigateur, polling 5 s/10 min, downgrade/renew) | ✅ |
| P0 | **Upload R2 + photo d'identité** (presigné → PUT) | Livré (SECT-MOBILE-PARITY-P0-2) : photo pre-exam (caméra+FileProvider, base64) + documents de cours (multipart) — R2 côté serveur (l'« upload presigné » de l'archive reposait sur un endpoint inexistant) | ✅ |
| P1 | **Exam-Prep consolidé** (flashcards, répétition espacée, Q&A, podcasts TTS) | Déjà couvert par le restore (hub consolidé + 11 écrans + 28 endpoints) ; deltas SECT-MOBILE-PARITY-P1 : pull-to-refresh + sélecteur audio | ✅ |
| P1 | **Messagerie temps réel** (SSE + WebSocket, frappe, présence) | Présent (conversations, messages, stream) | `presentation/messagerie` (215 erreurs : à réécrire, pas à réparer) |
| P2 | **Mode hors-ligne** (cache SQLDelight + file de synchronisation) | Cache simple (User/Epreuve/Session/Message) | `OfflineSchema.sq` (corrigé) + `OfflineQueueService` — reprendre la ligne, pas le code |
| P2 | **Design system partagé** (tokens couleur/typographie) | Design système côté app Android | `designsystem/tokens` (528 erreurs : non compilable, à réécrire) |
| P3 | **Tests UI + captures d'écran Fastlane** | 76 tests unitaires | PROD-4 (PassationScreenTest, PaiementWaveScreenTest), PROD-6 (screenshot tests) |

Critère de sortie : matrice de parité web/mobile validée (fonctionnalité par fonctionnalité,
avec tests d'API réels contre `api.sect.ftci.fr`), et un **smoke test sur appareil réel** de chaque
parcours critique (login + refresh JWT, passation d'examen + proctoring, correction, paiement,
messagerie, notification push).

## 3. Phase 2 — Conformité Stores, légal et sécurité (en parallèle, 1-2 semaines)

3.1 **Comptes** [DÉCISION exploitant] : compte Google Play Console (25 $ US, unique) et Apple
    Developer Program (99 $/an) au nom de l'entité (FTCI). Type de compte « organisation »
    recommandé (identité vérifiée) — les comptes personnels ont des délais de validation plus longs.
3.2 **Signature** :
   - Android : keystore de production existant (secrets `ANDROID_KEYSTORE_*` dans GitHub) —
     [DÉCISION] : s'inscrire à **Play App Signing** (Google garde la clé de signature, le keystore
     devient clé de téléversement) **et** conserver une sauvegarde hors-ligne du keystore actuel.
   - iOS : certificat « Apple Distribution » + profil de provisioning App Store → secrets GitHub
     `APPLE_CERT_B64`, `APPLE_CERT_PASSWORD`, `APPLE_PROVISION_PROFILE_B64`, `APPLE_PROVISION_UUID` ;
     renseigner `DEVELOPMENT_TEAM` dans le projet Xcode et `teamID` dans `ExportOptions.plist`.
3.3 **Obligations Stores** :
   - Créer les pages `https://sect.ftci.fr/privacy` (politique de confidentialité) et CGU, avec
     mention des données collectées (compte, copies, photo d'identité, appareil pour push) —
     **B5**. Les métadonnées Stores y pointent déjà.
   - ~~**Suppression de compte in-app** + URL de demande publique (**B6**)~~ — Livré
     (SECT-ACCOUNT-SELF-DELETE-1 : DELETE /api/users/me + Profil in-app). Point de terminaison
     backend à ajouter (anonymisation RGPR : copies conservées, données personnelles purgées).
   - Play : **Data safety** (données chiffrées en transit, pas de partage, suppression sur
     demande), **classifications du contenu (IARC)**, déclaration cible API 36, autorisations
     (**B8** : retirer `SCHEDULE_EXACT_ALARM`/`FOREGROUND_SERVICE_DATA_SYNC` ou justifier par un
     service réel), déclaration « Annonces » non applicable, section « Application pour enfants »
     non concernée ; compte Testeur fermé (≥ 12 testeurs pour 14 jours en 2026).
   - App Store : **App Privacy** (données non liées à l'identité + photo), **exigence de suppression
     de compte**, `UIBackgroundModes` justifiés (push only : retirer `fetch` si inutilisé),
     déploiement minimal cohérent (Info.plist 16.0 vs projet 17.0 → 17.0), Export compliance
     (HTTPS uniquement → exempt), pas de connexion sociale (pas d'obligation Sign in with Apple).
   - Consentement analytics (**B9**) : bannière de consentement avant activation de Firebase
     Analytics, ou désactivation de la collecte par défaut (`firebase_analytics_collection_enabled=false`).
3.4 **Sécurité de l'app** : revoir `allowBackup=false` ✓, `usesCleartextTraffic=false` ✓, journalisation
    Ktor (pas de tokens en clair en release — vérifier `HttpClient.kt`), `Logging` interceptor
    désactivé en release, secret Firebase public par nature (OK), durcissement R8 ✓.

3.5 **Surveillance** : ajouter **Firebase Crashlytics** (absent des dépendances), suivi des
    erreurs API côté backend (`/api/push/mobile/register`), métriques d'usage minimales.

## 4. Phase 3 — Distribution progressive

| Étape | Android | iOS |
|---|---|---|
| Build de test | ✅ `mobile-v1.0.0-rc1` (pré-release GitHub, APK signé) | ❌ bloqué (B1/B2) |
| Test fermé | Play Console — piste « Tests internes » puis « fermés » (testeurs), via `mobile-deploy.yml` (Fastlane `deploy_internal`) | TestFlight (testeurs internes puis externes), `deploy_testflight` |
| Déploiement progressif | Diffusion par paliers (5 % → 20 % → 50 % → 100 %) avec arrêt possible | Publication manuelle après revue (7 j) |
| Production | `deploy_production` | `deploy_appstore` |
| Mise à jour continue | Tags `v*` → `mobile-release.yml` (Release GitHub + binaires) puis `mobile-deploy.yml` | idem |

**Note** : `mobile-deploy.yml` déclenche aussi sur tags `v*` — s'assurer que les secrets Stores
sont posés AVANT le premier tag, sinon le workflow échoue proprement (aucun téléversement).

### 3.6 Réaménagement « distribution directe » SANS Stores (28 déc. 2026, opérationnel)

L'exploitant n'a pas de comptes Play Console / Apple Developer pour l'instant : la
distribution passe par **la web app elle-même**, entièrement construite
(SECT-MOBILE-RESTORE-2, commit `b8208304`) :

- **Page publique `/download`** : APK Android signé (version + URL rafraîchies depuis
  `GET https://api.sect.ftci.fr/api/app/android` — même source de vérité que l'app),
  installation en 3 étapes, permissions honnêtes, statut iOS explicite (distribution
  impossible sans compte Apple ; le web reste utilisable sur iPhone), section mises à jour.
- **Endpoint backend `GET /api/app/android`** (public, statique, aucune DB) : versionCode,
  versionName, apkUrl — défauts dans le code (source de vérité du repo), surchargeables par
  env (`APP_ANDROID_VERSION_CODE/_NAME/_APK_URL/_NOTES_URL`). **À chaque release mobile :
  bump des 3 défauts + commit + push** (le déploiement OCI suit automatiquement).
- **Update-check in-app** : au démarrage, l'app compare son versionCode à celui du backend
  et affiche une bannière « Nouvelle version — Télécharger » (ouvre l'URL du binaire).
  La page de téléchargement et l'app partagent la même URL.
- **Maillages web** : footer du landing (« Télécharger l'application ») + lien sous le
  formulaire de login + pages légales `/privacy` et `/cgu` (publiques).
- **iOS en attente** : sans compte Apple Developer, aucune distribution possible (ni App
  Store ni TestFlight ni .ipa installable) — la CI continue de compiler le .app simulateur
  (artefact) pour garder la plateforme prête.

**Reste à faire côté exploitation pour cette voie** :
1. Déployer le frontend sur Vercel (déploiement manuel depuis le dashboard — les pages
   /download, /privacy, /cgu n'existent qu'après ce déploiement).
2. Tester l'APK sur un vrai téléphone Android (login, passation, notification).
3. À chaque release : bump backend des défauts + release GitHub `mobile-vX` + APK.

**Quand les comptes Stores seront ouverts** : reprendre §3.1-3.3 (comptes, signature,
fiches) ; la mécanique directe reste utile pour les tests internes.

## 5. Phase 4 — Exploitation et passage à l'échelle

- **Cadence** : une version toutes les 4-6 semaines, numérotation `versionCode`/`versionName`
  monotone (bump obligatoire pour Play), changelog Fastlane à chaque tag.
- **Matériel** : minSdk 26 (Android 8, ~2 % du parc restant) — envisager 28 pour réduire les
  adaptations ; iOS 17+ ; test sur un appareil bas de gamme (2-3 Go RAM) pour la passation
  d'examen.
- **Dépendances** : Dependabot activé (PR de bump) — merger par lots hebdomadaires, jamais à
  l'aveugle ; veille des images runners GitHub (macos-14 → macos-15 → futur macos-16).
- **Secours** : un arrêt de la diffusion Play (halting) et un rollback de version Play sont
  possibles ; prévoir une procédure « hotfix sous 24 h » (branche release + tag).
- **Support** : adresse de support (déjà dans les métadonnées), FAQ, statut (Discord).

## 6. Décisions à prendre par l'exploitant

1. **Comptes Stores** (Play Console, Apple Developer Program) et entité juridique titulaire.
2. **Play App Signing** ou keystore manuel + sauvegarde hors-ligne du keystore.
3. **Certificate pinning** : pincer intermédiaire + racine (recommandé) ou retirer le placeholder.
4. **Périmètre v1.0** : paiements + upload photo d'identité + exam-prep en P0/P1 ; le mode
   hors-ligne complet (cache + file de synchronisation) est-il exigé pour v1.0 ou différé ?
5. **Analytics** : activer Firebase Analytics avec consentement, ou rester sans analytics.
6. **minSdk** : conserver 26 ou passer à 28.

## 7. Définition de « terminé » pour la v1.0

- [ ] CI mobile verte Android + iOS (`macos-15`) sur `main` et sur tag `v1.0.0`.
- [ ] Smoke tests sur appareils réels (Android 8/13/15, iPhone iOS 17+) : login, examen, paiement,
      push, hors-ligne partielle.
- [ ] Pages `privacy` + CGU en ligne, suppression de compte in-app, formulaires Data safety /
      App Privacy remplis, classifications IARC.
- [ ] Secrets Stores posés ; premier déploiement en piste fermée (Play) et TestFlight (iOS).
- [ ] Crashlytics + monitoring push actifs ; runbook mobile (build, signature, rollback).
- [ ] Feuille de route de parité validée et archive `mobile-offline-first-2026-12` reprise ou clôturée.
