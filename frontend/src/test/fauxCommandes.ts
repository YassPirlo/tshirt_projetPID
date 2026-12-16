// Données et faux back communs aux tests des pages Livraison,
// Récapitulatif, Mes commandes et Confirmation (US10, US11).

import { vi } from 'vitest'
import type { Commande } from '../apiCommande'

export const MEMBRE = {
  id: 7,
  email: 'lauryne@example.be',
  nom: 'Test',
  prenom: 'Lauryne',
  adresse: 'Rue de la Gare 12',
  codePostal: '4020',
  ville: 'Liège',
  pays: 'BE',
}

export const PANIER = {
  lignes: [
    {
      id: 1,
      produitId: 3,
      categorieId: 1,
      nom: 'T-shirt Pirlo',
      imageUrl: '',
      prixUnitaire: 25,
      quantite: 2,
      total: 50,
    },
  ],
  nombreArticles: 2,
  total: 50,
}

export const PANIER_VIDE = { lignes: [], nombreArticles: 0, total: 0 }

export const TRANSPORTEURS = [
  { code: 'BPOST_DOMICILE', nom: 'bpost à domicile', frais: 4.95, delai: '2 à 3 jours ouvrables' },
  { code: 'POINT_RELAIS', nom: 'Point relais bpost', frais: 3.5, delai: '2 à 4 jours ouvrables' },
  { code: 'RETRAIT', nom: 'Retrait en magasin', frais: 0, delai: 'dès le lendemain' },
]

export function commande(modifs: Partial<Commande> = {}): Commande {
  return {
    id: 41,
    date: '2026-12-08T14:32:00',
    statut: 'EN_ATTENTE_PAIEMENT',
    lignes: [{ nom: 'T-shirt Pirlo', prixUnitaire: 25, quantite: 2, total: 50 }],
    sousTotal: 50,
    transporteur: { code: 'POINT_RELAIS', nom: 'Point relais bpost' },
    fraisPort: 3.5,
    total: 53.5,
    adresseLivraison: {
      prenom: 'Lauryne',
      nom: 'Test',
      email: 'lauryne@example.be',
      adresse: 'Rue de la Gare 12',
      codePostal: '4020',
      ville: 'Liège',
      pays: 'BE',
    },
    moyenPaiement: null,
    ...modifs,
  }
}

type Reponse = { statut: number; corps: unknown }
type Routes = Record<string, Reponse>

// Faux back : la clé est « MÉTHODE chemin » (« GET /api/commandes/41 »).
// Par défaut : personne de connecté, panier rempli, localités de 4020.
export function simulerBack(routes: Routes = {}) {
  const parDefaut: Routes = {
    'GET /api/profil': { statut: 401, corps: {} },
    'GET /api/panier': { statut: 200, corps: PANIER },
    'GET /api/livraison/transporteurs': { statut: 200, corps: TRANSPORTEURS },
    'GET /api/localites?codePostal=4020': { statut: 200, corps: ['Liège'] },
  }
  const toutes = { ...parDefaut, ...routes }
  const faux = vi.fn(async (url: string, options?: RequestInit) => {
    const cle = `${options?.method ?? 'GET'} ${url}`
    const r = toutes[cle] ?? { statut: 404, corps: {} }
    return new Response(JSON.stringify(r.corps), { status: r.statut })
  })
  vi.stubGlobal('fetch', faux)
  return faux
}
