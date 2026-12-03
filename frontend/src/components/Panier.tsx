// Mon panier (US8) : le contenu du panier, accessible depuis n'importe
// quelle page (/panier).
//
// Le panier vient du contexte (usePanier) : FournisseurPanier l'a déjà
// demandé au serveur. Les prix et les totaux affichés sont ceux du
// serveur, jamais recalculés ici.
//
// Accessibilité : un vrai tableau, avec une légende (caption) et des
// en-têtes de colonnes (th scope="col"), pour qu'un lecteur d'écran
// annonce « Quantité : 2 » et pas seulement « 2 ».
//
// Les boutons « − », « + » et « Retirer » arrivent en semaine 2.

import { Link } from 'react-router'
import { formaterPrix } from '../api'
import { chemins } from '../chemins'
import { usePanier } from '../ContextePanier'

type Props = {
  onAccueil: () => void
}

function Panier({ onAccueil }: Props) {
  const { panier, chargement, erreur, rafraichirPanier } = usePanier()
  const vide = panier.lignes.length === 0

  return (
    <section className="page-texte" aria-labelledby="titre-panier">
      <h1 id="titre-panier">Mon panier</h1>

      <div aria-live="polite" aria-busy={chargement}>
        {chargement && <p>Chargement du panier…</p>}

        {!chargement && erreur && (
          <div className="message message--erreur" role="alert">
            <p>{erreur}</p>
            <button
              type="button"
              className="bouton"
              onClick={() => rafraichirPanier()}
            >
              Réessayer
            </button>
          </div>
        )}

        {!chargement && !erreur && vide && (
          <div className="message">
            <p>Votre panier est vide.</p>
            <button type="button" className="bouton" onClick={onAccueil}>
              Continuer mes achats
            </button>
          </div>
        )}

        {!chargement && !erreur && !vide && (
          <>
            <div className="tableau-defilant">
              <table>
                <caption>
                  Contenu du panier : {panier.nombreArticles}{' '}
                  {panier.nombreArticles > 1 ? 'articles' : 'article'}
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Produit</th>
                    <th scope="col">Quantité</th>
                    <th scope="col">Prix unitaire</th>
                    <th scope="col">Total</th>
                  </tr>
                </thead>
                <tbody>
                  {panier.lignes.map((ligne) => (
                    <tr key={ligne.id}>
                      <td>
                        {/* alt vide : le nom du produit est juste à côté,
                            le lecteur d'écran ne le lirait pas deux fois */}
                        <img
                          src={ligne.imageUrl}
                          alt=""
                          width={64}
                          height={64}
                        />{' '}
                        <Link
                          to={chemins.produit(ligne.categorieId, ligne.produitId)}
                        >
                          {ligne.nom}
                        </Link>
                      </td>
                      <td>{ligne.quantite}</td>
                      <td>{formaterPrix(ligne.prixUnitaire)}</td>
                      <td>{formaterPrix(ligne.total)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr>
                    <th scope="row" colSpan={3}>
                      Total du panier
                    </th>
                    <td>{formaterPrix(panier.total)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>

            <Link className="bouton" to={chemins.livraison}>
              Passer la commande
            </Link>
          </>
        )}
      </div>
    </section>
  )
}

export default Panier
