import { useState } from 'react'
import { useNavigate } from 'react-router'
import { formaterPrix, type Categorie, type Produit } from '../api'
import { usePanier } from '../ContextePanier'
import { chemins } from '../chemins'

type Props = {
  categorie: Categorie
  produit: Produit | null
  chargement: boolean
  erreur: string | null
  onAccueil: () => void
  onRetour: () => void
}

// Détail d'un produit (US3) : image, marque, nom et prix,
// affiché sans recharger la page. Le bouton « Ajouter au panier » (US9)
// envoie le produit au panier puis ouvre la page Panier.
function FicheProduit({
  categorie,
  produit,
  chargement,
  erreur,
  onAccueil,
  onRetour,
}: Props) {
  const [imageCassee, setImageCassee] = useState(false)
  const { ajouter } = usePanier()
  const navigate = useNavigate()
  // envoi : vrai pendant l'appel au serveur, le bouton est alors désactivé
  // pour qu'un double clic n'ajoute pas le produit deux fois
  const [envoi, setEnvoi] = useState(false)
  const [erreurAjout, setErreurAjout] = useState<string | null>(null)

  const ajouterAuPanier = async (produitId: number) => {
    setEnvoi(true)
    setErreurAjout(null)
    try {
      await ajouter(produitId)
      // Le backlog demande d'afficher le panier après l'ajout
      navigate(chemins.panier)
    } catch {
      setErreurAjout(
        "Impossible d'ajouter ce produit au panier. Vérifiez votre connexion, puis réessayez.",
      )
      setEnvoi(false)
    }
  }

  return (
    <section className="fiche" aria-labelledby="titre-produit">
      <nav aria-label="Fil d'Ariane" className="ariane">
        <ol>
          <li>
            <button type="button" onClick={onAccueil}>
              Accueil
            </button>
          </li>
          <li>
            <button type="button" onClick={onRetour}>
              {categorie.nom}
            </button>
          </li>
          {produit && <li aria-current="page">{produit.nom}</li>}
        </ol>
      </nav>

      <div aria-live="polite" aria-busy={chargement}>
        {chargement && (
          <div className="fiche-contenu" aria-hidden="true">
            <div className="fiche-image carte--attente">
              <div className="carte-image" />
            </div>
            <div className="fiche-infos">
              <div className="carte-ligne" />
              <div className="carte-ligne" />
            </div>
          </div>
        )}

        {erreur && (
          <div className="message message--erreur" role="alert">
            <p>{erreur}</p>
            <button type="button" className="bouton" onClick={onRetour}>
              Retour à {categorie.nom}
            </button>
          </div>
        )}

        {!chargement && !erreur && produit && (
          <div className="fiche-contenu">
            <div className="fiche-image carte-image">
              {imageCassee || !produit.imageUrl ? (
                <span className="carte-sans-image">{produit.nom}</span>
              ) : (
                <img
                  src={produit.imageUrl}
                  alt={produit.nom}
                  onError={() => setImageCassee(true)}
                />
              )}
            </div>

            <div className="fiche-infos">
              <p className="fiche-marque">{produit.marque.nom}</p>
              <h1 id="titre-produit">{produit.nom}</h1>
              <p className="fiche-prix">{formaterPrix(produit.prix)}</p>

              {produit.description && (
                <p className="fiche-description">{produit.description}</p>
              )}

              {(produit.matiere || produit.entretien) && (
                <dl className="fiche-specs">
                  {produit.matiere && (
                    <div className="fiche-spec">
                      <dt>Matière</dt>
                      <dd>{produit.matiere}</dd>
                    </div>
                  )}
                  {produit.entretien && (
                    <div className="fiche-spec">
                      <dt>Entretien</dt>
                      <dd>{produit.entretien}</dd>
                    </div>
                  )}
                </dl>
              )}

              {erreurAjout && (
                <p className="message message--erreur" role="alert">
                  {erreurAjout}
                </p>
              )}

              <button
                type="button"
                className="bouton"
                disabled={envoi}
                onClick={() => ajouterAuPanier(produit.id)}
              >
                {envoi ? 'Ajout…' : 'Ajouter au panier'}
              </button>

              <button
                type="button"
                className="bouton bouton--contour"
                onClick={onRetour}
              >
                Retour à {categorie.nom}
              </button>
            </div>
          </div>
        )}
      </div>
    </section>
  )
}

export default FicheProduit
