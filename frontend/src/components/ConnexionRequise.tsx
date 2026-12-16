// Page affichée à un visiteur là où un compte est nécessaire : passer une
// commande (Livraison), la relire, la payer ou voir « Mes commandes ».
//
// « Se connecter » et « Créer un compte » gardent dans l'adresse la page
// où revenir ensuite (?suite=…). Le panier d'un visiteur est rattaché à son
// compte quand il se connecte : il le retrouve tel quel.

import { useNavigate } from 'react-router'
import { chemins } from '../chemins'

type Props = {
  titre: string
  message: string
  // La page où revenir après la connexion ou l'inscription
  suite: string
  onAccueil: () => void
}

function ConnexionRequise({ titre, message, suite, onAccueil }: Props) {
  const navigate = useNavigate()

  return (
    <section className="page-texte" aria-labelledby="titre-connexion-requise">
      <h1 id="titre-connexion-requise">{titre}</h1>
      <p className="message">{message}</p>
      <button
        type="button"
        className="bouton"
        onClick={() => navigate(chemins.connexionPuis(suite))}
      >
        Se connecter
      </button>
      <button
        type="button"
        className="bouton bouton--contour"
        onClick={() => navigate(chemins.inscriptionPuis(suite))}
      >
        Créer un compte
      </button>
      <button type="button" className="bouton bouton--contour" onClick={onAccueil}>
        Retour à l’accueil
      </button>
    </section>
  )
}

export default ConnexionRequise
