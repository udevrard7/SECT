/**
 * SECT-AUDIT-2026-12 (M6) : validation des URLs de paiement avant redirection.
 *
 * AVANT : window.location.href = data.paymentUrl sans validation — si la
 * réponse backend était altérée (bug, injection dans la chaîne GeniusPay/
 * Wave), l'utilisateur en pleine souscription était redirigé vers un site
 * de phishing imitant Wave (moment le plus sensible : saisie des identifiants
 * de paiement).
 *
 * APRÈS : allowlist stricte de domaines de paiement autorisés. Toute URL
 * externe non autorisée est refusée (l'UI reste sur place et affiche l'erreur).
 */

const ALLOWED_PAYMENT_HOSTS = [
  'wave.com',
  'www.wave.com',
  'pay.wave.com',
  'geniuspay.io',
  'www.geniuspay.io',
  'pay.geniuspay.io',
  'api.geniuspay.io',
  // Domaine backend SECT (URLs de paiement internes éventuelles).
  'api.sect.ftci.fr',
]

/** Retourne true si l'URL est une URL de paiement autorisée (https, host allowlisté). */
export function isAllowedPaymentUrl(rawUrl: string): boolean {
  try {
    const url = new URL(rawUrl)
    if (url.protocol !== 'https:') return false
    return ALLOWED_PAYMENT_HOSTS.includes(url.hostname.toLowerCase())
  } catch {
    return false
  }
}
