package usecase

// Tests de DeleteOwnAccount (SECT-ACCOUNT-SELF-DELETE-1) — sans base réelle :
// fakes partiels par embedding d'interface (les méthodes non utilisées ne sont
// jamais appelées par le flux testé). Vérifie le contrat documenté :
//   - mot de passe bcrypt vérifié, userID issu du JWT (jamais du body) ;
//   - ADMIN/RESPONSABLE refusés AVANT toute écriture ;
//   - mot de passe faux → InvalidCredentials, AUCUNE écriture ;
//   - ordre : soft-delete → révocation refresh tokens → audit ;
//   - soft-delete refusé (corbeille/idempotence) → erreur remonte, aucune
//     révocation ni audit.

import (
	"context"
	"testing"

	"github.com/udevrard7/sect/backend/internal/db"
	"github.com/udevrard7/sect/backend/internal/domain"
	"golang.org/x/crypto/bcrypt"
)

// ── Fakes partiels (embedding : seules les méthodes utilisées sont implémentées) ──

type selfDeleteFakeUserRepo struct {
	domain.UserRepository // autres méthodes : jamais appelées par ce flux

	softDeletedIDs []string
	failSoftDelete error
}

func (f *selfDeleteFakeUserRepo) SoftDeleteSelf(ctx context.Context, userID string) error {
	if f.failSoftDelete != nil {
		return f.failSoftDelete
	}
	f.softDeletedIDs = append(f.softDeletedIDs, userID)
	return nil
}

type selfDeleteFakeAuthRepo struct {
	domain.AuthRepository

	user         *domain.AuthUser
	revokedUsers []string
	auditEntries []domain.AuditLogEntry
}

func (f *selfDeleteFakeAuthRepo) GetUserByID(ctx context.Context, id string) (*domain.AuthUser, error) {
	u := *f.user
	u.ID = id
	return &u, nil
}

func (f *selfDeleteFakeAuthRepo) RevokeAllUserRefreshTokens(ctx context.Context, userID string) error {
	f.revokedUsers = append(f.revokedUsers, userID)
	return nil
}

func (f *selfDeleteFakeAuthRepo) CreateAuditLog(ctx context.Context, e *domain.AuditLogEntry) error {
	f.auditEntries = append(f.auditEntries, *e)
	return nil
}

// ── Helpers ──

func selfDeleteSetup(password string) (*UserUseCase, *selfDeleteFakeUserRepo, *selfDeleteFakeAuthRepo) {
	hash, _ := bcrypt.GenerateFromPassword([]byte(password), bcrypt.MinCost)
	user := &domain.AuthUser{}
	user.Password = string(hash)
	user.Email = "etudiant@sect.ci"
	user.Actif = true

	fakeUser := &selfDeleteFakeUserRepo{}
	fakeAuth := &selfDeleteFakeAuthRepo{user: user}
	uc := NewUserUseCase(fakeUser, fakeAuth, nil, nil)
	return uc, fakeUser, fakeAuth
}

func etudiantClaims() db.SessionClaims {
	return db.SessionClaims{UserID: "user_1", Role: string(domain.RoleEtudiant)}
}

// ── Tests ──

func TestDeleteOwnAccountSuccesEtudiant(t *testing.T) {
	uc, fakeUser, fakeAuth := selfDeleteSetup("MotDePasse1!")

	result, err := uc.DeleteOwnAccount(context.Background(), etudiantClaims(), "MotDePasse1!", "10.0.0.9")
	if err != nil {
		t.Fatalf("suppression self-service refusée : %v", err)
	}

	if result.CorbeilleJours != 90 {
		t.Errorf("corbeille attendue de 90 jours, reçue %d", result.CorbeilleJours)
	}
	if len(fakeUser.softDeletedIDs) != 1 || fakeUser.softDeletedIDs[0] != "user_1" {
		t.Errorf("soft-delete attendu sur user_1 uniquement, reçus %v", fakeUser.softDeletedIDs)
	}
	if len(fakeAuth.revokedUsers) != 1 || fakeAuth.revokedUsers[0] != "user_1" {
		t.Errorf("refresh tokens de user_1 devaient être révoqués, reçus %v", fakeAuth.revokedUsers)
	}
	if len(fakeAuth.auditEntries) != 1 {
		t.Fatalf("exactement une entrée d'audit attendue, reçues %d", len(fakeAuth.auditEntries))
	}
	entry := fakeAuth.auditEntries[0]
	if entry.Action != domain.AuditActionUserSoftDeleted {
		t.Errorf("action d'audit attendue %s, reçue %s", domain.AuditActionUserSoftDeleted, entry.Action)
	}
	if entry.AdresseIP != "10.0.0.9" || entry.UserID == nil || *entry.UserID != "user_1" {
		t.Errorf("audit mal peuplé : %+v", entry)
	}
}

func TestDeleteOwnAccountMauvaisMotDePasseAucuneEcriture(t *testing.T) {
	uc, fakeUser, fakeAuth := selfDeleteSetup("MotDePasse1!")

	_, err := uc.DeleteOwnAccount(context.Background(), etudiantClaims(), "mauvais", "10.0.0.9")
	if _, ok := err.(*domain.InvalidCredentialsError); !ok {
		t.Fatalf("InvalidCredentialsError attendu, reçu %T (%v)", err, err)
	}
	if len(fakeUser.softDeletedIDs) != 0 {
		t.Errorf("AUCUN soft-delete ne doit survenir sur mot de passe faux, reçus %v", fakeUser.softDeletedIDs)
	}
	if len(fakeAuth.revokedUsers) != 0 {
		t.Errorf("AUCUNE révocation ne doit survenir sur mot de passe faux, reçues %v", fakeAuth.revokedUsers)
	}
	if len(fakeAuth.auditEntries) != 0 {
		t.Errorf("aucune entrée d'audit attendue, reçues %d", len(fakeAuth.auditEntries))
	}
}

func TestDeleteOwnAccountRefuseAdminEtResponsable(t *testing.T) {
	uc, fakeUser, fakeAuth := selfDeleteSetup("MotDePasse1!")

	for _, role := range []string{string(domain.RoleAdmin), string(domain.RoleResponsable)} {
		claims := db.SessionClaims{UserID: "admin_1", Role: role}
		_, err := uc.DeleteOwnAccount(context.Background(), claims, "MotDePasse1!", "10.0.0.9")
		if _, ok := err.(*domain.ValidationError); !ok {
			t.Fatalf("ValidationError attendue pour %s, reçue %T (%v)", role, err, err)
		}
	}
	if len(fakeUser.softDeletedIDs) != 0 || len(fakeAuth.revokedUsers) != 0 {
		t.Error("ADMIN/RESPONSABLE : aucune écriture ne doit survenir")
	}
}

func TestDeleteOwnAccountMotDePasseVideInvalide(t *testing.T) {
	uc, fakeUser, _ := selfDeleteSetup("MotDePasse1!")

	_, err := uc.DeleteOwnAccount(context.Background(), etudiantClaims(), "", "10.0.0.9")
	if _, ok := err.(*domain.ValidationError); !ok {
		t.Fatalf("ValidationError attendue, reçue %T (%v)", err, err)
	}
	if len(fakeUser.softDeletedIDs) != 0 {
		t.Error("mot de passe vide : aucune écriture ne doit survenir")
	}
}

func TestDeleteOwnAccountDejaCorbeillePropageNotFoundSansEffetDeBord(t *testing.T) {
	uc, fakeUser, fakeAuth := selfDeleteSetup("MotDePasse1!")
	fakeUser.failSoftDelete = &domain.NotFoundError{Entity: "User", ID: "user_1"}

	_, err := uc.DeleteOwnAccount(context.Background(), etudiantClaims(), "MotDePasse1!", "10.0.0.9")
	if _, ok := err.(*domain.NotFoundError); !ok {
		t.Fatalf("NotFoundError attendu (idempotence corbeille), reçu %T (%v)", err, err)
	}
	// Le soft-delete a échoué → ni révocation ni audit ne doivent survenir
	// (l'ordre documenté : soft-delete → révocation → audit).
	if len(fakeAuth.revokedUsers) != 0 {
		t.Errorf("aucune révocation attendue après échec du soft-delete, reçues %v", fakeAuth.revokedUsers)
	}
	if len(fakeAuth.auditEntries) != 0 {
		t.Errorf("aucun audit attendu après échec du soft-delete, reçues %d", len(fakeAuth.auditEntries))
	}
}
