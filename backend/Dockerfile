# ============================================================
# SECT API — Dockerfile multi-stage (Go 1.27)
# ============================================================
# Stage 1: Build (compile le binaire Go)
# Stage 2: Runtime (image minimale Alpine avec le binaire)
#
# SECT-OCI-HYBRID-1 : build MULTI-ARCH. La VM OCI Marseille est Ampere A1
# (ARM64) ; Render build en AMD64. Les ARG TARGETOS/TARGETARCH sont
# pré-remplis par BuildKit (docker buildx --platform linux/arm64) et
# retombent sur linux/amd64 en build simple — Render est inchangé.
# Build ARM64 : docker buildx build --platform linux/arm64 .
#
# SECT-OCI-DEPLOY-3 (fix exec format error) : le builder tourne sur la
# plateforme NATIVE du runner (--platform=$BUILDPLATFORM) et cross-compile
# via GOARCH=$TARGETARCH — pattern Go canonique : pas d'émulation QEMU sur le
# stage lourd (go mod download + go build). Avant ce fix, le binaire amd64 se
# retrouvait dans l'image arm64 (exec format error sur l'A1) — preuve ELF
# e_machine=0x3E dans l'image linux/arm64 sha256:5edb47f… du 09/10.
# ============================================================

# --- Stage 1: Build (cross-compile — NATIF sur le runner, zéro émulation) ---
FROM --platform=$BUILDPLATFORM golang:1.27-alpine AS builder

# Cible d'architecture : AUTO par BuildKit (multi-plateforme ET natif — Render
# amd64 sans changement). Voir le commentaire de fix ci-dessous.
# SECT-OCI-DEPLOY-3 (fix racine, cf log build #22) : les ARG automatiques de
# plateforme se déclarent SANS DÉFAUT — un défaut (ex. ARG TARGETARCH=amd64)
# ÉCRASE l'injection BuildKit en multi-arch et compile amd64 pour TOUTES les
# cibles (binaire x86-64 dans l'image linux/arm64 → exec format error sur l'A1).
# Sécurité builder legacy (pas buildx) : fallback shell dans le RUN ci-dessous.
ARG TARGETOS
ARG TARGETARCH
# BUILDPLATFORM (auto BuildKit) : plateforme du runner — le binaire Go est
# cross-compilé pour TARGETARCH, le compilateur reste natif.
WORKDIR /app

# Copier les fichiers de dépendances en premier (cache Docker)
COPY go.mod go.sum ./
RUN go mod download

# Copier le reste du code source
COPY . .

# Compiler le binaire statique (CGO_DISABLED pour Alpine)
# SECT-OCI-HYBRID-1 : GOARCH paramétré par TARGETARCH (arm64 sur OCI Ampere A1,
# amd64 par défaut — Render inchangé).
RUN CGO_ENABLED=0 GOOS=${TARGETOS:-linux} GOARCH=${TARGETARCH:-amd64} go build \
    -ldflags="-s -w" \
    -o /app/bin/sect-api \
    ./cmd/api

# --- Stage 2: Runtime ---
# SECT-AUDIT-2026-12 : alpine 3.20 → 3.22 (3.20 = EOL support communautaire
# depuis mai 2026 ; 3.22 reçoit encore les correctifs de sécurité des paquets
# ca-certificates/tzdata/qpdf/poppler-utils).
FROM alpine:3.22

# Installer ca-certificates (nécessaire pour HTTPS vers Neon/R2)
# SECT-BIBLIO-7 : qpdf — déchiffre les PDFs « sécurité standard Acrobat » à
# mot de passe utilisateur vide (ex. PDFWriter 4.x) que la lib Go pure ne
# sait pas lire (analyse IA bibliothèque : decryptPDF dans ouvrage.go).
# SECT-BIBLIO-12 : poppler-utils — pdftoppm rastérise la PAGE 1 du PDF
# en JPEG pour la couverture des cartes du catalogue (~600 px de large ;
# rasteriserCouverture dans ouvrage.go). Même pattern que qpdf : outil
# CLI du runtime Alpine, best-effort côté Go (absent = silence).
#
# SECT-TTS-4 : python3 + edge-tts RETIRÉS — la couche Edge Neural
# (SECT-TTS-2) est supprimée du code (internal/tts) après retour
# utilisateur réel : MP3 48 kbps « robotique », lecture littérale du
# texte (épellation), substitution silencieuse de la voix demandée,
# CLI non contractualisé (DRM reverse-engineered, crash constaté en
# production). L'image redevient pure Go : plus de runtime Python, la
# chaîne éprouvée Gemini → MeloTTS (SECT-TTS-1) sert toute la lecture.
RUN apk --no-cache add ca-certificates tzdata qpdf poppler-utils

# HARDENING (audit DevOps 2026-09) : utilisateur non-root + healthcheck
# intégré (l'image est utilisable telle quelle hors Render).
RUN addgroup -S sect && adduser -S -G sect -u 10001 sect

WORKDIR /app

# Copier le binaire depuis le stage de build
COPY --from=builder --chown=sect:sect /app/bin/sect-api /app/sect-api

USER sect

# Port exposé (Render utilise la variable PORT)
ENV PORT=8080
EXPOSE 8080

# Healthcheck local (Render a son propre healthCheckPath — les deux cohabitent)
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD wget -qO- http://localhost:${PORT:-8080}/health || exit 1

# Démarrer le serveur
CMD ["/app/sect-api"]
