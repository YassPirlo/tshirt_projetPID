// Composant qui fournit le panier à toute l'application (US8, US9).
// Le contexte et le hook usePanier sont dans ContextePanier.ts.
//
// Le panier vit côté serveur (dans la session du visiteur, ou dans son
// compte s'il est connecté). Ce composant n'en garde qu'une copie : au
// démarrage il la demande au serveur, et après chaque action il la
// remplace par celle que le serveur renvoie. Aucun prix ni total n'est
// calculé ici.

import { useCallback, useEffect, useState, type ReactNode } from 'react'
import {
  ajouterAuPanier,
  getPanier,
  modifierQuantite,
  PANIER_VIDE,
  retirerLigne,
  type Panier,
} from './apiPanier'
import { ContextePanier } from './ContextePanier'

export function FournisseurPanier({ children }: { children: ReactNode }) {
  const [panier, setPanier] = useState<Panier>(PANIER_VIDE)
  const [chargement, setChargement] = useState(true)
  const [erreur, setErreur] = useState<string | null>(null)

  const rafraichirPanier = useCallback(async () => {
    try {
      setPanier(await getPanier())
      setErreur(null)
    } catch {
      // Panier illisible (serveur arrêté…) : on garde le panier affiché et
      // on le signale. La page Panier propose alors de réessayer.
      setErreur('Impossible de charger votre panier.')
    }
  }, [])

  // Au démarrage, comme FournisseurAuth pour le compte : après un F5, le
  // front a tout oublié, mais le serveur a gardé le panier dans la session.
  useEffect(() => {
    const controleur = new AbortController()

    getPanier(controleur.signal)
      .then((donnees) => setPanier(donnees))
      .catch(() => {
        if (!controleur.signal.aborted)
          setErreur('Impossible de charger votre panier.')
      })
      .finally(() => {
        if (!controleur.signal.aborted) setChargement(false)
      })

    return () => controleur.abort()
  }, [])

  const ajouter = useCallback(async (produitId: number) => {
    setPanier(await ajouterAuPanier(produitId))
    setErreur(null)
  }, [])

  const modifier = useCallback(async (ligneId: number, quantite: number) => {
    setPanier(await modifierQuantite(ligneId, quantite))
    setErreur(null)
  }, [])

  const retirer = useCallback(async (ligneId: number) => {
    setPanier(await retirerLigne(ligneId))
    setErreur(null)
  }, [])

  return (
    <ContextePanier.Provider
      value={{
        panier,
        chargement,
        erreur,
        rafraichirPanier,
        ajouter,
        modifier,
        retirer,
      }}
    >
      {children}
    </ContextePanier.Provider>
  )
}
