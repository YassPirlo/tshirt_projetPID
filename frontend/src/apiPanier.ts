// Appels à l'API du panier (US8, US9).
//
// Toutes les routes du panier renvoient le panier complet, au format du
// contrat (onglet « Règles communes » des consignes du sprint 3). Le front
// ne calcule donc jamais un prix ni un total lui-même : il remplace son
// panier par celui que le serveur lui renvoie.

import { envoyer, lireJson } from './api'

export type LignePanier = {
  id: number
  produitId: number
  categorieId: number
  nom: string
  imageUrl: string
  prixUnitaire: number
  quantite: number
  total: number
}

export type Panier = {
  lignes: LignePanier[]
  nombreArticles: number
  total: number
}

// Panier de départ, et panier affiché si le serveur ne répond pas
export const PANIER_VIDE: Panier = { lignes: [], nombreArticles: 0, total: 0 }

// envoyer() renvoie null quand le serveur répond sans corps. Les routes du
// panier renvoient toujours un panier, mais on se protège quand même.
const ouVide = (panier: Panier | null) => panier ?? PANIER_VIDE

// GET /api/panier : le panier de la session (vide s'il n'existe pas encore)
export const getPanier = (signal?: AbortSignal) =>
  lireJson<Panier>('/api/panier', signal)

// POST /api/panier/lignes : ajoute un produit, ou augmente sa quantité de 1
// s'il est déjà dans le panier (US9). 404 si le produit n'existe pas.
export async function ajouterAuPanier(produitId: number): Promise<Panier> {
  return ouVide(
    await envoyer<Panier>('POST', '/api/panier/lignes', { produitId }),
  )
}

// PATCH /api/panier/lignes/{id} : nouvelle quantité, de 1 à 99 (US8)
export async function modifierQuantite(
  ligneId: number,
  quantite: number,
): Promise<Panier> {
  return ouVide(
    await envoyer<Panier>('PATCH', `/api/panier/lignes/${ligneId}`, {
      quantite,
    }),
  )
}

// DELETE /api/panier/lignes/{id} : retire le produit du panier (US8)
export async function retirerLigne(ligneId: number): Promise<Panier> {
  return ouVide(
    await envoyer<Panier>('DELETE', `/api/panier/lignes/${ligneId}`),
  )
}
