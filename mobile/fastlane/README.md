# SECT Mobile — Fastlane

Configuration pour le déploiement continu sur Google Play Store et App Store Connect.

## Prérequis

### Ruby + Bundler
```bash
# Installer Ruby (via rbenv ou rvm)
gem install bundler
```

### Installation des gems
```bash
cd mobile/fastlane
bundle install
```

## Secrets requis (variables d'environnement ou fichiers)

### Android — Google Play Console
| Variable | Description |
|----------|-------------|
| `PLAY_STORE_JSON_KEY_FILE` | Chemin vers le fichier JSON du compte de service Google Play |

Obtenir le JSON : Google Play Console → Configuration → Accès au compte API → Créer un compte de service → Accorder "Administrator" sur les versions.

### iOS — App Store Connect
| Variable | Description |
|----------|-------------|
| `APP_STORE_CONNECT_API_KEY_ID` | ID de la clé API App Store Connect |
| `APP_STORE_CONNECT_API_ISSUER_ID` | ID de l'émetteur (issuer) |
| `APP_STORE_CONNECT_API_KEY_FILE` | Chemin vers le fichier .p8 de la clé API |

Obtenir la clé : App Store Connect → Utilisateurs et accès → Clés → Créer une clé.

### Certificats iOS (pour build release)
| Variable | Description |
|----------|-------------|
| `APPLE_CERT_B64` | Certificat .p12 encodé en base64 |
| `APPLE_CERT_PASSWORD` | Mot de passe du certificat .p12 |
| `APPLE_PROVISION_PROFILE_B64` | Profil de provisioning encodé en base64 |
| `APPLE_PROVISION_UUID` | UUID du profil de provisioning |

### Android — Keystore release
| Variable | Description |
|----------|-------------|
| `ANDROID_KEYSTORE_B64` | Keystore .jks encodé en base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Mot de passe du keystore |
| `ANDROID_KEY_ALIAS` | Alias de la clé |
| `ANDROID_KEY_PASSWORD` | Mot de passe de la clé |

## Lanes disponibles

### Android
```bash
# Build APK debug
bundle exec fastlane android build_debug

# Build APK release signé
bundle exec fastlane android build_release

# Déployer sur le track interne (testeurs)
bundle exec fastlane android deploy_internal

# Déployer sur le track production
bundle exec fastlane android deploy_production

# Déployer sur le track beta
bundle exec fastlane android deploy_beta
```

### iOS
```bash
# Build pour simulateur
bundle exec fastlane ios build_simulator

# Build IPA release (device)
bundle exec fastlane ios build_release

# Déployer sur TestFlight
bundle exec fastlane ios deploy_testflight

# Déployer sur l'App Store
bundle exec fastlane ios deploy_appstore
```

### Cross-platform
```bash
# Déployer Android (interne) + iOS (TestFlight)
bundle exec fastlane deploy_all
```

## Workflow recommandé

1. **Développement** : `fastlane android build_debug` ou `fastlane ios build_simulator`
2. **Testeurs internes** : `fastlane android deploy_internal` + `fastlane ios deploy_testflight`
3. **Production** : `fastlane android deploy_production` + `fastlane ios deploy_appstore`

## Fichiers à ne PAS committer

- `play-store-service-account.json` (Google Play)
- `app-store-connect-api-key.p8` (App Store Connect)
- `sect-release.jks` (keystore Android)
- `keystore.properties` (Android signing)
- `sect.mobileprovision` (provisioning profile iOS)

Ajoutez-les à `.gitignore` :
```
fastlane/*.json
fastlane/*.p8
fastlane/*.jks
fastlane/*.properties
fastlane/*.mobileprovision
```
