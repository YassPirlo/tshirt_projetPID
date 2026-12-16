import { screen, waitFor, within } from '@testing-library/react'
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

// Faux back complet pour les boutons « − », « + » et « Retirer » :
// GET répond le panier de départ, PATCH et DELETE la réponse donnée
// (ou une erreur 500 si aucune n'est donnée).
function simulerBackActions(
  depart: TypePanier,
  reponses: { modification?: TypePanier; retrait?: TypePanier },
) {
  const faux = vi.fn(async (_url: string, options?: RequestInit) => {
    const methode = options?.method ?? 'GET'
    const reponse =
      methode === 'PATCH'
        ? reponses.modification
        : methode === 'DELETE'
          ? reponses.retrait
          : depart
    return reponse
      ? new Response(JSON.stringify(reponse), { status: 200 })
      : new Response('{}', { status: 500 })
  })
  vi.stubGlobal('fetch', faux)
  return faux
}

// Le T-shirt bleu passe de 2 à 3
const apresPlus: TypePanier = {
  lignes: [
    { ...deuxProduits.lignes[0], quantite: 3, total: 65.97 },
    deuxProduits.lignes[1],
  ],
  nombreArticles: 4,
  total: 90.96,
}

// Le T-shirt bleu est retiré
const apresRetrait: TypePanier = {
  lignes: [deuxProduits.lignes[1]],
  nombreArticles: 1,
  total: 24.99,
}

// La zone cachée qui annonce les changements aux lecteurs d'écran
const annonce = (container: HTMLElement) =>
  container.querySelector('[aria-live="polite"]') as HTMLElement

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

  // En haut avec le total, et en bas après la liste : pas besoin de
  // remonter une longue liste pour commander
  it('propose de passer la commande en haut et en bas de la liste', async () => {
    simulerBack(deuxProduits)
    afficher()

    const liens = await screen.findAllByRole('link', { name: 'Passer la commande' })
    expect(liens).toHaveLength(2)
    for (const lien of liens) expect(lien).toHaveAttribute('href', chemins.livraison)
  })

  it('affiche le total en haut et son détail en bas', async () => {
    simulerBack(deuxProduits)
    afficher()

    expect(texte(await screen.findByText(/Total de votre panier/))).toContain('68,97 €')
    const resume = screen.getByRole('region', { name: 'Récapitulatif' })
    expect(texte(resume)).toContain('Articles (3)')
    expect(texte(resume)).toContain('Calculée à l’étape suivante')
    expect(texte(resume)).toContain('68,97 €')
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

describe('Modifier la quantité et retirer un produit (US8)', () => {
  it('chaque bouton a un nom accessible complet', async () => {
    simulerBack(deuxProduits)
    afficher()

    expect(
      await screen.findByRole('button', {
        name: 'Diminuer la quantité de T-shirt bleu',
      }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', {
        name: 'Augmenter la quantité de T-shirt bleu',
      }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: 'Retirer T-shirt bleu du panier' }),
    ).toBeInTheDocument()
  })

  it('« + » envoie la nouvelle quantité et annonce le nouveau total', async () => {
    const faux = simulerBackActions(deuxProduits, { modification: apresPlus })
    const { container } = afficher()

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Augmenter la quantité de T-shirt bleu',
      }),
    )

    await waitFor(() =>
      expect(texte(annonce(container))).toBe(
        'T-shirt bleu : quantité 3. Total du panier : 90,96 €.',
      ),
    )
    const appel = faux.mock.calls.find(
      ([, options]) => options?.method === 'PATCH',
    )
    expect(appel?.[0]).toBe('/api/panier/lignes/12')
    expect(JSON.parse(String(appel?.[1]?.body))).toEqual({ quantite: 3 })

    // Le tableau affiche les valeurs renvoyées par le serveur
    const total = screen.getByRole('rowheader', { name: 'Total du panier' })
    expect(texte(total.closest('tr')!)).toContain('90,96 €')
  })

  it('« − » ne descend pas sous 1 : il faut utiliser « Retirer »', async () => {
    const faux = simulerBackActions(deuxProduits, {})
    afficher()

    // Le T-shirt gris slim est en 1 exemplaire
    const moins = await screen.findByRole('button', {
      name: 'Diminuer la quantité de T-shirt gris slim',
    })
    expect(moins).toHaveAttribute('aria-disabled', 'true')

    await userEvent.click(moins)
    expect(
      faux.mock.calls.some(([, options]) => options?.method === 'PATCH'),
    ).toBe(false)
  })

  it('« Retirer » enlève la ligne et garde le focus dans le tableau', async () => {
    const faux = simulerBackActions(deuxProduits, { retrait: apresRetrait })
    const { container } = afficher()

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Retirer T-shirt bleu du panier',
      }),
    )

    // La ligne a disparu, le focus est sur la ligne qui a pris sa place
    const suivant = await screen.findByRole('button', {
      name: 'Retirer T-shirt gris slim du panier',
    })
    await waitFor(() => expect(suivant).toHaveFocus())
    expect(screen.queryByText('T-shirt bleu')).not.toBeInTheDocument()
    expect(texte(annonce(container))).toBe(
      'T-shirt bleu retiré du panier. Total du panier : 24,99 €.',
    )

    const appel = faux.mock.calls.find(
      ([, options]) => options?.method === 'DELETE',
    )
    expect(appel?.[0]).toBe('/api/panier/lignes/12')
  })

  it('retirer le dernier produit met le focus sur « Continuer mes achats »', async () => {
    const unProduit: TypePanier = apresRetrait
    simulerBackActions(unProduit, { retrait: PANIER_VIDE })
    const { container } = afficher()

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Retirer T-shirt gris slim du panier',
      }),
    )

    const continuer = await screen.findByRole('button', {
      name: 'Continuer mes achats',
    })
    await waitFor(() => expect(continuer).toHaveFocus())
    expect(texte(annonce(container))).toBe(
      'T-shirt gris slim retiré du panier. Votre panier est vide.',
    )
  })

  it('affiche une erreur en role="alert" si le serveur refuse', async () => {
    simulerBackActions(deuxProduits, {})
    afficher()

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Augmenter la quantité de T-shirt bleu',
      }),
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Impossible de modifier la quantité.',
    )
    // Le panier affiché ne change pas
    const total = screen.getByRole('rowheader', { name: 'Total du panier' })
    expect(texte(total.closest('tr')!)).toContain('68,97 €')
  })

  it('ne présente aucun problème d’accessibilité après une action', async () => {
    simulerBackActions(deuxProduits, { modification: apresPlus })
    const { container } = afficher()

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Augmenter la quantité de T-shirt bleu',
      }),
    )
    await waitFor(() => expect(texte(annonce(container))).not.toBe(''))

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
