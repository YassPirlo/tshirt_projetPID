// Mes commandes (US11), sur /mes-commandes : l'historique d'un membre.
//
// Réservé aux membres : un visiteur n'a pas de compte donc pas d'historique
// (le back répond 401). Il voit un message et un bouton « Se connecter ».
// Les plus récentes viennent en premier : c'est le back qui les trie.

import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { formaterPrix } from '../api'
import {
  formaterDate,
  getMesCommandes,
  LIBELLES_STATUT,
  type Commande,
} from '../apiCommande'
import { chemins } from '../chemins'
import { useAuth } from '../ContexteAuth'

type Props = {
  onAccueil: () => void
}

function MesCommandes({ onAccueil }: Props) {
  const navigate = useNavigate()
  const { utilisateur, chargement: verificationSession } = useAuth()
  const idMembre = utilisateur?.id ?? null

  const [commandes, setCommandes] = useState<Commande[] | null>(null)
  const [erreur, setErreur] = useState(false)

  useEffect(() => {
    if (idMembre === null) return
    const controleur = new AbortController()

    getMesCommandes(controleur.signal)
      .then((liste) => setCommandes(liste))
      .catch((e) => {
        if (e.name !== 'AbortError') setErreur(true)
      })

    return () => controleur.abort()
  }, [idMembre])

  // On ne sait pas encore si quelqu'un est connecté (F5 sur cette page)
  if (verificationSession) {
    return (
      <p className="rayon compteur" aria-busy="true">
        Chargement…
      </p>
    )
  }

  if (!utilisateur) {
    return (
      <section className="page-texte" aria-labelledby="titre-commandes">
        <h1 id="titre-commandes">Mes commandes</h1>
        <p className="message">
          Connectez-vous pour retrouver vos commandes. Une commande passée sans compte se
          consulte avec son numéro, dans le même navigateur.
        </p>
        <button type="button" className="bouton" onClick={() => navigate(chemins.connexion)}>
          Se connecter
        </button>
        <button type="button" className="bouton bouton--contour" onClick={onAccueil}>
          Retour à l’accueil
        </button>
      </section>
    )
  }

  return (
    <section className="page-texte" aria-labelledby="titre-commandes">
      <h1 id="titre-commandes">Mes commandes</h1>

      {erreur && (
        <p className="message message--erreur" role="alert">
          Impossible de charger vos commandes. Vérifiez votre connexion internet, puis
          rechargez la page.
        </p>
      )}

      {!erreur && commandes === null && (
        <p role="status" aria-busy="true">
          Chargement de vos commandes…
        </p>
      )}

      {!erreur && commandes !== null && commandes.length === 0 && (
        <div className="message">
          <p>Vous n’avez pas encore passé de commande.</p>
          <button type="button" className="bouton" onClick={onAccueil}>
            Découvrir la boutique
          </button>
        </div>
      )}

      {!erreur && commandes !== null && commandes.length > 0 && (
        <div className="tableau-defilant">
          <table>
            <caption>
              Vos commandes, de la plus récente à la plus ancienne :{' '}
              {commandes.length} {commandes.length > 1 ? 'commandes' : 'commande'}
            </caption>
            <thead>
              <tr>
                <th scope="col">Date</th>
                <th scope="col">Commande</th>
                <th scope="col">Total</th>
                <th scope="col">Statut</th>
                <th scope="col">
                  <span className="visuellement-cache">Détail</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {commandes.map((commande) => (
                <tr key={commande.id}>
                  <td>{formaterDate(commande.date)}</td>
                  <td>n° {commande.id}</td>
                  <td>{formaterPrix(commande.total)}</td>
                  <td>{LIBELLES_STATUT[commande.statut]}</td>
                  <td>
                    <Link to={chemins.commande(commande.id)}>
                      Voir<span className="visuellement-cache"> la commande n° {commande.id}</span>
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

export default MesCommandes