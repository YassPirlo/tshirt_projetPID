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
// Semaine 2 : boutons « − », « + » et « Retirer » sur chaque ligne.
// - Chaque bouton a un nom complet (« Diminuer la quantité de T-shirt
//   bleu ») : sans lui, un lecteur d'écran n'entendrait que « moins ».
// - Après chaque action, une ligne cachée (aria-live) annonce seulement le
//   changement et le nouveau total, et non tout le tableau.
// - Quand une ligne disparaît, le focus va sur la ligne suivante (ou sur
//   « Continuer mes achats » si le panier est vide), au lieu de se perdre.
//
// Mise en page : le total et « Passer la commande » en haut, une ligne
// pleine largeur par article, puis le détail du total et de nouveau
// « Passer la commande » en bas, pour ne pas avoir à remonter. Les
// en-têtes et le total du tableau sont cachés à l'écran mais lus par les
// lecteurs d'écran.

import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { formaterPrix } from '../api'
import type { LignePanier } from '../apiPanier'
import { chemins } from '../chemins'
import { usePanier } from '../ContextePanier'

// Quantité autorisée par le back pour une ligne
const QUANTITE_MIN = 1
const QUANTITE_MAX = 99

type Props = {
  onAccueil: () => void
}

function Panier({ onAccueil }: Props) {
  const { panier, chargement, erreur, rafraichirPanier, modifier, retirer } =
    usePanier()
  const vide = panier.lignes.length === 0

  // Ligne en cours de modification : ses boutons (et ceux des autres) ne
  // répondent plus jusqu'à la réponse du serveur, pour éviter les doubles
  // clics. aria-disabled et non disabled : un bouton désactivé perdrait le
  // focus du clavier.
  const [enCours, setEnCours] = useState<number | null>(null)
  const [erreurAction, setErreurAction] = useState<string | null>(null)
  // Texte lu par les lecteurs d'écran après une action
  const [annonce, setAnnonce] = useState('')

  // Pour remettre le focus après la disparition d'une ligne
  const boutonsRetirer = useRef(new Map<number, HTMLButtonElement>())
  const boutonContinuer = useRef<HTMLButtonElement>(null)
  // Position de la ligne retirée, en attendant l'affichage du nouveau panier
  const focusApres = useRef<number | null>(null)

  useEffect(() => {
    if (focusApres.current === null) return
    const position = focusApres.current
    focusApres.current = null
    if (panier.lignes.length === 0) {
      boutonContinuer.current?.focus()
      return
    }
    // La ligne qui a pris la place de celle retirée, ou la dernière
    const suivante =
      panier.lignes[Math.min(position, panier.lignes.length - 1)]
    boutonsRetirer.current.get(suivante.id)?.focus()
  }, [panier])

  const changerQuantite = async (ligne: LignePanier, quantite: number) => {
    if (enCours !== null) return
    if (quantite < QUANTITE_MIN || quantite > QUANTITE_MAX) return
    setEnCours(ligne.id)
    setErreurAction(null)
    try {
      const nouveau = await modifier(ligne.id, quantite)
      const modifiee = nouveau.lignes.find((l) => l.id === ligne.id)
      setAnnonce(
        `${ligne.nom} : quantité ${modifiee?.quantite ?? quantite}. ` +
          `Total du panier : ${formaterPrix(nouveau.total)}.`,
      )
    } catch {
      setErreurAction(
        'Impossible de modifier la quantité. Vérifiez votre connexion, puis réessayez.',
      )
    } finally {
      setEnCours(null)
    }
  }

  const retirerProduit = async (ligne: LignePanier, position: number) => {
    if (enCours !== null) return
    setEnCours(ligne.id)
    setErreurAction(null)
    focusApres.current = position
    try {
      const nouveau = await retirer(ligne.id)
      setAnnonce(
        `${ligne.nom} retiré du panier. ` +
          (nouveau.lignes.length === 0
            ? 'Votre panier est vide.'
            : `Total du panier : ${formaterPrix(nouveau.total)}.`),
      )
    } catch {
      focusApres.current = null
      setErreurAction(
        'Impossible de retirer ce produit. Vérifiez votre connexion, puis réessayez.',
      )
    } finally {
      setEnCours(null)
    }
  }

  return (
    <section className="page-texte page-panier" aria-labelledby="titre-panier">
      <h1 id="titre-panier">Mon panier</h1>

      {/* Toujours présente, même vide : un lecteur d'écran ne lit une zone
          aria-live que si elle existait avant le changement */}
      <p className="visuellement-cache" aria-live="polite" aria-atomic="true">
        {annonce}
      </p>

      <div>
        {chargement && <p>Chargement du panier…</p>}

        {!chargement && erreur && (
          <div className="message message--erreur panier-message" role="alert">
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
          <div className="message panier-message">
            <p>Votre panier est vide.</p>
            <button
              type="button"
              className="bouton"
              onClick={onAccueil}
              ref={boutonContinuer}
            >
              Continuer mes achats
            </button>
          </div>
        )}

        {!chargement && !erreur && !vide && (
          <>
            {erreurAction && (
              <p className="message message--erreur" role="alert">
                {erreurAction}
              </p>
            )}

            {/* En haut : le total et l'action, sans avoir à descendre */}
            <div className="panier-entete">
              <p className="panier-entete-total">
                Total de votre panier :{' '}
                <span className="panier-montant">
                  {formaterPrix(panier.total)}
                </span>
              </p>
              <p className="panier-entete-note">
                Livraison calculée à l’étape suivante
              </p>
              <Link className="bouton" to={chemins.livraison}>
                Passer la commande
              </Link>
            </div>

            <div className="tableau-defilant panier-articles">
              <table>
                <caption className="visuellement-cache">
                  Contenu du panier : {panier.nombreArticles}{' '}
                  {panier.nombreArticles > 1 ? 'articles' : 'article'}
                </caption>
                {/* En-têtes cachés à l'écran (chaque ligne se comprend
                    seule), mais lus par les lecteurs d'écran */}
                <thead className="visuellement-cache">
                  <tr>
                    <th scope="col">Produit</th>
                    <th scope="col">Quantité</th>
                    <th scope="col">Total</th>
                  </tr>
                </thead>
                <tbody>
                  {panier.lignes.map((ligne, position) => (
                    <tr key={ligne.id}>
                      <td className="panier-cellule-produit">
                        <div className="panier-produit">
                          {/* alt vide : le nom du produit est juste à côté,
                              le lecteur d'écran ne le lirait pas deux fois */}
                          <img
                            className="panier-produit-image"
                            src={ligne.imageUrl}
                            alt=""
                            width={160}
                            height={160}
                          />
                          <div className="panier-produit-infos">
                            <Link
                              className="panier-produit-nom"
                              to={chemins.produit(
                                ligne.categorieId,
                                ligne.produitId,
                              )}
                            >
                              {ligne.nom}
                            </Link>
                            <p className="panier-produit-prix">
                              {formaterPrix(ligne.prixUnitaire)} l’unité
                            </p>
                          </div>
                        </div>
                      </td>
                      <td className="panier-cellule-quantite">
                        {/* Un seul bloc « − 2 + » : on voit que les trois
                            vont ensemble */}
                        <div className="panier-quantite">
                          <button
                            type="button"
                            aria-label={`Diminuer la quantité de ${ligne.nom}`}
                            aria-disabled={
                              enCours !== null ||
                              ligne.quantite <= QUANTITE_MIN
                            }
                            onClick={() =>
                              changerQuantite(ligne, ligne.quantite - 1)
                            }
                          >
                            −
                          </button>
                          <span className="panier-quantite-valeur">
                            {ligne.quantite}
                          </span>
                          <button
                            type="button"
                            aria-label={`Augmenter la quantité de ${ligne.nom}`}
                            aria-disabled={
                              enCours !== null ||
                              ligne.quantite >= QUANTITE_MAX
                            }
                            onClick={() =>
                              changerQuantite(ligne, ligne.quantite + 1)
                            }
                          >
                            +
                          </button>
                        </div>
                      </td>
                      <td className="panier-cellule-total">
                        <p className="panier-ligne-total">
                          {formaterPrix(ligne.total)}
                        </p>
                        <button
                          type="button"
                          className="panier-retirer"
                          aria-label={`Retirer ${ligne.nom} du panier`}
                          aria-disabled={enCours !== null}
                          onClick={() => retirerProduit(ligne, position)}
                          ref={(bouton) => {
                            if (bouton)
                              boutonsRetirer.current.set(ligne.id, bouton)
                            else boutonsRetirer.current.delete(ligne.id)
                          }}
                        >
                          Retirer
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
                {/* Le total reste dans le tableau pour les lecteurs
                    d'écran ; à l'écran, il est dans le récapitulatif */}
                <tfoot className="visuellement-cache">
                  <tr>
                    <th scope="row" colSpan={2}>
                      Total du panier
                    </th>
                    <td>{formaterPrix(panier.total)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>

            {/* En bas : le détail du total, puis la même action */}
            <section className="panier-resume" aria-labelledby="titre-resume">
              <h2 id="titre-resume" className="visuellement-cache">
                Récapitulatif
              </h2>
              <dl className="panier-resume-lignes">
                <div>
                  <dt>Articles ({panier.nombreArticles})</dt>
                  <dd>{formaterPrix(panier.total)}</dd>
                </div>
                <div>
                  <dt>Livraison</dt>
                  <dd>Calculée à l’étape suivante</dd>
                </div>
                <div>
                  <dt>TVA</dt>
                  <dd>Comprise dans les prix</dd>
                </div>
              </dl>
              <p className="panier-resume-total">
                <span>Total</span>
                <span className="panier-montant">
                  {formaterPrix(panier.total)}
                </span>
              </p>
              <div className="panier-resume-actions">
                <button type="button" className="lien" onClick={onAccueil}>
                  Continuer mes achats
                </button>
                <Link className="bouton" to={chemins.livraison}>
                  Passer la commande
                </Link>
              </div>
            </section>
          </>
        )}
      </div>
    </section>
  )
}

export default Panier
