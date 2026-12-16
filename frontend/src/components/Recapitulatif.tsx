// Récapitulatif d'une commande (US11), sur /commandes/:id.
//
// Arrivée ici : juste après la création de la commande (page Livraison).
// La page relit la commande sur le serveur et affiche ce que le SERVEUR en
// a retenu : articles, adresse, transporteur, frais de port, total. Rien
// n'est recalculé ici.
//
// Le statut est toujours écrit en toutes lettres : la couleur, si on en
// ajoute une, ne fait qu'accompagner le mot.
//
// « Payer » et « Modifier la livraison » n'ont de sens que tant que la
// commande attend son paiement. Modifier la livraison renvoie au
// formulaire (le panier n'est pas vidé avant le paiement) : valider crée
// alors une nouvelle commande.

import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { formaterPrix } from '../api'
import {
  erreurLecture,
  formaterDate,
  getCommande,
  LIBELLES_STATUT,
  type Commande,
  type ErreurLecture,
} from '../apiCommande'
import { moyensPaiement } from '../apiPaiement'
import { chemins } from '../chemins'
import ConnexionRequise from './ConnexionRequise'

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

// « BANCONTACT » -> « Bancontact » : le back envoie le code du moyen
const nomMoyen = (code: string) =>
  moyensPaiement.find((moyen) => moyen.code === code)?.nom ?? code

function Recapitulatif({ commandeId, onAccueil }: Props) {
  const navigate = useNavigate()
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

  const titre = `Commande n° ${commandeId}`

  if (chargement) {
    return (
      <section className="page-texte" aria-labelledby="titre-commande">
        <h1 id="titre-commande">{titre}</h1>
        <p role="status" aria-busy="true">
          Chargement de la commande…
        </p>
      </section>
    )
  }

  if (erreur === 'connexion') {
    return (
      <ConnexionRequise
        titre={`Commande n° ${commandeId}`}
        message="Connectez-vous pour voir cette commande."
        suite={chemins.commande(commandeId)}
        onAccueil={onAccueil}
      />
    )
  }

  if (erreur || !commande) {
    return (
      <section className="page-texte" aria-labelledby="titre-commande">
        <h1 id="titre-commande">{titre}</h1>
        <p className="message message--erreur" role="alert">
          {erreur === 'introuvable'
            ? 'Cette commande n’existe pas, ou elle a été passée depuis un autre compte.'
            : 'Impossible de charger cette commande. Vérifiez votre connexion internet, puis rechargez la page.'}
        </p>
        <button type="button" className="bouton" onClick={onAccueil}>
          Retour à l’accueil
        </button>
      </section>
    )
  }

  const adresse = commande.adresseLivraison
  const enAttente = commande.statut === 'EN_ATTENTE_PAIEMENT'

  return (
    <section className="page-texte" aria-labelledby="titre-commande">
      <h1 id="titre-commande">{titre}</h1>

      <p>
        Passée le {formaterDate(commande.date)}. Statut :{' '}
        <strong>{LIBELLES_STATUT[commande.statut]}</strong>
        {commande.moyenPaiement ? <> (payée par {nomMoyen(commande.moyenPaiement)})</> : null}
      </p>

      <div className="tableau-defilant">
        <table>
          <caption>Articles de la commande</caption>
          <thead>
            <tr>
              <th scope="col">Produit</th>
              <th scope="col">Quantité</th>
              <th scope="col">Prix unitaire</th>
              <th scope="col">Total</th>
            </tr>
          </thead>
          <tbody>
            {commande.lignes.map((ligne, position) => (
              <tr key={position}>
                <td>{ligne.nom}</td>
                <td>{ligne.quantite}</td>
                <td>{formaterPrix(ligne.prixUnitaire)}</td>
                <td>{formaterPrix(ligne.total)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th scope="row" colSpan={3}>
                Sous-total
              </th>
              <td>{formaterPrix(commande.sousTotal)}</td>
            </tr>
            <tr>
              <th scope="row" colSpan={3}>
                Frais de port ({commande.transporteur.nom})
              </th>
              <td>
                {commande.fraisPort === 0 ? 'gratuit' : formaterPrix(commande.fraisPort)}
              </td>
            </tr>
            <tr>
              <th scope="row" colSpan={3}>
                Total
              </th>
              <td>
                <strong>{formaterPrix(commande.total)}</strong>
              </td>
            </tr>
          </tfoot>
        </table>
      </div>

      <h2>Livraison</h2>
      <p>
        {adresse.prenom} {adresse.nom}
        <br />
        {adresse.adresse}
        <br />
        {adresse.codePostal} {adresse.ville}
        <br />
        {adresse.email}
      </p>
      <p>Mode de livraison : {commande.transporteur.nom}</p>

      {enAttente ? (
        <>
          <Link className="bouton" to={chemins.paiement(commande.id)}>
            Payer
          </Link>
          <button
            type="button"
            className="bouton bouton--contour"
            onClick={() => navigate(chemins.livraison)}
          >
            Modifier la livraison
          </button>
        </>
      ) : (
        <>
          <p className="message">Cette commande n’est plus en attente de paiement.</p>
          <Link className="bouton" to={chemins.confirmation(commande.id)}>
            Voir la confirmation
          </Link>
        </>
      )}
    </section>
  )
}

export default Recapitulatif