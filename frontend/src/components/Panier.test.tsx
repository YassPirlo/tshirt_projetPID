import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import Panier from './Panier'
import { PANIER_VIDE, type Panier as TypePanier } from '../apiPanier'
import { chemins } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { rendreAvecPanier } from '../test/rendre'

// Faux panier au format du contrat, en attendant le back de Yassine
const deuxProduits: TypePanier = {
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
    {
      id: 13,
      produitId: 4,
      categorieId: 2,
      nom: 'T-shirt gris slim',
      imageUrl: '/images/tshirt-gris.svg',
      prixUnitaire: 24.99,
      quantite: 1,
      total: 24.99,
    },
  ],
  nombreArticles: 3,
  total: 68.97,
}

// Faux back : GET /api/panier répond le panier donné, ou une erreur
function simulerBack(panier: TypePanier | null) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      panier
        ? new Response(JSON.stringify(panier), { status: 200 })
        : new Response('{}', { status: 500 }),
    ),
  )
}

function afficher() {
  const onAccueil = vi.fn()
  const rendu = rendreAvecPanier(<Panier onAccueil={onAccueil} />)
  return { onAccueil, ...rendu }
}

// Intl écrit une espace insécable avant « € » : on la normalise
const texte = (element: HTMLElement) =>
  element.textContent?.replace(/\s/g, ' ')

describe('Panier (US8)', () => {
  it('affiche un tableau avec une ligne par produit', async () => {
    simulerBack(deuxProduits)
    afficher()

    const tableau = await screen.findByRole('table', {
      name: /Contenu du panier : 3 articles/,
    })
    const lignes = within(tableau).getAllByRole('row')
    // En-têtes + 2 produits + total
    expect(lignes).toHaveLength(4)

    expect(
      within(tableau).getByRole('columnheader', { name: 'Quantité' }),
    ).toBeInTheDocument()
    expect(texte(lignes[1])).toContain('T-shirt bleu')
    expect(texte(lignes[1])).toContain('21,99 €')
    expect(texte(lignes[1])).toContain('43,98 €')
  })

  it('affiche le total du panier calculé par le serveur', async () => {
    simulerBack(deuxProduits)
    afficher()

    const total = await screen.findByRole('rowheader', {
      name: 'Total du panier',
    })
    expect(texte(total.closest('tr')!)).toContain('68,97 €')
  })

  it('le nom du produit ouvre sa fiche', async () => {
    simulerBack(deuxProduits)
    afficher()

    expect(
      await screen.findByRole('link', { name: 'T-shirt gris slim' }),
    ).toHaveAttribute('href', chemins.produit(2, 4))
  })

  it('propose de passer la commande', async () => {
    simulerBack(deuxProduits)
    afficher()

    expect(
      await screen.findByRole('link', { name: 'Passer la commande' }),
    ).toHaveAttribute('href', chemins.livraison)
  })

  it('affiche un message si le panier est vide', async () => {
    simulerBack(PANIER_VIDE)
    const { onAccueil } = afficher()

    expect(
      await screen.findByText('Votre panier est vide.'),
    ).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()

    await userEvent.click(
      screen.getByRole('button', { name: 'Continuer mes achats' }),
    )
    expect(onAccueil).toHaveBeenCalledOnce()
  })

  it('affiche une erreur et propose de réessayer si le serveur échoue', async () => {
    simulerBack(null)
    afficher()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Impossible de charger votre panier.',
    )

    // Le serveur répond à nouveau : « Réessayer » affiche le panier
    simulerBack(deuxProduits)
    await userEvent.click(screen.getByRole('button', { name: 'Réessayer' }))
    expect(await screen.findByRole('table')).toBeInTheDocument()
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack(deuxProduits)
    const { container } = afficher()
    await screen.findByRole('table')

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
