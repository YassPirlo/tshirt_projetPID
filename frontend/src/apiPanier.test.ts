import { describe, expect, it, vi } from 'vitest'
import {
  ajouterAuPanier,
  getPanier,
  modifierQuantite,
  PANIER_VIDE,
  retirerLigne,
  type Panier,
} from './apiPanier'

// Faux panier au format du contrat (consignes du sprint 3)
const unPanier: Panier = {
  lignes: [
    {
      id: 12,
      produitId: 3,
      categorieId: 1,
      nom: 'T-shirt bleu',
      imageUrl: '/images/tshirt-bleu.svg',
      prixUnitaire: 21.99,
      quantite: 2,
      total: 43.98,
    },
  ],
  nombreArticles: 2,
  total: 43.98,
}

// Faux fetch : une nouvelle réponse à chaque appel (le corps d'une
// Response ne se lit qu'une fois)
function simulerFetch(corps: unknown, status = 200) {
  const faux = vi.fn(
    async () => new Response(JSON.stringify(corps), { status }),
  )
  vi.stubGlobal('fetch', faux)
  return faux
}

// Méthode, adresse et corps JSON du premier appel à fetch
function premierAppel(faux: ReturnType<typeof simulerFetch>) {
  const [url, options] = faux.mock.calls[0] as unknown as [string, RequestInit]
  return {
    url,
    methode: options?.method ?? 'GET',
    corps: options?.body ? JSON.parse(options.body as string) : undefined,
  }
}

describe('apiPanier', () => {
  it('lit le panier avec GET /api/panier', async () => {
    const faux = simulerFetch(unPanier)

    expect(await getPanier()).toEqual(unPanier)
    expect(premierAppel(faux)).toMatchObject({
      url: '/api/panier',
      methode: 'GET',
    })
  })

  it('ajoute un produit avec POST /api/panier/lignes', async () => {
    const faux = simulerFetch(unPanier, 201)

    expect(await ajouterAuPanier(3)).toEqual(unPanier)
    expect(premierAppel(faux)).toEqual({
      url: '/api/panier/lignes',
      methode: 'POST',
      corps: { produitId: 3 },
    })
  })

  it('modifie la quantité avec PATCH /api/panier/lignes/{id}', async () => {
    const faux = simulerFetch(unPanier)

    await modifierQuantite(12, 2)
    expect(premierAppel(faux)).toEqual({
      url: '/api/panier/lignes/12',
      methode: 'PATCH',
      corps: { quantite: 2 },
    })
  })

  it('retire une ligne avec DELETE /api/panier/lignes/{id}', async () => {
    const faux = simulerFetch(PANIER_VIDE)

    expect(await retirerLigne(12)).toEqual(PANIER_VIDE)
    expect(premierAppel(faux)).toMatchObject({
      url: '/api/panier/lignes/12',
      methode: 'DELETE',
    })
  })

  it('transmet l’erreur du serveur (produit inconnu : 404)', async () => {
    simulerFetch({ message: 'Produit introuvable' }, 404)

    await expect(ajouterAuPanier(999)).rejects.toMatchObject({ statut: 404 })
  })
})
