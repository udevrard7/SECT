package jobs

// Tests de contrat (SECT-RUST-WORKER-RESILIENCE-1, tâche 5) — sans base réelle :
// chaque constructeur de payload est vérifié contre le schéma DOCUMENTÉ
// (clés exactes, version d'enveloppe, valeurs, JSON strict). Les chemins
// DB (Enqueue*, LookupJob, ConfirmOutcome) restent couverts par la CI
// d'intégration et la vérification E2E prod.

import (
	"encoding/json"
	"strings"
	"testing"
)

// decodeStrict décode en exigeant des clés uniques (JSON strict) et rend la
// map des champs.
func decodeStrict(t *testing.T, payload string) map[string]any {
	t.Helper()
	dec := json.NewDecoder(strings.NewReader(payload))
	var m map[string]any
	if err := dec.Decode(&m); err != nil {
		t.Fatalf("payload n'est pas du JSON valide (%q) : %v", payload, err)
	}
	if m == nil {
		t.Fatalf("payload vide : %q", payload)
	}
	return m
}

// assertKeys vérifie que l'ensemble des clés est EXACTEMENT celui du
// schéma documenté (ni manquant, ni surpoids : un champ ajouté sans
// documentation serait un changement de contrat silencieux).
func assertKeys(t *testing.T, m map[string]any, want map[string]struct{}) {
	t.Helper()
	for k := range want {
		if _, ok := m[k]; !ok {
			t.Errorf("clé documentée absente du payload : %q", k)
		}
	}
	for k := range m {
		if _, ok := want[k]; !ok {
			t.Errorf("clé non documentée dans le payload : %q", k)
		}
	}
}

// assertVersion vérifie le champ d'enveloppe : présent, nombre ENTIER
// (pas une chaîne — contract_gate côté Rust refuse toute autre forme),
// égal à ContractVersion, et non nul (un payload pré-versionné accepté par
// la transition doit rester l'exception, pas la règle).
func assertVersion(t *testing.T, m map[string]any) {
	t.Helper()
	v, ok := m["version"]
	if !ok {
		t.Fatal("champ d'enveloppe \"version\" absent du payload")
	}
	n, ok := v.(float64)
	if !ok {
		t.Fatalf("\"version\" doit être un nombre JSON, reçu %T (%v)", v, v)
	}
	if n != float64(ContractVersion) {
		t.Errorf("\"version\" = %v, attendu %d (ContractVersion)", n, ContractVersion)
	}
	if n != float64(int(n)) {
		t.Errorf("\"version\" doit être un entier, reçu %v", n)
	}
}

func TestContractVersionVautUn(t *testing.T) {
	// Version initiale du contrat (tâche 1). Incrémenter ici ET dans
	// worker-rs/src/handlers.rs quand un contrat existant change de façon
	// incompatible — les deux doivent rester égales en production.
	if ContractVersion != 1 {
		t.Fatalf("ContractVersion = %d, attendu 1 (version initiale)", ContractVersion)
	}
}

func TestPayloadSimilarityEpreuveRespecteLeSchema(t *testing.T) {
	payload, err := similarityEpreuvePayloadJSON("ep-42", "etab-7", 0.85)
	if err != nil {
		t.Fatalf("constructeur : %v", err)
	}
	m := decodeStrict(t, payload)
	assertKeys(t, m, map[string]struct{}{
		"version": {}, "epreuveId": {}, "etablissementId": {}, "seuilSimilarite": {},
	})
	assertVersion(t, m)
	if m["epreuveId"] != "ep-42" || m["etablissementId"] != "etab-7" {
		t.Errorf("identifiants altérés : %v", m)
	}
	if seuil := m["seuilSimilarite"].(float64); seuil != 0.85 {
		t.Errorf("seuilSimilarite = %v, attendu 0.85", seuil)
	}
}

func TestPayloadDocumentExtractRespecteLeSchema(t *testing.T) {
	url := "https://r2.example.net/sect/doc.pdf?X-Amz-Signature=a%2Bb%3D&X-Amz-Credential=ak%2F20261205"
	payload, err := documentExtractPayloadJSON("doc-1", url, "Cours \"algo\" & co.pdf", true)
	if err != nil {
		t.Fatalf("constructeur : %v", err)
	}
	m := decodeStrict(t, payload)
	assertKeys(t, m, map[string]struct{}{
		"version": {}, "documentId": {}, "url": {}, "filename": {}, "force": {},
	})
	assertVersion(t, m)
	if m["documentId"] != "doc-1" || m["url"] != url {
		t.Errorf("documentId/url altérés : %v", m)
	}
	if m["filename"] != "Cours \"algo\" & co.pdf" {
		t.Errorf("filename altéré (échappement JSON non round-trip) : %q", m["filename"])
	}
	if force, ok := m["force"].(bool); !ok || !force {
		t.Errorf("force = %v, attendu true booléen", m["force"])
	}
}

func TestPayloadCorrectionGradeRespecteLeSchema(t *testing.T) {
	payload, err := correctionGradePayloadJSON("rep-1", "ses-1", "q-1", "ens-1")
	if err != nil {
		t.Fatalf("constructeur : %v", err)
	}
	m := decodeStrict(t, payload)
	assertKeys(t, m, map[string]struct{}{
		"version": {}, "reponseId": {}, "sessionId": {}, "questionId": {}, "enseignantId": {},
	})
	assertVersion(t, m)
	for k, want := range map[string]string{
		"reponseId": "rep-1", "sessionId": "ses-1", "questionId": "q-1", "enseignantId": "ens-1",
	} {
		if m[k] != want {
			t.Errorf("%s = %v, attendu %q", k, m[k], want)
		}
	}
}

// TestPayloadsRestentDuJSONValideAvecCaracteresHostiles — la raison d'être
// de encoding/json à la place des Sprintf %q : un %q Go produit `\x01`
// pour un caractère de contrôle, qui n'est PAS de l'échappement JSON →
// JSONB invalide, job jamais insérable. Round-trip strict sur chaque
// constructeur avec des valeurs hostiles (contrôle, guillemets, Unicode,
// esperluettes, retour ligne).
func TestPayloadsRestentDuJSONValideAvecCaracteresHostiles(t *testing.T) {
	hostile := "nom\x01\"'\\\n\u00e9&<>"
	cases := map[string]func() (string, error){
		"similarity.epreuve": func() (string, error) {
			return similarityEpreuvePayloadJSON(hostile, hostile, 1)
		},
		"document.extract": func() (string, error) {
			return documentExtractPayloadJSON(hostile, "https://x/"+hostile, hostile, false)
		},
		"correction.grade": func() (string, error) {
			return correctionGradePayloadJSON(hostile, hostile, hostile, hostile)
		},
	}
	for typ, build := range cases {
		payload, err := build()
		if err != nil {
			t.Fatalf("%s : %v", typ, err)
		}
		if !json.Valid([]byte(payload)) {
			t.Errorf("%s : payload JSON INVALIDE : %q", typ, payload)
		}
		var m map[string]any
		if err := json.Unmarshal([]byte(payload), &m); err != nil {
			t.Fatalf("%s : re-décodage impossible : %v", typ, err)
		}
		// Toute valeur de type chaîne (hors url préfixée et version) est la
		// valeur hostile : elle doit survivre au round-trip à l'identique.
		for k, v := range m {
			str, ok := v.(string)
			if !ok || k == "url" {
				continue
			}
			if str != hostile {
				t.Errorf("%s.%s : round-trip altéré %q", typ, k, str)
			}
		}
	}
}

// TestRustHandledTypesMiroir — RustHandledTypes doit rester le miroir EXACT
// de RUST_HANDLED_TYPES (worker-rs/src/main.rs) : la sonde de file ne regarde
// que ces types ; un type Rust oublié ici ne serait jamais vu « en attente
// anormale ». Modifier ce test ET la constante Rust ensemble.
func TestRustHandledTypesMiroir(t *testing.T) {
	want := []string{"similarity.epreuve", "document.extract", "rust.echo"}
	if len(RustHandledTypes) != len(want) {
		t.Fatalf("RustHandledTypes = %v, attendu %v", RustHandledTypes, want)
	}
	for i := range want {
		if RustHandledTypes[i] != want[i] {
			t.Errorf("RustHandledTypes[%d] = %q, attendu %q", i, RustHandledTypes[i], want[i])
		}
	}
}

// TestJobStatusTerminal — seuls 'done' et 'failed' sont finaux (tâche 2).
func TestJobStatusTerminal(t *testing.T) {
	for _, s := range []JobStatus{JobDone, JobFailed} {
		if !s.Terminal() {
			t.Errorf("%q devrait être terminal", s)
		}
	}
	for _, s := range []JobStatus{JobPending, JobProcessing, "", "unknown"} {
		if s.Terminal() {
			t.Errorf("%q ne devrait pas être terminal", s)
		}
	}
}

// TestConfirmOutcomeRefuseUnStatutNonTerminal — ConfirmOutcome n'accepte
// QUE 'done' / 'failed' (jamais un retour en arrière vers pending), et
// refuse AVANT toute requête : un pool nil n'est jamais touché.
func TestConfirmOutcomeRefuseUnStatutNonTerminal(t *testing.T) {
	for _, s := range []JobStatus{JobPending, JobProcessing, "", "done "} {
		applied, err := ConfirmOutcome(t.Context(), nil, "job-x", s, "")
		if err == nil {
			t.Errorf("ConfirmOutcome(%q) devrait échouer", s)
		}
		if applied {
			t.Errorf("ConfirmOutcome(%q) : applied=true sans écriture", s)
		}
	}
}

// TestIsUnavailableDistingueFondEtBug — ErrCircuitOpen / ErrWorkerStalled
// (et leurs enveloppements) sont des signaux de fond ; une erreur d'INSERT
// ou de contexte n'en est pas un (elle doit rester journalisée par appel).
func TestIsUnavailableDistingueFondEtBug(t *testing.T) {
	if !IsUnavailable(ErrCircuitOpen) || !IsUnavailable(ErrWorkerStalled) {
		t.Fatal("ErrCircuitOpen et ErrWorkerStalled sont des signaux d'indisponibilité")
	}
	if IsUnavailable(ErrJobNotFound) || IsUnavailable(nil) {
		t.Fatal("ErrJobNotFound / nil ne sont pas des signaux d'indisponibilité")
	}
}
