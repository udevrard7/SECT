import type { Metadata } from 'next'

export const metadata: Metadata = {
  title: 'Conditions générales d’utilisation — SECT',
  description:
    'Conditions d’utilisation de la plateforme SECT : comptes, évaluations, intégrité des examens, abonnements et limites de responsabilité.',
}

/**
 * Page /cgu — conditions générales d'utilisation SECT (SECT-MOBILE-RESTORE-2,
 * point B5 : complément de /privacy exigé par toute distribution).
 */
export default function TermsPage() {
  const maj = '28 décembre 2026'

  return (
    <main className="min-h-screen bg-background">
      <div className="max-w-3xl mx-auto px-4 py-12 sm:px-6 lg:px-8 text-sm sm:text-base">
        <h1 className="text-3xl font-bold tracking-tight mb-2">
          Conditions générales d&apos;utilisation
        </h1>
        <p className="text-muted-foreground mb-10">Dernière mise à jour : {maj}</p>

        <div className="space-y-8 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:mb-3 [&_p]:text-muted-foreground [&_ul]:list-disc [&_ul]:pl-5 [&_li]:text-muted-foreground [&_li]:mb-1">
          <section>
            <h2>1. Objet</h2>
            <p>
              Les présentes conditions régissent l&apos;utilisation de la plateforme SECT
              (site sect.ftci.fr et application mobile) : création et passation d&apos;évaluations,
              corrections assistées par IA, messagerie académique et révision espacée. L&apos;accès
              implique l&apos;acceptation sans réserve de ces conditions.
            </p>
          </section>

          <section>
            <h2>2. Comptes et rôles</h2>
            <ul>
              <li>La création de compte se fait sur invitation d&apos;un établissement ou en inscription individuelle (enseignant freelance).</li>
              <li>Vous êtes responsable de la confidentialité de vos identifiants ; toute activité réalisée sous votre compte vous est imputable.</li>
              <li>Les rôles (étudiant, enseignant, responsable, administrateur) déterminent les droits ; l&apos;usurpation d&apos;identité entraîne la suspension immédiate du compte.</li>
            </ul>
          </section>

          <section>
            <h2>3. Intégrité des évaluations</h2>
            <p>
              Les épreuves peuvent être surveillées (photos de contrôle, captures d&apos;écran,
              détection de similarité entre copies). Les tentatives de fraude — falsification
              d&apos;identité, communication entre candidats, usage d&apos;outils non autorisés —
              sont signalées à l&apos;établissement, qui applique sa réglementation académique.
            </p>
          </section>

          <section>
            <h2>4. Contenus</h2>
            <p>
              Vous conservez la propriété de vos contenus (supports, copies, messages). En les
              déposant, vous accordez à SECT la licence strictement nécessaire pour les héberger,
              les traiter (correction, découpage pédagogique) et les restituer aux personnes
              autorisées. Les supports de cours restent la propriété de leurs auteurs et sont
              protégés par les droits d&apos;auteur.
            </p>
          </section>

          <section>
            <h2>5. IA générative</h2>
            <p>
              Les fonctions assistées par IA (génération de sujets, correction, ExamPrep) sont des
              aides à la décision : la note ou la restitution finale reste sous le contrôle de
              l&apos;enseignant et de l&apos;établissement. Les sorties d&apos;IA peuvent
              comporter des erreurs ; signalez-les via la messagerie de la plateforme.
            </p>
          </section>

          <section>
            <h2>6. Abonnements et paiements</h2>
            <p>
              Certaines fonctions relèvent d&apos;abonnements (enseignants freelance, capitation
              établissement), payés via les prestataires partenaires (Wave). Les abonnements sont
              sans engagement de durée et peuvent être résiliés à tout moment ; aucun prorata
              n&apos;est reversé pour la période en cours.
            </p>
          </section>

          <section>
            <h2>7. Disponibilité et responsabilité</h2>
            <p>
              SECT est fourni « en l&apos;état » avec un objectif de disponibilité de 99,5 % hors
              maintenances annoncées. La responsabilité de l&apos;exploitant est limitée aux
              dommages directs et prouvés, plafonnés au montant des sommes versées au cours des
              douze derniers mois. Les pertes de données font l&apos;objet de sauvegardes
              régulières (voir la politique de confidentialité).
            </p>
          </section>

          <section>
            <h2>8. Résiliation</h2>
            <p>
              Vous pouvez supprimer votre compte à tout moment (profil ou demande à
              contact@sect.ftci.fr — corbeille de 90 jours). L&apos;exploitant peut suspendre un
              compte en cas de fraude, d&apos;usage abusif ou de défaut de paiement, après
              notification.
            </p>
          </section>

          <section>
            <h2>9. Droit applicable</h2>
            <p>
              Les présentes conditions sont régies par le droit ivoirien. Litiges : tentative de
              résolution amiable (30 jours) puis tribunaux compétents d&apos;Abidjan.
            </p>
          </section>
        </div>
      </div>
    </main>
  )
}
