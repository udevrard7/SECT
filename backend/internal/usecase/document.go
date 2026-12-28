// Package usecase — logique métier Documents + R2 storage.
package usecase

import (
	"context"
	"fmt"
	"io"
	"log/slog"
	"strings"

	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/udevrard7/sect/backend/internal/db"
	"github.com/udevrard7/sect/backend/internal/domain"
	"github.com/udevrard7/sect/backend/internal/jobs"
	"github.com/udevrard7/sect/backend/internal/storage"
	"github.com/udevrard7/sect/backend/internal/worker"
)

// extractionMaxSourceBytes — VIGILANCE 6 (rapport d'audit Phase 1,
// SECT-PERF-1) : plafond de la lecture R2 pour l'extraction de repli Go.
// Aligné sur la limite d'upload HTTP (50 Mo, document_handlers.go).
const extractionMaxSourceBytes = 50 << 20

// DocumentUseCase implémente les cas d'usage des documents.
type DocumentUseCase struct {
	docRepo domain.DocumentRepository
	storage domain.StorageClient
	// SECT-RUST-WORKER-2 : délégation de l'extraction au worker Rust.
	dbPool        *pgxpool.Pool
	useRustWorker bool
}

// NewDocumentUseCase crée un nouveau DocumentUseCase.
// dbPool/useRustWorker (SECT-RUST-WORKER-2, config.UseRustWorker) : true →
// l'extraction de texte part dans le worker Rust via la file "jobs"
// (ADR-0014 §5 — première candidature migrée après la similarité) ; false →
// le path Go synchrone d'origine est conservé intégralement (retour
// arrière immédiat).
func NewDocumentUseCase(docRepo domain.DocumentRepository, storageClient domain.StorageClient, dbPool *pgxpool.Pool, useRustWorker bool) *DocumentUseCase {
	return &DocumentUseCase{docRepo: docRepo, storage: storageClient, dbPool: dbPool, useRustWorker: useRustWorker}
}

// UploadResult est le résultat d'un upload.
type UploadResult struct {
	Document  *domain.Document `json:"document"`
	Message   string           `json:"message"`
	WordCount int              `json:"wordCount"`
}

// Upload traite l'upload d'un fichier vers R2 + création en DB.
//
// Flux :
//  1. Valider le type de fichier (PDF, DOCX, TXT, MD, etc.)
//  2. Valider la taille (max 50 MB)
//  3. Extraire le texte (SECT-DOC-IA-1 v2 : PDF via pdftotext, DOCX/PPTX
//     pur Go — avant : TXT/MD seulement, donc TOUT PDF uploadé restait
//     EN_ATTENTE sans analyse IA possible)
//  4. Uploader le fichier vers R2
//  5. Créer le document en DB avec cheminStockage = clé R2
//  6. Déclencher l'analyse IA en arrière-plan
func (uc *DocumentUseCase) Upload(ctx context.Context, claims db.SessionClaims, filename string, content []byte, uniteEnseignementID *string) (*UploadResult, error) {
	// SECT-RUST-WORKER-2 : mode délégué — l'extraction (pdftotext/qpdf/
	// OOXML, budget 45 s en synchrone dans la requête) part dans le
	// worker Rust : upload R2 + job 'document.extract', retour immédiat.
	// Rust chaîne 'document.analyze' pour le worker Go (l'IA reste Go).
	// Repli AUTOMATIQUE sur le path synchrone d'origine si la
	// présignature ou l'enqueue échouent (jamais de dépôt dégradé).
	if uc.useRustWorker {
		return uc.uploadDelegated(ctx, claims, filename, content, uniteEnseignementID)
	}

	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return nil, &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}

	// 1. Valider le type
	mimeType, supported := domain.IsSupportedFileType(filename)
	if !supported {
		return nil, &domain.ValidationError{Field: "file", Message: "format non supporté. Formats acceptés : PDF, DOCX, PPTX, DOC, PPT, TXT, MD"}
	}

	// 2. Valider la taille
	fileSize := len(content)
	if int64(fileSize) > domain.MaxFileSize {
		return nil, &domain.ValidationError{Field: "file", Message: "fichier trop volumineux. Taille maximale : 50 Mo"}
	}

	// 3. Extraire le texte AVANT l'upload R2 : si l'extraction échoue
	// (outil absent, PDF scanné), le document part quand même en stockage
	// — l'utilisateur peut relancer l'analyse plus tard via
	// POST /api/documents/{id}/analyze (re-extraction depuis R2).
	res := extractTextV2(ctx, filename, content)

	// 4. Upload vers R2
	objectKey := storage.GenerateObjectKey(claims.UserID, filename)
	if uc.storage != nil {
		_, err := uc.storage.Upload(ctx, domain.StorageObject{
			Key:           objectKey,
			Content:       content,
			ContentType:   mimeType,
			ContentLength: int64(fileSize),
		})
		if err != nil {
			return nil, fmt.Errorf("upload to R2: %w", err)
		}
	}

	// 5. Créer en DB
	var contenuTexte *string
	var statutAnalyse domain.StatutAnalyse
	var erreurAnalyse *string
	wordCount := 0

	if res.Extracted {
		contenuTexte = &res.Text
		wordCount = countWords(res.Text)
		statutAnalyse = domain.StatutAnalyseEnCours
	} else {
		// Pas de texte exploitable : le fichier est stocké, l'analyse reste
		// EN_ATTENTE avec la note d'extraction (actionnable : re-analyse
		// possible, cf. EnsureContenuTexte).
		statutAnalyse = domain.StatutAnalyseEnAttente
		errMsg := res.Note
		erreurAnalyse = &errMsg
	}

	sizeInt := fileSize
	doc, err := uc.docRepo.Create(ctx, domain.CreateDocumentInput{
		OwnerID:             claims.UserID,
		NomFichier:          filename,
		CheminStockage:      objectKey,
		TailleFichier:       &sizeInt,
		TypeMime:            &mimeType,
		StatutAnalyse:       statutAnalyse,
		ContenuTexte:        contenuTexte,
		ErreurAnalyse:       erreurAnalyse,
		UniteEnseignementID: uniteEnseignementID,
	})
	if err != nil {
		// Best-effort: supprimer le fichier de R2 si la DB échoue
		if uc.storage != nil {
			_ = uc.storage.Delete(ctx, objectKey)
		}
		return nil, fmt.Errorf("create document: %w", err)
	}

	message := "Document importé avec succès"
	switch {
	case res.Extracted:
		message = fmt.Sprintf("Document importé — texte extrait (%d mots), analyse IA en cours", wordCount)
	case erreurAnalyse != nil:
		message = "Document importé — analyse IA indisponible : " + res.Note
	}

	// DOC-ANALYZER-1 : déclencher l'analyse automatique en arrière-plan
	if res.Extracted && wordCount > 0 {
		select {
		case worker.DocumentAnalysisQueue <- worker.DocumentAnalysisJob{DocumentID: doc.ID}:
			// job envoyé
		default:
			// queue pleine, on ignore (le worker RecoverInterruptedAnalyses le traitera au prochain démarrage)
		}
	}

	return &UploadResult{
		Document:  doc,
		Message:   message,
		WordCount: wordCount,
	}, nil
}

// presignExtractionURL — SECT-RUST-WORKER-2 : URL présignée R2 (24 h) du
// fichier d'un document — ce que le worker Rust télécharge pour extraire.
const presignExtractionSeconds = 86400 // 24 h — large marge vs le poll nocturne

// uploadDelegated — SECT-RUST-WORKER-2 : upload en mode délégué Rust.
// Mêmes validations/rôles que l'upload d'origine (le fichier et le R2 sont
// inchangés — c'est l'EXTRACTION qui part en arrière-plan) :
//  1. Valider type + taille (identique) ;
//  2. Upload R2 (identique) ;
//  3. Créer le document statutAnalyse=EN_COURS (pipeline lancé,
//     contenuTexte encore NULL — c'est Rust qui l'écrira) ;
//  4. URL présignée 24 h + job 'document.extract' (le worker Rust
//     télécharge, extrait, met à jour le document, enfile le job chaîné
//     'document.analyze' consommé par le worker Go doc_analyzer) ;
//  5. TOUT échec de délégation (presign/enqueue) → repli AUTOMATIQUE sur
//     l'extraction Go synchrone d'origine (fallbackSyncAnalysis) — le
//     dépôt ne peut pas rester EN_COURS à vie.
func (uc *DocumentUseCase) uploadDelegated(ctx context.Context, claims db.SessionClaims, filename string, content []byte, uniteEnseignementID *string) (*UploadResult, error) {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return nil, &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}
	mimeType, supported := domain.IsSupportedFileType(filename)
	if !supported {
		return nil, &domain.ValidationError{Field: "file", Message: "format non supporté. Formats acceptés : PDF, DOCX, PPTX, DOC, PPT, TXT, MD"}
	}
	fileSize := len(content)
	if int64(fileSize) > domain.MaxFileSize {
		return nil, &domain.ValidationError{Field: "file", Message: "fichier trop volumineux. Taille maximale : 50 Mo"}
	}

	objectKey := storage.GenerateObjectKey(claims.UserID, filename)
	if uc.storage != nil {
		_, err := uc.storage.Upload(ctx, domain.StorageObject{
			Key:           objectKey,
			Content:       content,
			ContentType:   mimeType,
			ContentLength: int64(fileSize),
		})
		if err != nil {
			return nil, fmt.Errorf("upload to R2: %w", err)
		}
	}

	sizeInt := fileSize
	doc, err := uc.docRepo.Create(ctx, domain.CreateDocumentInput{
		OwnerID:             claims.UserID,
		NomFichier:          filename,
		CheminStockage:      objectKey,
		TailleFichier:       &sizeInt,
		TypeMime:            &mimeType,
		StatutAnalyse:       domain.StatutAnalyseEnCours, // pipeline lancé
		UniteEnseignementID: uniteEnseignementID,
	})
	if err != nil {
		if uc.storage != nil {
			_ = uc.storage.Delete(ctx, objectKey)
		}
		return nil, fmt.Errorf("create document: %w", err)
	}

	// Délégation : URL présignée + job 'document.extract'.
	inserted := false
	if uc.storage != nil && uc.dbPool != nil {
		if url, perr := uc.storage.PresignURL(ctx, objectKey, presignExtractionSeconds); perr == nil {
			inserted, perr = jobs.EnqueueDocumentExtract(ctx, uc.dbPool, doc.ID, url, filename, false)
			if perr != nil {
				slog.Warn("SECT-RUST-WORKER-2 : enqueue document.extract échoué — repli Go synchrone",
					"documentId", doc.ID, "error", perr)
			}
		} else {
			slog.Warn("SECT-RUST-WORKER-2 : presign échoué — repli Go synchrone",
				"documentId", doc.ID, "error", perr)
		}
	}
	if inserted {
		slog.Info("SECT-RUST-WORKER-2 : extraction déléguée au worker Rust",
			"documentId", doc.ID, "nomFichier", filename)
		return &UploadResult{
			Document:  doc,
			Message:   "Document importé — extraction de texte et analyse IA lancées en arrière-plan",
			WordCount: 0,
		}, nil
	}

	// Repli Go synchrone (parité v2 d'origine — jamais de dépôt dégradé).
	return uc.fallbackSyncAnalysis(ctx, doc, filename, content)
}

// fallbackSyncAnalysis — SECT-RUST-WORKER-2 : repli Go de l'extraction
// APRÈS création du document (la délégation Rust a échoué). Reproduit la
// fin de l'Upload d'origine : extractTextV2 + UpdateAnalysis (contenuTexte
// + EN_COURS, ou EN_ATTENTE + note) + job channel d'analyse.
func (uc *DocumentUseCase) fallbackSyncAnalysis(ctx context.Context, doc *domain.Document, filename string, content []byte) (*UploadResult, error) {
	res := extractTextV2(ctx, filename, content)

	var wordCount int
	var message string
	if res.Extracted {
		wordCount = countWords(res.Text)
		txt := res.Text
		enCours := domain.StatutAnalyseEnCours
		if uerr := uc.docRepo.UpdateAnalysis(ctx, doc.ID, domain.UpdateAnalysisInput{
			ContenuTexte:       &txt,
			StatutAnalyse:      &enCours,
			ClearErreurAnalyse: true,
		}); uerr != nil {
			slog.Error("fallbackSyncAnalysis: update contenuTexte échoué", "documentId", doc.ID, "error", uerr)
		}
		select {
		case worker.DocumentAnalysisQueue <- worker.DocumentAnalysisJob{DocumentID: doc.ID}:
		default:
		}
		message = fmt.Sprintf("Document importé — texte extrait (%d mots), analyse IA en cours", wordCount)
	} else {
		attente := domain.StatutAnalyseEnAttente
		note := res.Note
		if uerr := uc.docRepo.UpdateAnalysis(ctx, doc.ID, domain.UpdateAnalysisInput{
			StatutAnalyse: &attente,
			ErreurAnalyse: &note,
		}); uerr != nil {
			slog.Error("fallbackSyncAnalysis: update note échoué", "documentId", doc.ID, "error", uerr)
		}
		message = "Document importé — analyse IA indisponible : " + res.Note
	}

	if fresh, ferr := uc.docRepo.FindByID(ctx, doc.ID); ferr == nil {
		doc = fresh
	}
	return &UploadResult{Document: doc, Message: message, WordCount: wordCount}, nil
}

// RustWorkerEnabled — SECT-RUST-WORKER-2 : le mode délégué est-il actif ?
func (uc *DocumentUseCase) RustWorkerEnabled() bool { return uc.useRustWorker }

// DelegateRustExtraction — SECT-RUST-WORKER-2 : enfile 'document.extract'
// pour le worker Rust (re-extraction d'un document dont contenuTexte manque
// — bouton « Analyser »). Rust mettra à jour le document puis enfilera le
// job chaîné 'document.analyze' (force propagé). Retourne (inséré, erreur) ;
// (false, nil) = pas de mode délégué OU doublon dédoublonné (déjà en file).
func (uc *DocumentUseCase) DelegateRustExtraction(ctx context.Context, doc *domain.Document, force bool) (bool, error) {
	if !uc.useRustWorker || uc.storage == nil || uc.dbPool == nil || doc.CheminStockage == "" {
		return false, nil
	}
	url, err := uc.storage.PresignURL(ctx, doc.CheminStockage, presignExtractionSeconds)
	if err != nil {
		return false, fmt.Errorf("presign: %w", err)
	}
	return jobs.EnqueueDocumentExtract(ctx, uc.dbPool, doc.ID, url, doc.NomFichier, force)
}

// List liste les documents de l'utilisateur courant.
func (uc *DocumentUseCase) List(ctx context.Context, claims db.SessionClaims) ([]*domain.Document, error) {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return nil, &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}
	return uc.docRepo.ListByOwner(ctx, claims.UserID)
}

// ListChapters — SECT-BIBLIO-P2.5 : chapitres d'un support (découpage IA).
// Rôles ENS/RESP/ADMIN ; le scoping réel est fait par RLS (Chapter_select :
// l'enseignant voit les chapitres de SES supports ; l'étudiant passe par
// exam-prep). Un document d'autrui retourne simplement 0 chapitre (RLS,
// filtrage silencieux) — le PATCH question valide la cohérence côté
// usecase épreuve.
func (uc *DocumentUseCase) ListChapters(ctx context.Context, claims db.SessionClaims, documentID string) ([]*domain.Chapter, error) {
	role := domain.Role(claims.Role)
	if role != domain.RoleAdmin && role != domain.RoleResponsable && role != domain.RoleEnseignant {
		return nil, &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}
	return uc.docRepo.ListChapters(ctx, documentID)
}

// GetByID récupère un document par ID.
func (uc *DocumentUseCase) GetByID(ctx context.Context, claims db.SessionClaims, id string) (*domain.Document, error) {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return nil, &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}
	return uc.docRepo.FindByID(ctx, id)
}

// SoftDelete déplace un document vers la corbeille.
// CORBEILLE-FIX C5 : ne supprime plus le fichier R2 au soft-delete.
// Avant : uc.storage.Delete(ctx, doc.CheminStockage) était appelé immédiatement,
// ce qui cassait la restauration (le fichier R2 n'existait plus après restore).
// Maintenant : le fichier R2 est conservé jusqu'à la purge définitive
// (DELETE /api/corbeille/purge), qui supprime aussi l'objet R2.
func (uc *DocumentUseCase) SoftDelete(ctx context.Context, claims db.SessionClaims, id string) error {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}

	// Ownership check : FindByID utilise RLS → renvoie NotFound pour les rows non-owned.
	// (déjà présent avant CORBEILLE-FIX — conservé.)
	doc, err := uc.docRepo.FindByID(ctx, id)
	if err != nil {
		return err
	}
	_ = doc // doc récupéré pour ownership check ; R2 non supprimé ici (C5).

	// Soft delete en DB uniquement (le fichier R2 reste jusqu'à la purge).
	return uc.docRepo.SoftDelete(ctx, id)
}

// PurgeR2Object supprime un objet R2 par sa clé (best-effort).
// CORBEILLE-FIX C5 : appelé par corbeillePurge après le hard-delete DB.
// Le fichier R2 était conservé au soft-delete ; il est supprimé ici, à la purge
// définitive, de sorte que la restauration reste possible tant que l'item est
// seulement soft-supprimé.
func (uc *DocumentUseCase) PurgeR2Object(ctx context.Context, key string) error {
	if uc.storage == nil || key == "" {
		return nil
	}
	return uc.storage.Delete(ctx, key)
}

// GetDownloadURL génère une URL présignée pour télécharger un document.
func (uc *DocumentUseCase) GetDownloadURL(ctx context.Context, claims db.SessionClaims, id string, expiresIn int) (string, error) {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return "", &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}

	doc, err := uc.docRepo.FindByID(ctx, id)
	if err != nil {
		return "", err
	}

	if uc.storage == nil {
		return "", fmt.Errorf("storage client not configured")
	}

	return uc.storage.PresignURL(ctx, doc.CheminStockage, expiresIn)
}

// --- Text extraction helpers ---
// extractText/countWords v1 : la version enrichie (PDF/DOCX/PPTX) vit dans
// document_extraction.go (extractTextV2). countWords reste utilisé par Upload.

// countWords compte le nombre de mots dans un texte.
func countWords(text string) int {
	return len(strings.Fields(text))
}

// EnsureContenuTexte garantit qu'un document possède un contenuTexte.
// SECT-DOC-IA-1 : pour les documents déposés AVANT la v2 d'extraction
// (EN_ATTENTE à vie) ou dont l'extraction avait échoué au dépôt — on
// re-télécharge le fichier depuis R2 et on re-tente l'extraction avec la
// chaîne courante (pdftotext + OOXML). Le texte extrait est persisté
// (COALESCE : ne touche pas un contenu existant). Retourne le document
// rafraîchi — l'appelant vérifie ContenuTexte pour savoir si l'analyse
// est désormais possible.
func (uc *DocumentUseCase) EnsureContenuTexte(ctx context.Context, claims db.SessionClaims, id string) (*domain.Document, error) {
	doc, err := uc.docRepo.FindByID(ctx, id) // ownership via RLS
	if err != nil {
		return nil, err
	}
	if doc.ContenuTexte != nil && strings.TrimSpace(*doc.ContenuTexte) != "" {
		return doc, nil // déjà extrait
	}
	// SECT-RUST-WORKER-2 : mode délégué — PAS d'extraction synchrone ici
	// (le calcul part au worker Rust) ; l'appelant (analyzeDocument) enfile
	// 'document.extract' et la chaîne Rust→Go conclura. On rend le document
	// tel quel (contenuTexte nil).
	// SECT-RUST-WORKER-RESILIENCE-1 : chemin de repli OBLIGATOIRE pour
	// document.extract — si le disjoncteur est ouvert ou que la sonde voit
	// le worker en panne (jobs.CanDelegate), on tombe ci-dessous sur
	// l'extraction Go d'origine (l'utilisateur n'attend pas un worker mort).
	if uc.useRustWorker && jobs.CanDelegate(ctx) {
		return doc, nil
	}
	if uc.storage == nil || doc.CheminStockage == "" {
		return doc, nil // rien à tenter
	}
	// VIGILANCE 6 (rapport d'audit Phase 1, SECT-PERF-1) : lecture STREAM
	// bornée au lieu de Download (io.ReadAll interne non borné). Un seul
	// buffer en RAM, plafonné à la même limite que l'upload (50 Mo) — un
	// objet anormalement gros est rejeté explicitement au lieu d'épuiser
	// la mémoire du process API (cette voie ne sert plus qu'au repli Go,
	// flag USE_RUST_WORKER=false).
	body, _, _, err := uc.storage.DownloadStream(ctx, doc.CheminStockage)
	if err != nil {
		return doc, nil // R2 indisponible → best-effort, pas d'erreur bloquante
	}
	content, readErr := io.ReadAll(io.LimitReader(body, extractionMaxSourceBytes+1))
	_ = body.Close()
	if readErr != nil {
		return doc, nil // lecture interrompue → best-effort (inchangé)
	}
	if len(content) > extractionMaxSourceBytes {
		note := "fichier trop volumineux pour l'extraction (> 50 Mo) — dépôt conservé"
		_ = uc.docRepo.UpdateAnalysis(ctx, id, domain.UpdateAnalysisInput{
			ErreurAnalyse: &note,
		})
		doc.ErreurAnalyse = &note
		return doc, nil
	}
	res := extractTextV2(ctx, doc.NomFichier, content)
	if !res.Extracted {
		// On mémorise la raison (visible par l'enseignant) sans changer le statut.
		note := res.Note
		_ = uc.docRepo.UpdateAnalysis(ctx, id, domain.UpdateAnalysisInput{
			ErreurAnalyse: &note,
		})
		// Le doc retourné porte la note fraîche (le handler l'affiche
		// telle quelle si l'analyse reste impossible).
		doc.ErreurAnalyse = &note
		return doc, nil
	}
	txt := res.Text
	if err := uc.docRepo.UpdateAnalysis(ctx, id, domain.UpdateAnalysisInput{
		ContenuTexte: &txt,
	}); err != nil {
		return doc, err
	}
	doc.ContenuTexte = &txt
	return doc, nil
}

// UpdateAnalysis met à jour les champs d'analyse d'un document (P1-D3).
// SECT-DOC-IA-1 : passe-plat vers le repo (sémantique COALESCE — nil =
// inchangé, cf. domaine).
func (uc *DocumentUseCase) UpdateAnalysis(ctx context.Context, claims db.SessionClaims, id string, params domain.UpdateAnalysisInput) error {
	role := domain.Role(claims.Role)
	if role != domain.RoleEnseignant && role != domain.RoleAdmin {
		return &domain.UnauthorizedError{Message: "rôle non autorisé"}
	}
	// Vérifier ownership
	_, err := uc.docRepo.FindByID(ctx, id)
	if err != nil {
		return err
	}
	return uc.docRepo.UpdateAnalysis(ctx, id, params)
}
