import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { rendreApp } from './test/rendre'
import { chemins } from './chemins'
import type { Panier } from './apiPanier'

// Étape 5 (US8), côté front : le panier affiché suit les changements de
// compte, sans recharger la page.
//  - connexion : le serveur rattache le panier du visiteur au compte (ou le
//    fusionne) ; le front doit relire le panier ;
//  - déconnexion : la session est neuve, le panier est vide ; le panier du
//    membre ne doit plus être affiché.

const compte = { id: 7, email: 'lea@face.be', nom: 'Martin', prenom: 'Léa' }

const ligne = (id: number, nom: string, quantite: number, prix: number) => ({
  id,
  produitId: id,
  categorieId: 1,
  nom,
  imageUrl: '/images/tshirt-bleu.svg',
  prixUnitaire: prix,
  quantite,
  total: prix * quantite,
})

const PANIER_VISITEUR: Panier = {
  lignes: [ligne(3, 'T-shirt bleu', 2, 21.99)],
  nombreArticles: 2,
  total: 43.98,
}

// Ce que le vrai back renvoie après la fusion : 1 bleu déjà dans le compte
// + 2 du visiteur, et le t-shirt blanc déjà dans le compte
const PANIER_FUSIONNE: Panier = {
  lignes: [ligne(3, 'T-shirt bleu', 3, 21.99), ligne(1, 'T-shirt blanc', 1, 19.99)],
  nombreArticles: 4,
  total: 85.96,
}

const PANIER_VIDE: Panier = { lignes: [], nombreArticles: 0, total: 0 }

// Faux back à état : le panier renvoyé dépend de qui est connecté
function demarrerFauxBack({ connecte }: { connecte: boolean }) {
  let etat: 'visiteur' | 'membre' | 'deconnecte' = connecte ? 'membre' : 'visiteur'
  const faux = vi.fn(async (url: string) => {
    const json = (corps: unknown, status = 200) =>
      new Response(JSON.stringify(corps), { status })
    switch (url) {
      case '/api/profil':
        return etat === 'membre' ? json(compte) : json({}, 401)
      case '/api/connexion':
        etat = 'membre'
        return json(compte)
      case '/api/deconnexion':
        etat = 'deconnecte'
        return new Response(null, { status: 204 })
      case '/api/panier':
        return json(
          etat === 'membre'
            ? PANIER_FUSIONNE
            : etat === 'visiteur'
              ? PANIER_VISITEUR
              : PANIER_VIDE,
        )
      case '/api/categories':
      case '/api/livraison/transporteurs':
        return json([])
      default:
        return json({}, 404)
    }
  })
  vi.stubGlobal('fetch', faux)
  return faux
}

// Ouvre la page Panier comme le ferait un clic sur un lien (sans recharger)
async function allerAuPanier() {
  await act(async () => {
    window.history.pushState(null, '', chemins.panier)
    window.dispatchEvent(new PopStateEvent('popstate'))
  })
  return screen.findByRole('heading', { level: 1, name: 'Mon panier' })
}

const entete = () => within(screen.getByRole('banner'))

const caption = () => screen.findByText(/Contenu du panier/)

describe('Le panier suit la connexion et la déconnexion (US8)', () => {
  beforeEach(() => {
    window.scrollTo = vi.fn()
  })

  it('après la connexion, affiche le panier rattaché au compte', async () => {
    const faux = demarrerFauxBack({ connecte: false })
    rendreApp(chemins.connexion)
    const utilisateur = userEvent.setup()

    await utilisateur.type(await screen.findByLabelText('Email'), compte.email)
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'motdepasse123')
    await utilisateur.click(
      within(screen.getByRole('main')).getByRole('button', { name: 'Se connecter' }),
    )
    expect(await entete().findByText('Bienvenue, Léa')).toBeInTheDocument()

    await allerAuPanier()
    expect(await caption()).toHaveTextContent('4 articles')
    expect(screen.getByRole('link', { name: 'T-shirt blanc' })).toBeInTheDocument()

    // Le panier est relu APRÈS la connexion, pas seulement au démarrage
    const appels = faux.mock.calls.map(([url]) => url)
    expect(appels.lastIndexOf('/api/panier')).toBeGreaterThan(
      appels.indexOf('/api/connexion'),
    )
  })

  // Commander demande un compte : le visiteur passe par la connexion, puis
  // revient à la livraison avec son panier rattaché au compte
  it('un visiteur se connecte pour commander, puis revient à la livraison', async () => {
    demarrerFauxBack({ connecte: false })
    rendreApp(chemins.panier)
    const utilisateur = userEvent.setup()

    await utilisateur.click((await screen.findAllByRole('link', { name: 'Passer la commande' }))[0])
    expect(await screen.findByText(/connectez-vous ou créez un compte/)).toBeInTheDocument()
    expect(screen.queryByLabelText('Prénom')).not.toBeInTheDocument()

    await utilisateur.click(
      within(screen.getByRole('main')).getByRole('button', { name: 'Se connecter' }),
    )
    expect(window.location.pathname).toBe(chemins.connexion)
    await utilisateur.type(await screen.findByLabelText('Email'), compte.email)
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'motdepasse123')
    await utilisateur.click(
      within(screen.getByRole('main')).getByRole('button', { name: 'Se connecter' }),
    )

    // De retour sur la livraison, adresse pré-remplie avec le compte
    expect(await screen.findByLabelText('Prénom')).toHaveValue('Léa')
    expect(window.location.pathname).toBe(chemins.livraison)
    expect(screen.getByText(/4 articles pour un sous-total de/)).toBeInTheDocument()
  })

  // Un lien piégé (?suite=//autre-site) ne fait pas quitter le site
  it('après la connexion, ignore une suite qui mène hors du site', async () => {
    demarrerFauxBack({ connecte: false })
    rendreApp('/connexion?suite=%2F%2Fexemple.com')
    const utilisateur = userEvent.setup()

    await utilisateur.type(await screen.findByLabelText('Email'), compte.email)
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'motdepasse123')
    await utilisateur.click(
      within(screen.getByRole('main')).getByRole('button', { name: 'Se connecter' }),
    )

    await waitFor(() => expect(window.location.pathname).toBe(chemins.profil))
  })

  it('après la déconnexion, n’affiche plus le panier du membre', async () => {
    demarrerFauxBack({ connecte: true })
    rendreApp(chemins.panier)
    expect(await caption()).toHaveTextContent('4 articles')

    await userEvent.click(
      await entete().findByRole('button', { name: 'Se déconnecter' }),
    )
    // La déconnexion ramène à l'accueil
    await waitFor(() => expect(window.location.pathname).toBe(chemins.accueil))

    await allerAuPanier()
    expect(await screen.findByText('Votre panier est vide.')).toBeInTheDocument()
    expect(screen.queryByText('T-shirt bleu')).not.toBeInTheDocument()
  })
})
