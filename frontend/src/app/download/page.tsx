import type { Metadata } from 'next'
import { Download, Smartphone, ShieldCheck, Camera, Bell, Wifi, FileCheck, AlertTriangle } from 'lucide-react'

export const metadata: Metadata = {
  title: 'Télécharger l’application SECT — Android',
  description:
    'Téléchargez l’application mobile SECT (Android) directement depuis le site officiel : APK signé, installation en 3 étapes, mises à jour intégrées.',
}

/**
 * Page /download — distribution DIRECTE de l’app mobile SANS Stores
 * (SECT-MOBILE-RESTORE-2, décision exploitant du 28 déc. 2026 : pas de
 * comptes Google Play / Apple Developer pour l’instant).
 *
 * - La version affichée est servie par GET https://api.sect.ftci.fr/api/app/android
 *   (endpoint public et statique — MÊME source de vérité que le mécanisme
 *   de mise à jour intégré à l’app) ; à défaut d’API, repli sur l’URL
 *   constante du dernier build publié.
 * - L’app Android elle-même propose les mises à jour au démarrage
 *   (bannière « Télécharger la mise à jour »).
 * - iOS : distribution directe impossible sans compte Apple Developer
 *   (paiement de l’abonnement annuel) — statut expliqué honnêtement.
 *
 * Page publique (PUBLIC_PATHS dans proxy.ts).
 */
const FALLBACK_APK_URL =
  'https://github.com/udevrard7/SECT/releases/download/mobile-v1.0.0-rc3/SECT-android-1.0.0-rc3-release.apk'

const REFRESH_VERSION = `(function(){try{fetch('https://api.sect.ftci.fr/api/app/android').then(function(r){return r.json()}).then(function(v){var e=document.getElementById('app-version');var a=document.getElementById('download-apk');if(e&&v.versionName){e.textContent=v.versionName}if(a&&v.apkUrl){a.href=v.apkUrl}})}catch(e){}})();`

export default function DownloadPage() {
  return (
    <main className="min-h-screen bg-background">
      <div className="max-w-4xl mx-auto px-4 py-12 sm:px-6 lg:px-8">
        {/* En-tête */}
        <div className="text-center space-y-4 mb-12">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-primary/10 text-primary text-xs font-medium">
            <Smartphone className="h-3.5 w-3.5" />
            Application mobile officielle
          </div>
          <h1 className="text-3xl sm:text-4xl font-bold tracking-tight">
            Télécharger l&apos;application SECT
          </h1>
          <p className="text-muted-foreground max-w-2xl mx-auto">
            L&apos;application Android de SECT — épreuves, passation d&apos;examens surveillés,
            corrections, messagerie et révision ExamPrep — s&apos;installe directement depuis cette
            page. Aucun store requis.
          </p>
        </div>

        {/* Carte de téléchargement Android */}
        <div className="rounded-2xl border bg-card p-6 sm:p-8 shadow-sm">
          <div className="flex flex-col sm:flex-row sm:items-center gap-6">
            <div className="flex-1 space-y-3">
              <h2 className="text-xl font-semibold flex items-center gap-2">
                <Download className="h-5 w-5 text-primary" />
                Android — APK signé
              </h2>
              <ul className="text-sm text-muted-foreground space-y-1.5">
                <li className="flex items-center gap-2">
                  <ShieldCheck className="h-4 w-4 text-emerald-600" />
                  APK signé (certificat SECT), connexion HTTPS uniquement
                </li>
                <li className="flex items-center gap-2">
                  <FileCheck className="h-4 w-4 text-emerald-600" />
                  Android 8.0 (API 26) ou plus récent — environ 15 Mo
                </li>
                <li className="flex items-center gap-2">
                  <Wifi className="h-4 w-4 text-emerald-600" />
                  Mises à jour proposées automatiquement dans l&apos;application
                </li>
              </ul>
              <p className="text-xs text-muted-foreground">
                Version courante : <span id="app-version">1.0.0-rc3</span> — rafraîchie depuis le
                serveur SECT.
              </p>
            </div>
            <div className="sm:w-56 flex flex-col gap-2">
              <a
                id="download-apk"
                href={FALLBACK_APK_URL}
                className="inline-flex items-center justify-center gap-2 h-12 px-6 rounded-xl bg-primary text-primary-foreground font-semibold hover:bg-primary/90 transition-colors"
                rel="nofollow noopener"
              >
                <Download className="h-5 w-5" />
                Télécharger l&apos;APK
              </a>
              <p className="text-xs text-muted-foreground text-center">
                Fichier .apk — installation en 3 étapes ci-dessous
              </p>
            </div>
          </div>
        </div>

        {/* Étapes d’installation */}
        <section className="mt-10">
          <h2 className="text-xl font-semibold mb-4">Installation en 3 étapes</h2>
          <ol className="space-y-3">
            {[
              "Téléchargez le fichier .apk depuis le bouton ci-dessus (via votre navigateur).",
              "Ouvrez le fichier : Android demande d'autoriser les « sources inconnues » pour votre navigateur/gestionnaire de fichiers — acceptez (l'app est signée par SECT).",
              "Installez, ouvrez SECT et connectez-vous avec vos identifiants habituels.",
            ].map((step, i) => (
              <li key={i} className="flex gap-3 items-start rounded-xl border bg-card p-4">
                <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-primary text-primary-foreground text-xs font-bold">
                  {i + 1}
                </span>
                <p className="text-sm text-muted-foreground">{step}</p>
              </li>
            ))}
          </ol>
        </section>

        {/* Permissions */}
        <section className="mt-10">
          <h2 className="text-xl font-semibold mb-4">Permissions demandées par l&apos;application</h2>
          <div className="grid gap-3 sm:grid-cols-3">
            {[
              {
                icon: Camera,
                title: 'Caméra',
                desc: "Uniquement pendant la passation d'un examen surveillé (photo de contrôle) ou la photo de profil.",
              },
              {
                icon: Bell,
                title: 'Notifications',
                desc: 'Annonces de vos épreuves, résultats et messages. Aucune notification commerciale.',
              },
              {
                icon: Wifi,
                title: 'Réseau',
                desc: 'Communication avec le serveur SECT (api.sect.ftci.fr, HTTPS). Aucune publicité, aucun traceur tiers.',
              },
            ].map((p) => (
              <div key={p.title} className="rounded-xl border bg-card p-4">
                <p.icon className="h-5 w-5 text-primary mb-2" />
                <h3 className="font-medium text-sm">{p.title}</h3>
                <p className="text-xs text-muted-foreground mt-1">{p.desc}</p>
              </div>
            ))}
          </div>
          <p className="text-xs text-muted-foreground mt-4">
            Aucune permission de localisation, contacts, micro, SMS ou stockage n&apos;est demandée.
            Consultez la{' '}
            <a href="/privacy" className="underline hover:text-primary">
              politique de confidentialité
            </a>
            .
          </p>
        </section>

        {/* iOS */}
        <section className="mt-10">
          <div className="rounded-xl border border-amber-500/30 bg-amber-500/5 p-4 flex gap-3 items-start">
            <AlertTriangle className="h-5 w-5 text-amber-600 shrink-0 mt-0.5" />
            <div className="text-sm">
              <p className="font-medium">iPhone / iPad — pas encore disponible</p>
              <p className="text-muted-foreground mt-1">
                La version iOS existe et se compile, mais sa distribution (App Store ou TestFlight)
                exige un compte Apple Developer payant qui n&apos;est pas encore ouvert. Suivez cette
                page : le bouton iOS apparaîtra dès que la distribution sera activée. En attendant,
                SECT reste pleinement utilisable sur iPhone depuis le navigateur à{' '}
                <a href="/" className="underline hover:text-primary">
                  sect.ftci.fr
                </a>
                .
              </p>
            </div>
          </div>
        </section>

        {/* Mises à jour */}
        <section className="mt-10 mb-4">
          <h2 className="text-xl font-semibold mb-4">Mises à jour</h2>
          <p className="text-sm text-muted-foreground">
            L&apos;application vérifie sa version au démarrage et propose le téléchargement des
            mises à jour par une bannière — vous pouvez aussi revenir sur cette page à tout moment.
          </p>
        </section>

        {/* Rafraîchissement de la version depuis /api/app/android (repli silencieux) */}
        <script dangerouslySetInnerHTML={{ __html: REFRESH_VERSION }} />
      </div>
    </main>
  )
}
