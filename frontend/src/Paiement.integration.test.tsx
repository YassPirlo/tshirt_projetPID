import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { chemins } from './chemins'
import { problemesAccessibilite } from './test/accessibilite'
import { rendreApp } from './test/rendre'

// Étape 12 (US10) : le paiement dans l'application complète (en-tête,
// routes, panier partagé). Faux back avec un état : le panier contient un
// article, et il est vide une fois la commande payée.

const UN_ARTICLE = {
  lignes: [
    {
      id: 12,
      produitId: 3,
      categorieId: 1,
      nom: 'T-shirt bleu',
      imageUrl: '/images/tshirt-bleu.svg',
      prixUnitaire: 21.99,
      quantite: 1,
      total: 21.99,
    },
  ],
  nombreArticles: 1,
  total: 21.99,
}
const VIDE = { lignes: [], nombreArticles: 0, total: 0 }
const COMMANDE = { id: 41, statut: 'EN_ATTENTE_PAIEMENT', total: 21.99, moyenPaiement: null }

function demarrerFauxBack() {
  let payee = false
  const faux = vi.fn(async (url: string, options?: RequestInit) => {
    const json = (corps: unknown, status = 200) =>
      new Response(JSON.stringify(corps), { status })
    if (url === '/api/categories') return json([])
    if (url === '/api/panier') return json(payee ? VIDE : UN_ARTICLE)
    if (url === '/api/commandes/41/paiement' && options?.method === 'POST') {
      payee = true
      return json({ clientSecret: null, commande: { ...COMMANDE, statut: 'PAYEE' } })
    }
    // Personne de connecté (GET /api/profil)
    return json({}, 401)
  })
  vi.stubGlobal('fetch', faux)
  return faux
}

describe('Paiement dans l’application', () => {
  beforeEach(() => {
    window.scrollTo = vi.fn()
  })

  it('après un paiement simulé, ouvre la confirmation et vide la pastille du panier', async () => {
    const faux = demarrerFauxBack()
    rendreApp(chemins.paiement(41))

    expect(await screen.findByRole('button', { name: 'Panier, 1 article' })).toBeInTheDocument()
    expect(document.title).toBe('Paiement | FACE')

    const utilisateur = userEvent.setup()
    await utilisateur.click(screen.getByRole('radio', { name: 'Paysafecard' }))
    await utilisateur.click(screen.getByRole('button', { name: 'Continuer' }))

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Confirmation de la commande n° 41' }),
    ).toBeInTheDocument()
    expect(window.location.pathname).toBe('/commandes/41/confirmation')
    expect(document.title).toBe('Confirmation de commande | FACE')
    expect(await screen.findByRole('button', { name: /^Panier, vide/ })).toBeInTheDocument()
    // Stripe n'a jamais été sollicité pour un moyen simulé
    expect(faux.mock.calls.some(([url]) => url.includes('stripe'))).toBe(false)
  })

  it('la page Paiement dans le site complet ne présente aucun problème d’accessibilité', async () => {
    demarrerFauxBack()
    const { container } = rendreApp(chemins.paiement(41))
    await screen.findByRole('group', { name: 'Moyen de paiement' })

    // Page entière : tout le contenu doit être dans une zone (header, main…)
    expect(await problemesAccessibilite(container, { pageEntiere: true })).toEqual([])
  })
})
