import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import FicheProduit from './FicheProduit'
import { PANIER_VIDE, type Panier } from '../apiPanier'
import { chemins } from '../chemins'
import { classiques, tshirtNoir } from '../test/donnees'
import { problemesAccessibilite } from '../test/accessibilite'
import { rendreAvecPanier } from '../test/rendre'

// FicheProduit utilise usePanier() et useNavigate() pour le bouton
// « Ajouter au panier » (US9) : on l'affiche donc avec le fournisseur du
// panier et un routeur, via rendreAvecPanier().
const render = rendreAvecPanier

// Le panier renvoyé par le back après l'ajout du T-shirt noir
const panierAvecTshirtNoir: Panier = {
  lignes: [
    {
      id: 1,
      produitId: 2,
      categorieId: 2,
      nom: 'T-shirt noir',
      imageUrl: '/images/tshirt-noir.svg',
      prixUnitaire: 19.99,
      quantite: 1,
      total: 19.99,
    },
  ],
  nombreArticles: 1,
  total: 19.99,
}

// Faux back du panier. GET /api/panier : panier vide (lu au démarrage par
// FournisseurPanier). POST /api/panier/lignes : la réponse donnée.
function simulerBack(reponseAjout: () => Promise<Response>) {
  const faux = vi.fn(async (url: string, options?: RequestInit) =>
    url === '/api/panier/lignes' && options?.method === 'POST'
      ? reponseAjout()
      : new Response(JSON.stringify(PANIER_VIDE), { status: 200 }),
  )
  vi.stubGlobal('fetch', faux)
  return faux
}

const ajoutReussi = async () =>
  new Response(JSON.stringify(panierAvecTshirtNoir), { status: 201 })

// La fiche sur « / », et une page « Mon panier » factice sur /panier pour
// vérifier que le bouton l'ouvre bien après l'ajout
function afficherFicheEtPanier() {
  return render(
    <Routes>
      <Route
        path="/"
        element={
          <FicheProduit
            categorie={classiques}
            produit={tshirtNoir}
            chargement={false}
            erreur={null}
            onAccueil={vi.fn()}
            onRetour={vi.fn()}
          />
        }
      />
      <Route path={chemins.panier} element={<h1>Mon panier</h1>} />
    </Routes>,
  )
}

describe('FicheProduit (US3)', () => {
  beforeEach(() => {
    simulerBack(ajoutReussi)
  })

  it('affiche le nom, la marque, le prix et l’image du produit', () => {
    render(
      <FicheProduit
        categorie={classiques}
        produit={tshirtNoir}
        chargement={false}
        erreur={null}
        onAccueil={vi.fn()}
        onRetour={vi.fn()}
      />,
    )

    expect(
      screen.getByRole('heading', { level: 1, name: 'T-shirt noir' }),
    ).toBeInTheDocument()
    expect(screen.getByText('Adidas')).toBeInTheDocument()
    expect(screen.getByText(/19,99/)).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'T-shirt noir' })).toHaveAttribute(
      'src',
      '/images/tshirt-noir.svg',
    )
  })

  it('affiche la description, la matière et l’entretien', () => {
    render(
      <FicheProduit
        categorie={classiques}
        produit={tshirtNoir}
        chargement={false}
        erreur={null}
        onAccueil={vi.fn()}
        onRetour={vi.fn()}
      />,
    )

    expect(screen.getByText(/garde-robe/)).toBeInTheDocument()
    expect(screen.getByText('Matière')).toBeInTheDocument()
    expect(screen.getByText('100 % coton peigné, 185 g/m²')).toBeInTheDocument()
    expect(screen.getByText('Entretien')).toBeInTheDocument()
  })

  it('revient à la catégorie avec le bouton Retour', async () => {
    const onRetour = vi.fn()
    render(
      <FicheProduit
        categorie={classiques}
        produit={tshirtNoir}
        chargement={false}
        erreur={null}
        onAccueil={vi.fn()}
        onRetour={onRetour}
      />,
    )

    await userEvent.click(
      screen.getByRole('button', { name: 'Retour à T-shirts classiques' }),
    )

    expect(onRetour).toHaveBeenCalled()
  })

  it('affiche le message d’erreur si le produit ne charge pas', () => {
    render(
      <FicheProduit
        categorie={classiques}
        produit={null}
        chargement={false}
        erreur="Impossible de charger ce produit."
        onAccueil={vi.fn()}
        onRetour={vi.fn()}
      />,
    )

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Impossible de charger ce produit.',
    )
  })
})

describe('Bouton « Ajouter au panier » (US9)', () => {
  it('envoie le produit au panier puis ouvre la page Panier', async () => {
    const faux = simulerBack(ajoutReussi)
    afficherFicheEtPanier()

    await userEvent.click(
      screen.getByRole('button', { name: 'Ajouter au panier' }),
    )

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Mon panier' }),
    ).toBeInTheDocument()

    // Seul l'id du produit est envoyé : le prix vient du back
    const appel = faux.mock.calls.find(
      ([url]) => url === '/api/panier/lignes',
    )
    expect(appel?.[1]?.method).toBe('POST')
    expect(JSON.parse(String(appel?.[1]?.body))).toEqual({ produitId: 2 })
  })

  it('désactive le bouton pendant l’envoi (« Ajout… »)', async () => {
    // Le serveur ne répond jamais : l'envoi reste en cours
    simulerBack(() => new Promise<Response>(() => {}))
    afficherFicheEtPanier()

    await userEvent.click(
      screen.getByRole('button', { name: 'Ajouter au panier' }),
    )

    expect(screen.getByRole('button', { name: 'Ajout…' })).toBeDisabled()
  })

  it('affiche une erreur en role="alert" si l’ajout échoue', async () => {
    simulerBack(async () => new Response('{}', { status: 500 }))
    afficherFicheEtPanier()

    await userEvent.click(
      screen.getByRole('button', { name: 'Ajouter au panier' }),
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /Impossible d'ajouter ce produit au panier/,
    )
    // On reste sur la fiche, et on peut réessayer
    expect(
      screen.getByRole('heading', { level: 1, name: 'T-shirt noir' }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: 'Ajouter au panier' }),
    ).toBeEnabled()
  })

  it('ne présente aucun problème d’accessibilité, même avec l’erreur', async () => {
    simulerBack(async () => new Response('{}', { status: 500 }))
    const { container } = afficherFicheEtPanier()

    await userEvent.click(
      screen.getByRole('button', { name: 'Ajouter au panier' }),
    )
    await screen.findByRole('alert')

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
