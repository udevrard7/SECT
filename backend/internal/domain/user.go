// Package domain — entités et ports liés aux utilisateurs.
package domain

import (
	"context"
	"time"
)

// Role représente les rôles utilisateur de la plateforme SECT.
type Role string

const (
	RoleAdmin       Role = "ADMIN"
	RoleResponsable Role = "RESPONSABLE"
	RoleEnseignant  Role = "ENSEIGNANT"
	RoleEtudiant    Role = "ETUDIANT"
)

// NiveauEtude représente les niveaux académiques.
type NiveauEtude string

const (
	NiveauL1       NiveauEtude = "L1"
	NiveauL2       NiveauEtude = "L2"
	NiveauL3       NiveauEtude = "L3"
	NiveauM1       NiveauEtude = "M1"
	NiveauM2       NiveauEtude = "M2"
	NiveauDoctorat NiveauEtude = "DOCTORAT"
)

// Note : ValidNiveaux est défini dans academique.go (déjà existant). U11 l'utilise
// pour valider input.Niveau côté usecase avant l'INSERT.

// User est l'entité utilisateur centrale.
type User struct {
	ID                string     `json:"id"`
	Email             string     `json:"email"`
	Name              string     `json:"name"`
	Role              Role       `json:"role"`
	EtablissementID   *string    `json:"etablissementId,omitempty"`
	FiliereID         *string    `json:"filiereId,omitempty"`
	Image             *string    `json:"image,omitempty"`
	Actif             bool       `json:"actif"`
	MustChangePwd     bool       `json:"mustChangePwd"`
	Matricule         *string    `json:"matricule,omitempty"`
	Niveau            *string    `json:"niveau,omitempty"`
	DerniereConnexion *time.Time `json:"derniereConnexion,omitempty"`
	CreatedAt         time.Time  `json:"createdAt"`
	UpdatedAt         time.Time  `json:"updatedAt"`
	// SECT-USER-CLEANUP-INFRA-1 : soft-delete timestamp. NULL = user actif.
	// Non-NULL = user soft-deleted par l'ADMIN, en attente de hard-delete par
	// le CleanupWorker après 90 jours (corbeille RGPD). La policy User_select
	// filtre `deletedAt IS NULL` → un user soft-deleted est invisible des
	// listes nominatives (sauf via ListOrphanUsers pour l'ADMIN).
	DeletedAt *time.Time `json:"deletedAt,omitempty"`
	// Relations (peuvent être nil)
	Etablissement *EtablissementRef `json:"etablissement,omitempty"`
	Filiere       *FiliereRef       `json:"filiere,omitempty"`
}

// EtablissementRef est une référence légère à un établissement (pour les réponses API).
// SECT-B2C-SELF-SERVICE : Type exposé pour que le frontend puisse conditionner
// l'affichage du menu de gestion (filieres/UE/etudiants) aux profs B2C (PERSONNEL).
//
// SECT-STUDENT-SIGNUP-MATRICULE-1 : ajout des 3 champs matricule (regex/format/
// example) peuplés par FindByToken pour permettre au frontend d'afficher un
// placeholder + helper + validation côté étudiant lors du signup B2B.
type EtablissementRef struct {
	ID               string  `json:"id"`
	Nom              string  `json:"nom"`
	Type             string  `json:"type,omitempty"`             // "PERSONNEL" pour B2C, sinon type étab B2B
	MatriculeRegex   *string `json:"matriculeRegex,omitempty"`   // B2B — regex de validation du matricule
	MatriculeFormat  *string `json:"matriculeFormat,omitempty"`  // B2B — format humain (ex: "ABC-123-XY")
	MatriculeExample *string `json:"matriculeExample,omitempty"` // B2B — exemple valide (placeholder)
}

// FiliereRef est une référence légère à une filière.
type FiliereRef struct {
	ID   string `json:"id"`
	Nom  string `json:"nom"`
	Code string `json:"code"`
}

// UserListParams contient les paramètres de filtrage/pagination pour lister les users.
type UserListParams struct {
	Search          string // recherche insensible sur name + email
	Role            string // filtre par rôle
	Actif           *bool  // filtre par statut actif
	EtablissementID string // filtre par établissement
	FiliereID       string // filtre par filière
	Niveau          string // ETUDIANTS-FIX-E5 : filtre par niveau (L1/L2/L3/M1/M2/DOCTORAT)
	// SECT-USER-CLEANUP-INFRA-1 : filtre orphelins (users sans établissement).
	// Quand true, la clause WHERE filtre (etablissementId IS NULL OR
	// etablissementId = ''). Utilisé par l'onglet "Orphelins" côté admin.
	Orphans bool
	Page    int // 1-based
	Limit   int // default 20
}

// UserListResult est le résultat paginé d'une liste d'utilisateurs.
type UserListResult struct {
	Users []*User `json:"users"`
	Total int     `json:"total"`
	Page  int     `json:"page"`
	Limit int     `json:"limit"`
}

// CreateUserInput contient les données pour créer un utilisateur.
type CreateUserInput struct {
	Name            string  `json:"name"`
	Email           string  `json:"email"`
	Password        string  `json:"password"`
	Role            Role    `json:"role"`
	EtablissementID *string `json:"etablissementId,omitempty"`
	FiliereID       *string `json:"filiereId,omitempty"`
	Actif           *bool   `json:"actif,omitempty"`
	Matricule       *string `json:"matricule,omitempty"`
	Niveau          *string `json:"niveau,omitempty"`
	MustChangePwd   *bool   `json:"mustChangePwd,omitempty"` // ETUDIANTS-FIX-E3
}

// UpdateUserInput contient les champs optionnels pour mettre à jour un utilisateur.
type UpdateUserInput struct {
	Name            *string `json:"name,omitempty"`
	Email           *string `json:"email,omitempty"`
	Role            *Role   `json:"role,omitempty"`
	EtablissementID *string `json:"etablissementId,omitempty"`
	FiliereID       *string `json:"filiereId,omitempty"`
	Actif           *bool   `json:"actif,omitempty"`
	Password        *string `json:"password,omitempty"`
	Matricule       *string `json:"matricule,omitempty"`
	Niveau          *string `json:"niveau,omitempty"`
}

// UserRepository définit l'interface pour accéder aux utilisateurs.
type UserRepository interface {
	// FindByID récupère un utilisateur par son ID (RLS actif).
	FindByID(ctx context.Context, id string) (*User, error)

	// FindByEmail récupère un utilisateur par son email (pour l'auth).
	FindByEmail(ctx context.Context, email string) (*User, error)

	// List liste les utilisateurs selon les params (RLS filtre par établissement).
	List(ctx context.Context, params UserListParams) (*UserListResult, error)

	// Create crée un nouvel utilisateur.
	Create(ctx context.Context, input CreateUserInput, passwordHash string) (*User, error)

	// Update met à jour un utilisateur (partial update).
	Update(ctx context.Context, id string, input UpdateUserInput, passwordHash *string) (*User, error)

	// Delete supprime un utilisateur (hard delete avec cascade manuel).
	Delete(ctx context.Context, id string) error

	// CountByEtablissement compte les utilisateurs d'un établissement.
	CountByEtablissement(ctx context.Context, etablissementID string) (int, error)

	// SECT-USER-CLEANUP-INFRA-1 : soft-delete un user (actif=false,
	// deletedAt=NOW(), updatedAt=NOW()). RLS via claims (admin only — la
	// policy User_update exige deletedAt IS NULL, donc un user déjà
	// soft-deleted ne peut pas l'être deux fois). Retourne NotFoundError si
	// user introuvable ou déjà soft-deleted.
	SoftDeleteUser(ctx context.Context, userID string) error

	// SECT-ACCOUNT-SELF-DELETE-1 : soft-delete un user PAR LUI-MÊME
	// (self-service RGPD, corbeille 90 jours). Contrairement à
	// SoftDeleteUser, l'UPDATE passe en SystemClaims : la policy
	// User_update exige is_admin() et bloquerait l'auto-suppression.
	// La légitimité est établie en amont par DeleteOwnAccount (mot de
	// passe vérifié) — le userID provient du JWT, jamais du body.
	// Idempotence via deletedAt IS NULL (NotFoundError si déjà corbeille).
	SoftDeleteSelf(ctx context.Context, userID string) error

	// SECT-USER-CLEANUP-INFRA-1 : hard-delete en masse les users soft-deleted
	// plus anciens que olderThanDays jours. Bypass RLS via SystemClaims (le
	// worker tourne en tant que system). Retourne le nombre de lignes
	// supprimées. Effectue le cascade manuel sur les tables enfants
	// (FK RESTRICT : Epreuve, SessionPassation, Devoir, Invitation, Soumission,
	// SessionSpeciale, Certificat.emetteParId, Alerte, Filiere.responsableId).
	HardDeleteOrphanUsers(ctx context.Context, olderThanDays int) (int, error)

	// SECT-USER-CLEANUP-INFRA-1 : liste les users orphelins (actif=false AND
	// (etablissementId IS NULL OR etablissementId='') AND deletedAt IS NULL).
	// Pour l'onglet "Orphelins" côté admin. RLS : admin only (la policy
	// User_select permet is_admin() de voir tous les users non soft-deleted).
	ListOrphanUsers(ctx context.Context) ([]*User, error)
}

// UserDependencyCounter est une interface optionnelle implémentée par le repo
// pour compter les dépendances d'un user avant suppression (ETUDIANTS-FIX-E4
// + ENSEIGNANTS-FIX-EN3). Le usecase fait un type assertion : si le repo
// implémente cette interface, on compte les deps ; sinon on retourne des 0.
// EN3 : étendu pour inclure les deps enseignant (épreuves, devoirs,
// affectations, enseignantFilieres).
type UserDependencyCounter interface {
	CountDependencies(ctx context.Context, userID string) (sessions, reponses, soumissions, epreuves, devoirs, affectations, enseignantFilieres int, err error)
}

// Permission helpers

// CreatableRoles définit la matrice de permissions : qui peut créer quel rôle.
// SECT-B2C-SELF-SERVICE : ENSEIGNANT peut créer ETUDIANT (pour le B2C self-service).
// Defense-in-depth : le middleware RequireRoleOrPersonalEtab + la RLS User_insert
// limitent ce droit aux ENSEIGNANTS dans un étab PERSONNEL (B2C).
var CreatableRoles = map[Role][]Role{
	RoleAdmin:       {RoleResponsable},
	RoleResponsable: {RoleEnseignant, RoleEtudiant},
	RoleEnseignant:  {RoleEtudiant}, // B2C self-service (middleware + RLS filtrent)
	RoleEtudiant:    {},
}

// CanCreate vérifie si un créateur peut créer un utilisateur du rôle donné.
func CanCreate(creatorRole Role, targetRole Role) bool {
	allowed, ok := CreatableRoles[creatorRole]
	if !ok {
		return false
	}
	for _, r := range allowed {
		if r == targetRole {
			return true
		}
	}
	return false
}

// Error types du domaine
type NotFoundError struct {
	Entity string
	ID     string
}

func (e *NotFoundError) Error() string {
	return e.Entity + " not found: " + e.ID
}

type ConflictError struct {
	Message string
}

func (e *ConflictError) Error() string { return e.Message }

type ValidationError struct {
	Field   string
	Message string
}

func (e *ValidationError) Error() string {
	return e.Field + ": " + e.Message
}

type UnauthorizedError struct {
	Message string
}

func (e *UnauthorizedError) Error() string { return e.Message }

// TTSIndisponibleError — SECT-TTS-1 : la chaîne de synthèse vocale
// gratuite (Gemini → MeloTTS) est momentanément en échec (quota, réseau,
// cooldown). 503 Service Unavailable : le client sait que c'est
// transitoire et peut réessayer — ce n'est PAS une erreur de requête.
type TTSIndisponibleError struct {
	Message string
}

func (e *TTSIndisponibleError) Error() string { return e.Message }
