import type { Metadata } from 'next'

export const metadata: Metadata = {
  title: 'Politique de confidentialité — SECT',
  description:
    'Comment SECT collecte, utilise et protège vos données personnelles : comptes, copies d’examen, photos de contrôle, messages, paiements. Vos droits et leur exercice.',
}

/**
 * Page /privacy — politique de confidentialité SECT.
 * SECT-MOBILE-RESTORE-2 (B5) : les fiches de distribution (page /download,
 * métadonnées Stores pré-remplies) pointent ici — cette page est exigée
 * par les stores ET exigée moralement pour la distribution directe.
 *
 * Références : RGPD (audience UE possible) et loi ivoirienne n°2013-450
 * relative à la protection des données à caractère personnel (ARTCI).
 */
export default function PrivacyPage() {
  const maj = '28 décembre 2026'

  return (
    <main className="min-h-screen bg-background">
      <div className="max-w-3xl mx-auto px-4 py-12 sm:px-6 lg:px-8 text-sm sm:text-base">
        <h1 className="text-3xl font-bold tracking-tight mb-2">Politique de confidentialité</h1>
        <p className="text-muted-foreground mb-10">Dernière mise à jour : {maj}</p>

        <div className="space-y-8 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:mb-3 [&_p]:text-muted-foreground [&_ul]:list-disc [&_ul]:pl-5 [&_li]:text-muted-foreground [&_li]:mb-1">
          <section>
            <h2>1. Qui nous sommes</h2>
            <p>
              SECT (Système d&apos;Évaluation Casse-Tête) est une plateforme d&apos;évaluation en
              ligne pour l&apos;enseignement supérieur, exploitée par FTCI (Abidjan, Côte
              d&apos;Ivoire). Le service est accessible à l&apos;adresse{' '}
              <a className="underline" href="https://sect.ftci.fr">
                sect.ftci.fr
              </a>{' '}
              et via l&apos;application mobile Android distribuée sur cette même page.
            </p>
            <p>Contact protection des données : contact@sect.ftci.fr</p>
          </section>

          <section>
            <h2>2. Données que nous collectons</h2>
            <ul>
              <li>
                <strong>Compte</strong> : nom, prénom, email ou matricule, mot de passe (haché,
                jamais en clair), rôle (étudiant / enseignant / responsable / admin),
                établissement et filière de rattachement.
              </li>
              <li>
                <strong>Évaluations</strong> : réponses aux épreuves, notes, copies de devoirs,
                résultats, corrections assistées par IA.
              </li>
              <li>
                <strong>Surveillance des examens</strong> : photos de contrôle prises pendant une
                épreuve surveillée (photo d&apos;identité, captures de contrôle), uniquement pour
                les épreuves où la surveillance est activée par votre établissement.
              </li>
              <li>
                <strong>Messagerie</strong> : conversations et messages échangés sur la plateforme.
              </li>
              <li>
                <strong>Documents pédagogiques</strong> : supports de cours déposés par les
                enseignants, découpages et résumés générés (ExamPrep).
              </li>
              <li>
                <strong>Paiements (enseignants freelance / établissements)</strong> : identifiant de
                transaction des prestataires de paiement (Wave/GeniusPay) ; nous ne stockons jamais
                vos données bancaires complètes.
              </li>
              <li>
                <strong>Appareil</strong> : identifiant de notification push (FCM), type
                d&apos;appareil ; journaux techniques (requêtes, erreurs) conservés à durée limitée.
              </li>
            </ul>
          </section>

          <section>
            <h2>3. Finalités</h2>
            <p>
              Gestion des comptes et des rôles ; organisation et correction des évaluations ;
              surveillance académique (intégrité des examens) ; accompagnement pédagogique
              (révision espacée, ExamPrep) ; messagerie académique ; facturation des abonnements ;
              sécurité du service et support technique.
            </p>
          </section>

          <section>
            <h2>4. Base légale et durées</h2>
            <p>
              Les données sont traitées pour l&apos;exécution du service éducatif (contrat /
              intérêt légitime de l&apos;établissement), sur instruction des établissements
              responsables, et pour la sécurité du service. Durées indicatives : compte actif
              pendant la scolarité ; copies et résultats conservés selon les obligations
              académiques de l&apos;établissement ; journaux techniques 7 à 90 jours ; la corbeille
              de documents est vidée après 30 jours ; les comptes supprimés le sont réellement
              après 90 jours en corbeille.
            </p>
          </section>

          <section>
            <h2>5. Sous-traitants et transferts</h2>
            <ul>
              <li>Hébergement base de données et fichiers : Neon / Cloudflare R2 (UE / USA, selon la région activée).</li>
              <li>Envoi d&apos;emails transactionnels : Resend.</li>
              <li>Paiements : GeniusPay (Wave).</li>
              <li>IA générative (génération/correction) : modèles de langages tiers, sans conservation ni réutilisation de vos contenus pour leur entraînement.</li>
            </ul>
            <p>
              Aucune donnée n&apos;est vendue. Aucun traceur publicitaire n&apos;est intégré ni sur
              le site ni dans l&apos;application.
            </p>
          </section>

          <section>
            <h2>6. Sécurité</h2>
            <p>
              Chiffrement systématique en transit (HTTPS/TLS) ; mots de passe hachés (bcrypt) ;
              jetons de session signés ; cloisonnement par établissement et par rôle en base
              (RLS) ; sauvegardes chiffrées régulières ; l&apos;application mobile ne stocke les
              jetons que dans le stockage chiffré de l&apos;appareil.
            </p>
          </section>

          <section>
            <h2>7. Vos droits</h2>
            <p>
              Vous disposez d&apos;un droit d&apos;accès, de rectification, d&apos;effacement, de
              limitation et d&apos;opposition sur vos données, que vous pouvez exercer :
            </p>
            <ul>
              <li>depuis votre profil SECT (modifier vos informations, changer votre mot de passe) ;</li>
              <li>
                par simple demande à <strong>contact@sect.ftci.fr</strong> — nous répondons sous 30
                jours ;
              </li>
              <li>
                pour la <strong>suppression de votre compte</strong>, directement depuis
                l&apos;application mobile (Profil → « Supprimer mon compte », confirmée par votre
                mot de passe) : la suppression entraîne la fermeture immédiate de toutes vos
                sessions, la fermeture du compte (corbeille RGPD de 90 jours avant purge
                définitive) ; vos copies anonymisées peuvent être conservées pour les obligations
                académiques de votre établissement.
              </li>
            </ul>
            <p>
              Vous pouvez introduire une réclamation auprès de l&apos;ARTCI (Côte d&apos;Ivoire)
              ou d&apos;une autorité de protection des données compétente si vous résidez dans
              l&apos;Union européenne.
            </p>
          </section>

          <section>
            <h2>8. Mineurs</h2>
            <p>
              SECT s&apos;adresse à des étudiants de l&apos;enseignement supérieur (majeurs). Les
              comptes de mineurs ne sont créés qu&apos;à la demande expresse d&apos;un
              établissement partenaire, avec information des responsables légaux.
            </p>
          </section>

          <section>
            <h2>9. Évolutions</h2>
            <p>
              Toute évolution substantielle de cette politique sera annoncée sur la page de
              connexion et, pour l&apos;application mobile, dans la note de version de la mise à
              jour.
            </p>
          </section>
        </div>
      </div>
    </main>
  )
}
