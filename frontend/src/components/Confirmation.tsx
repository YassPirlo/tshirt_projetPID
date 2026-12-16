// Confirmation ou échec du paiement (US10), sur /commandes/:id/confirmation.
//
// La page ne croit rien de ce qu'elle a reçu avant d'arriver ici : elle
// relit la commande sur le serveur, et c'est son STATUT qui décide.
//  - PAYEE (ou EXPEDIEE, qui suppose déjà payée) : « Merci… ».
//  - EN_ATTENTE_PAIEMENT : le paiement n'a pas abouti, on peut réessayer.
//  - ANNULEE : rien à réessayer, on le dit.
//
// Accessibilité : une fois la commande lue, le titre reçoit le focus pour
// que le lecteur d'écran annonce le résultat sans que la personne ait à
// parcourir la page.

import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { formaterPrix } from '../api'
import { erreurLecture, getCommande, type Commande, type ErreurLecture } from '../apiCommande'
import { chemins } from '../chemins'
import { useAuth } from '../ContexteAuth'
import ConnexionRequise from './ConnexionRequise'

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

function Confirmation({ commandeId, onAccueil }: Props) {
  const navigate = useNavigate()
  const { utilisateur } = useAuth()
  const [commande, setCommande] = useState<Commande | null>(null)
  const [chargement, setChargement] = useState(true)
  const [erreur, setErreur] = useState<ErreurLecture | null>(null)

  useEffect(() => {
    const controleur = new AbortController()

    getCommande(commandeId, controleur.signal)
      .then((donnees) => setCommande(donnees))
      .catch((e) => {
        if (e.name === 'AbortError') return
        setErreur(erreurLecture(e))
      })
      .finally(() => {
        if (!controleur.signal.aborted) setChargement(false)
      })

    return () => controleur.abort()
  }, [commandeId])

  // Le titre existe dans tous les cas : le focus peut donc y aller dès que
  // le résultat est connu, quel qu'il soit.
  const titre = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    if (!chargement) titre.current?.focus()
  }, [chargement])

  const payee = commande?.statut === 'PAYEE' || commande?.statut === 'EXPEDIEE'

  let libelle = `Confirmation de la commande n° ${commandeId}`
  if (!chargement && commande) {
    libelle = payee ? 'Merci pour votre commande' : 'Le paiement n’a pas abouti'
  }

  if (erreur === 'connexion') {
    return (
      <ConnexionRequise
        titre={`Confirmation de la commande n° ${commandeId}`}
        message="Connectez-vous pour voir cette commande."
        suite={chemins.confirmation(commandeId)}
        onAccueil={onAccueil}
      />
    )
  }

  return (
    <section className="page-texte" aria-labelledby="titre-confirmation">
      <h1 id="titre-confirmation" ref={titre} tabIndex={-1}>
        {libelle}
      </h1>

      {chargement && (
        <p role="status" aria-busy="true">
          Vérification de votre commande…
        </p>
      )}

      {!chargement && erreur && (
        <>
          <p className="message message--erreur" role="alert">
            {erreur === 'introuvable'
              ? 'Cette commande n’existe pas, ou elle a été passée depuis un autre compte.'
              : 'Impossible de vérifier votre commande. Vérifiez votre connexion internet, puis rechargez la page.'}
          </p>
          <button type="button" className="bouton" onClick={onAccueil}>
            Retour à l’accueil
          </button>
        </>
      )}

      {!chargement && commande && payee && (
        <>
          <p role="status">
            Merci, votre commande n° {commande.id} est payée. Montant réglé :{' '}
            <strong>{formaterPrix(commande.total)}</strong>.
          </p>
          <p>Un exemplaire du récapitulatif reste consultable à tout moment.</p>
          <Link className="bouton" to={chemins.commande(commande.id)}>
            Voir le récapitulatif
          </Link>
          {/* Seuls les membres ont un historique de commandes */}
          {utilisateur && (
            <Link className="bouton bouton--contour" to={chemins.mesCommandes}>
              Mes commandes
            </Link>
          )}
          <button type="button" className="bouton bouton--contour" onClick={onAccueil}>
            Retour à l’accueil
          </button>
        </>
      )}

      {!chargement && commande && !payee && commande.statut === 'EN_ATTENTE_PAIEMENT' && (
        <>
          <p className="message message--erreur" role="alert">
            Le paiement de la commande n° {commande.id} n’a pas abouti. Rien n’a été débité
            par ce site : vous pouvez réessayer, avec le même moyen de paiement ou un autre.
          </p>
          <button
            type="button"
            className="bouton"
            onClick={() => navigate(chemins.paiement(commande.id))}
          >
            Réessayer
          </button>
          <button type="button" className="bouton bouton--contour" onClick={onAccueil}>
            Retour à l’accueil
          </button>
        </>
      )}

      {!chargement && commande && commande.statut === 'ANNULEE' && (
        <>
          <p className="message message--erreur" role="alert">
            La commande n° {commande.id} a été annulée : il n’y a plus rien à payer.
          </p>
          <button type="button" className="bouton" onClick={onAccueil}>
            Retour à l’accueil
          </button>
        </>
      )}
    </section>
  )
}

export default Confirmation
