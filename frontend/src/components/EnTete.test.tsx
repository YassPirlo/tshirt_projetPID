import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import EnTete from './EnTete'
import { PANIER_VIDE, type Panier } from '../apiPanier'
import { chemins } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { rendreAvecPanier } from '../test/rendre'

// Icône du panier dans l'en-tête (US8) : un bouton vers /panier, avec le
// nombre d'articles dans son nom et dans une pastille.

const troisArticles: Panier = {
  lignes: [
    {
      id: 12,
      produitId: 3,
      categorieId: 1,
      nom: 'T-shirt bleu',
      imageUrl: '/images/tshirt-bleu.svg',
      prixUnitaire: 21.99,
      quantite: 3,
      total: 65.97,
    },
  ],
  nombreArticles: 3,
  total: 65.97,
}

// GET /api/panier répond le panier donné
function simulerBack(panier: Panier) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify(panier), { status: 200 })),
  )
}

// L'en-tête sur « / », et une page « Mon panier » factice sur /panier
function afficher() {
  return rendreAvecPanier(
    <>
      <EnTete
        categories={[]}
        chargement={false}
        categorieActive={null}
        onChoisir={vi.fn()}
        onAccueil={vi.fn()}
        onCompte={vi.fn()}
        utilisateur={null}
        verificationSession={false}
        onInscription={vi.fn()}
        onDeconnexion={vi.fn()}
      />
      <Routes>
        <Route path="/" element={null} />
        <Route path={chemins.panier} element={<h1>Mon panier</h1>} />
      </Routes>
    </>,
  )
}

describe('Icône du panier dans l’en-tête (US8)', () => {
  it('annonce le nombre d’articles et l’affiche dans une pastille', async () => {
    simulerBack(troisArticles)
    afficher()

    const bouton = await screen.findByRole('button', {
      name: 'Panier, 3 articles',
    })
    expect(bouton).toHaveTextContent('3')
  })

  it('sans pastille quand le panier est vide', async () => {
    simulerBack(PANIER_VIDE)
    afficher()

    const bouton = await screen.findByRole('button', { name: 'Panier, vide' })
    // Seule l'icône (un dessin, sans texte) : pas de pastille « 0 »
    expect(bouton.textContent).toBe('')
  })

  it('ouvre la page Panier', async () => {
    simulerBack(troisArticles)
    afficher()

    await userEvent.click(
      await screen.findByRole('button', { name: 'Panier, 3 articles' }),
    )

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Mon panier' }),
    ).toBeInTheDocument()
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack(troisArticles)
    const { container } = afficher()
    await screen.findByRole('button', { name: 'Panier, 3 articles' })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
