import { screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { rendreApp } from './test/rendre'
import { problemesAccessibilite } from './test/accessibilite'
import { chemins } from './chemins'

// Socle du sprint 3 : les 6 adresses du panier, de la livraison et du
// paiement existent dès le premier jour, avec une page provisoire.
// Quand une page est écrite, ce test doit continuer à passer : le titre
// de niveau 1 reste le même (adaptez-le ici si vous le changez).

function demarrerFauxBack() {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string) =>
      url === '/api/categories'
        ? new Response('[]', { status: 200 })
        : new Response('{}', { status: 401 }),
    ),
  )
}

const pages = [
  { adresse: chemins.panier, titre: 'Mon panier', onglet: 'Mon panier | FACE' },
  { adresse: chemins.livraison, titre: 'Livraison', onglet: 'Livraison | FACE' },
  { adresse: chemins.mesCommandes, titre: 'Mes commandes', onglet: 'Mes commandes | FACE' },
  { adresse: chemins.commande(41), titre: 'Commande n° 41', onglet: 'Commande n° 41 | FACE' },
  {
    adresse: chemins.paiement(41),
    titre: 'Paiement de la commande n° 41',
    onglet: 'Paiement | FACE',
  },
  {
    adresse: chemins.confirmation(41),
    titre: 'Confirmation de la commande n° 41',
    onglet: 'Confirmation de commande | FACE',
  },
]

describe('Pages du sprint 3', () => {
  beforeEach(() => {
    window.scrollTo = vi.fn()
    demarrerFauxBack()
  })

  it.each(pages)('$adresse affiche sa page', async ({ adresse, titre, onglet }) => {
    rendreApp(adresse)

    // waitFor plutôt que findByRole : certaines pages affichent d'abord
    // « Chargement… » sous le même titre, puis un autre bloc (connexion
    // demandée au visiteur) avec un nouveau titre identique.
    await waitFor(() =>
      expect(screen.getByRole('heading', { level: 1, name: titre })).toBeInTheDocument(),
    )
    expect(document.title).toBe(onglet)
  })

  it.each(['/commandes/abc', '/commandes/abc/paiement', '/commandes/1.5/confirmation'])(
    '%s est une page introuvable',
    async (adresse) => {
      rendreApp(adresse)

      expect(
        await screen.findByRole('heading', { level: 1, name: 'Page introuvable' }),
      ).toBeInTheDocument()
    },
  )

  it('les pages provisoires ne présentent aucun problème d’accessibilité', async () => {
    const { container } = rendreApp(chemins.paiement(41))
    await screen.findByRole('heading', { level: 1, name: /Paiement/ })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
