import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import Livraison from './Livraison'
import { chemins } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { MEMBRE, PANIER_VIDE, commande, simulerBack } from '../test/fauxCommandes'
import { rendreCommande } from '../test/rendreCommande'

// Un membre connecté par défaut : seuls les membres commandent
const membreConnecte = { 'GET /api/profil': { statut: 200, corps: MEMBRE } }

const rendreLivraison = () =>
  rendreCommande(chemins.livraison, chemins.livraison, <Livraison onAccueil={vi.fn()} />)

describe('Livraison', () => {
  it('demande à un visiteur de se connecter, sans afficher le formulaire', async () => {
    simulerBack()
    const utilisateur = userEvent.setup()
    rendreLivraison()

    expect(await screen.findByText(/connectez-vous ou créez un compte/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Valider la livraison' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Créer un compte' })).toBeInTheDocument()

    // Après la connexion, retour à la livraison
    await utilisateur.click(screen.getByRole('button', { name: 'Se connecter' }))
    expect(await screen.findByRole('heading', { name: 'Page Connexion' })).toBeInTheDocument()
    expect(screen.getByTestId('adresse')).toHaveTextContent('/connexion?suite=%2Flivraison')
  })

  it('renvoie à la boutique si le panier est vide', async () => {
    simulerBack({ ...membreConnecte, 'GET /api/panier': { statut: 200, corps: PANIER_VIDE } })
    rendreLivraison()

    expect(await screen.findByText(/Votre panier est vide/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Valider la livraison' })).not.toBeInTheDocument()
  })

  it('propose les modes de livraison avec leurs frais, le premier choisi d’office', async () => {
    simulerBack(membreConnecte)
    rendreLivraison()

    const groupe = await screen.findByRole('group', { name: 'Transporteur' })
    expect(groupe).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: /bpost à domicile/ })).toBeChecked()
    expect(screen.getByRole('radio', { name: /Retrait en magasin : gratuit/ })).not.toBeChecked()
    expect(screen.getByText(/2 articles pour un sous-total de/)).toBeInTheDocument()
  })

  it('crée la commande du membre et ouvre le récapitulatif', async () => {
    const faux = simulerBack({
      ...membreConnecte,
      'POST /api/commandes': { statut: 201, corps: commande() },
    })
    const utilisateur = userEvent.setup()
    rendreLivraison()

    // Adresse pré-remplie, modifiable : livraison à un autre prénom
    const prenom = await screen.findByLabelText('Prénom')
    await utilisateur.clear(prenom)
    await utilisateur.type(prenom, 'Lou')
    await waitFor(() => expect(screen.getByLabelText('Ville')).toHaveValue('Liège'))
    await utilisateur.click(await screen.findByRole('radio', { name: /Point relais/ }))
    await utilisateur.click(screen.getByRole('button', { name: 'Valider la livraison' }))

    expect(await screen.findByRole('heading', { name: 'Page Récapitulatif' })).toBeInTheDocument()
    const appel = faux.mock.calls.find(([, options]) => options?.method === 'POST')
    // Ni prix ni articles : seulement l'adresse et le code du transporteur
    expect(JSON.parse(appel![1]!.body as string)).toEqual({
      transporteur: 'POINT_RELAIS',
      adresseLivraison: {
        prenom: 'Lou',
        nom: 'Test',
        email: 'lauryne@example.be',
        adresse: 'Rue de la Gare 12',
        codePostal: '4020',
        ville: 'Liège',
        pays: 'BE',
      },
    })
  })

  it('pré-remplit l’adresse d’un membre connecté', async () => {
    simulerBack(membreConnecte)
    rendreLivraison()

    expect(await screen.findByLabelText('Prénom')).toHaveValue('Lauryne')
    expect(screen.getByLabelText('Email')).toHaveValue('lauryne@example.be')
    expect(screen.getByLabelText('Adresse')).toHaveValue('Rue de la Gare 12')
    expect(screen.getByLabelText('Code postal')).toHaveValue('4020')
  })

  it('affiche le message du serveur si la commande est refusée', async () => {
    simulerBack({
      ...membreConnecte,
      'POST /api/commandes': { statut: 400, corps: { message: 'Votre panier est vide' } },
    })
    const utilisateur = userEvent.setup()
    rendreLivraison()

    await waitFor(() => expect(screen.getByLabelText('Ville')).toHaveValue('Liège'))
    await screen.findByRole('group', { name: 'Transporteur' })
    await utilisateur.click(screen.getByRole('button', { name: 'Valider la livraison' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Votre panier est vide')
    expect(screen.getByRole('button', { name: 'Valider la livraison' })).toBeEnabled()
  })

  it('prévient si la session a expiré pendant la saisie', async () => {
    simulerBack({
      ...membreConnecte,
      'POST /api/commandes': { statut: 401, corps: { message: 'Vous n’êtes pas connecté' } },
    })
    const utilisateur = userEvent.setup()
    rendreLivraison()

    await waitFor(() => expect(screen.getByLabelText('Ville')).toHaveValue('Liège'))
    await screen.findByRole('group', { name: 'Transporteur' })
    await utilisateur.click(screen.getByRole('button', { name: 'Valider la livraison' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(/session a expiré/)
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack(membreConnecte)
    const { container } = rendreLivraison()
    await screen.findByRole('group', { name: 'Transporteur' })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
