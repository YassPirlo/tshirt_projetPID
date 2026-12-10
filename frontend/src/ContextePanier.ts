// Le contexte du panier et son hook de lecture (US8, US9).
//
// Même découpage que pour la connexion (ContexteAuth.ts et
// FournisseurAuth.tsx) : ce fichier ne contient aucun composant, le
// fournisseur est dans FournisseurPanier.tsx. ESLint l'impose, pour que le
// rechargement à chaud de React fonctionne.
//
// POURQUOI UN CONTEXTE ?
// Plusieurs endroits éloignés ont besoin du panier : l'icône de l'en-tête
// (nombre d'articles), la fiche produit (bouton « Ajouter au panier »), la
// page Panier et la page Livraison de Lauryne (panier vide ou non).

import { createContext, useContext } from 'react'
import type { Panier } from './apiPanier'

export type ValeurContextePanier = {
  // Toujours un panier : vide au départ, jamais null
  panier: Panier
  // true pendant le premier chargement du panier
  chargement: boolean
  // Message si le panier n'a pas pu être chargé, sinon null
  erreur: string | null
  // Relit le panier sur le serveur. À appeler après une connexion ou une
  // inscription : le panier du visiteur vient d'être rattaché au compte.
  rafraichirPanier: () => Promise<void>
  // Les trois actions envoient la demande au serveur, puis remplacent le
  // panier par celui qu'il renvoie, et le rendent aussi (la page Panier
  // s'en sert pour annoncer le nouveau total). Elles lèvent une erreur si
  // le serveur refuse : c'est à la page de l'afficher.
  ajouter: (produitId: number) => Promise<Panier>
  modifier: (ligneId: number, quantite: number) => Promise<Panier>
  retirer: (ligneId: number) => Promise<Panier>
}

export const ContextePanier = createContext<ValeurContextePanier | null>(null)

// Raccourci utilisé par les composants : const { panier } = usePanier()
export function usePanier() {
  const valeur = useContext(ContextePanier)
  if (valeur === null) {
    throw new Error('usePanier doit être utilisé dans un FournisseurPanier')
  }
  return valeur
}
