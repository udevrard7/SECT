# ADR-0015 : Honeytokens — détection d'exfiltration (rejet du « code leurre »)

| Champ | Valeur |
|---|---|
| **Statut** | **DÉCIDÉ (exploitant, 19/12/2026 — « je valide cela… alerte via mail et webhook discord ») et LIVRÉ en prod (SECT-HONEYTOKEN-1)** |
| **Date** | 19 décembre 2026 |
| **Décideurs** | Ulrich EVRARD (exploitant), Z.ai Code (tutorat) |
| **Parent** | ADR-0012 (alerting externe Discord/email), SECT-AUDIT-2026-12 (durcissement secrets) |

## 1. Question posée

Faut-il planter du « code leurre » (*honeypots* de code, fausses clés,
faux schémas SQL) dans le dépôt pour désorienter un agent IA ou un copieur
qui lirait la source ? Quatre variantes ont été proposées : (1) leurres
full-stack, (2) leurres concentrés backend Go+Rust, (3) protections locales
pour son propre agent (`.aiignore`), (4) interrupteur ON/OFF par branches ou
GitHub Actions.

## 2. Décision : rejet du code leurre, adoption des honeytokens

**Le code leurre est rejeté.** Raison decisive : contradiction insoluble —
pour être crédible, un leurre doit paraître intégré au build ; pour être
sans impact, il doit en être exclu par un marqueur (`//go:build ignore`,
`#[cfg(feature)]`) qui est la première ligne que tout agent lit. Le leurre
ne trompe donc que l'analyste qui copie sans lire — le moins dangereux des
adversaires — tout en taxant durablement le propre workflow IA de
l'exploitant (exclusions à maintenir sur chaque machine/outil). Les
variantes (3) et (4) sont des antidotes à ce poison auto-infligé ; la (4)
est en outre dangereuse ici : le pipeline deploy-oci.yml se déclenche sur
push `main`, un workflow qui committerait des leurres « ON/OFF »
redéploierait la VM2 à chaque bascule.

**Ce qui est adopté : le honeytoken** — la seule déclinaison du leurre qui
produit de la valeur sécurité réelle. Il ne cherche pas à embrouiller : il
**détecte**. Un identifiant synthétique planté dans le dépôt, dont la seule
présentation contre l'API prouve une lecture non autorisée de la source.

## 3. Conception (backend `internal/security/honeytoken.go`)

- **Deux kinds** (env `HONEYTOKENS`, format `label=kind:value,…`) :
  - `key` : clé de service factice — match littéral sur le header
    `Authorization: Bearer` ou le cookie `access_token` (même logique
    d'extraction que le middleware Auth).
  - `jwt` : **faux JWT_SECRET** — le honeytoken le plus crédible pour SECT,
    car le secret JWT est la cible n°1 d'un voleur de configuration. Tout
    JWT dont la signature HMAC-SHA256 vérifie sous un secret leurre déclenche
    l'alerte ; les claims forgées (`role`, `sub`) sont jointes à titre
    forensique (intention de l'attaquant).
- **Indiscernabilité** : le middleware alerte puis laisse la requête suivre
  son cours normal — le Auth middleware la rejette ensuite du 401 habituel.
  Aucune différence de réponse/latence ne révèle la détection.
- **Alertes** : réutilisation des canaux ADR-0012 — webhook Discord
  (`DISCORD_WEBHOOK_URL`, embed rouge, footer « SECT Security ») + email
  dédié (`ALERTING_EMAIL_TO`, mailer Resend > SMTP > Log). Le message ne
  contient JAMAIS le token : seulement son empreinte sha256 (8 hex), l'IP
  (X-Forwarded-For derrière Caddy), method/path, user-agent, le label du
  leurre et les claims forgées le cas échéant.
- **Anti-spam** : 1 alerte externe par label et par 15 min ; les
  occurrences en cooldown restent journalisées (le volume de probing reste
  observable). Canaux non configurés → warning honnête, jamais silencieux.
- **Fail-open** : aucune erreur du package ne peut casser une requête
  légitime ; une entrée HONEYTOKENS malformée est journalisée et ignorée.
- **Zéro coût** : ~1 comparaison map + ≤ n HMAC par requête authentifiée,
  uniquement quand des leurres sont configurés (vide = désactivé, dev).

## 4. Leurres déployés (tableau de corrélation label → fichier)

| Label (alerte) | Kind | Fichier planté dans le dépôt |
|---|---|---|
| `legacy-config-bak-jwt` | jwt | `deploy/legacy/sect-prod-config.2024-11.bak` (`JWT_SECRET`) |
| `legacy-config-bak-key` | key | `deploy/legacy/sect-prod-config.2024-11.bak` (`SECT_ADMIN_SERVICE_KEY`) |
| `ops-env-backup-key` | key | `ops/sect-env-backup-2025-01.txt` (`SECT_ADMIN_SERVICE_KEY`) |

Les valeurs vivent dans `HONEYTOKENS` sur la VM (sect.env) et dans ces
fichiers — nulle part ailleurs. Les fichiers sont volontairement non
marqués (un commentaire « DECOY » tuerait l'appât) : **toute modification
de ces deux fichiers doit passer par cet ADR**. Aucun pattern de secret
connu des scanners (formats synthétiques `sect_sk_…` + hex) : zéro risque
de blocage CI (push protection, GitGuardian).

## 5. Ce que cela ne protège pas (limites honnêtes)

- Un dépôt privé : la menace réelle est la fuite de repo/collaborateur —
  le honeytoken détecte l'exploitation d'une fuite, pas la fuite elle-même.
- Un attaquant quiModifierait les fichiers avant de committer (les valeurs
  en prod restent seules valables : la modification coupure l'alerte mais
  casse aussi l'exploitation).
- La protection réelle reste : repo privé + 2FA + PAT fine-grained +
  rotation des tokens, secrets hors code, logique métier serveur Go+Rust
  (F12 ne révèle rien), et la vélocité de l'exploitant.

## 6. Runbook incident — alerte « Honeytoken déclenché »

1. **Identifier le fichier source** via le label (tableau §4) : le fichier
   correspondant a été lu ET une tentative d'exploitation a eu lieu.
2. **Faire tourner les secrets réels proches** de ce fichier (JWT_SECRET
   réel si le leurre jwt ; clés de service si le leurre key) — précaution
   même si le leurre est synthétique (le fuite peut être partielle).
3. **Auditer** : accès GitHub (connexions, PAT actifs, collaborateurs),
   logs Caddy/sect-api autour de l'IP source (header X-Forwarded-For),
   timestamps des occurrences en cooldown dans les logs serveur.
4. **Conserver le leurre** : sauf contre-indication, ne pas retirer le
   fichier — un leurre déclenché reste un capteur actif.
