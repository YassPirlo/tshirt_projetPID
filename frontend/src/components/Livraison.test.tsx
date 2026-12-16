import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import Livraison from './Livraison'
import { chemins } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { MEMBRE, PANIER_VIDE, commande, simulerBack } from '../test/fauxCommandes'
import { rendreCommande } from '../test/rendreCommande'

const rendreLivraison = () =>
  rendreCommande(chemins.livraison, chemins.livraison, <Livraison onAccueil={vi.fn()} />)

// Remplit l'adresse d'un visiteur (4020 n'a qu'une localité : Liège)
async function remplirAdresse(utilisateur: ReturnType<typeof userEvent.setup>) {
  await utilisateur.type(await screen.findByLabelText('Prénom'), 'Lauryne')
  await utilisateur.type(screen.getByLabelText('Nom'), 'Test')
  await utilisateur.type(screen.getByLabelText('Email'), 'lauryne@example.be')
  await utilisateur.type(screen.getByLabelText('Adresse'), 'Rue de la Gare 12')
  await utilisateur.type(screen.getByLabelText('Code postal'), '4020')
  await waitFor(() => expect(screen.getByLabelText('Ville')).toHaveValue('Liège'))
}

describe('Livraison', () => {
  it('renvoie à la boutique si le panier est vide', async () => {
    simulerBack({ 'GET /api/panier': { statut: 200, corps: PANIER_VIDE } })
    rendreLivraison()

    expect(await screen.findByText(/Votre panier est vide/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Valider la livraison' })).not.toBeInTheDocument()
  })

  it('propose les modes de livraison avec leurs frais, le premier choisi d’office', async () => {
    simulerBack()
    rendreLivraison()

    const groupe = await screen.findByRole('group', { name: 'Transporteur' })
    expect(groupe).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: /bpost à domicile/ })).toBeChecked()
    expect(screen.getByRole('radio', { name: /Retrait en magasin : gratuit/ })).not.toBeChecked()
    expect(screen.getByText(/2 articles pour un sous-total de/)).toBeInTheDocument()
  })

  it('crée la commande d’un visiteur et ouvre le récapitulatif', async () => {
    const faux = simulerBack({
      'POST /api/commandes': { statut: 201, corps: commande() },
    })
    const utilisateur = userEvent.setup()
    rendreLivraison()

    await remplirAdresse(utilisateur)
    await utilisateur.click(await screen.findByRole('radio', { name: /Point relais/ }))
    await utilisateur.click(screen.getByRole('button', { name: 'Valider la livraison' }))

    expect(await screen.findByRole('heading', { name: 'Page Récapitulatif' })).toBeInTheDocument()
    const appel = faux.mock.calls.find(([, options]) => options?.method === 'POST')
    // Ni prix ni articles : seulement l'adresse et le code du transporteur
    expect(JSON.parse(appel![1]!.body as string)).toEqual({
      transporteur: 'POINT_RELAIS',
      adresseLivraison: {
        prenom: 'Lauryne',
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
    simulerBack({ 'GET /api/profil': { statut: 200, corps: MEMBRE } })
    rendreLivraison()

    expect(await screen.findByLabelText('Prénom')).toHaveValue('Lauryne')
    expect(screen.getByLabelText('Email')).toHaveValue('lauryne@example.be')
    expect(screen.getByLabelText('Adresse')).toHaveValue('Rue de la Gare 12')
    expect(screen.getByLabelText('Code postal')).toHaveValue('4020')
  })

  it('affiche le message du serveur si la commande est refusée', async () => {
    simulerBack({
      'GET /api/profil': { statut: 200, corps: MEMBRE },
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

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack()
    const { container } = rendreLivraison()
    await screen.findByRole('group', { name: 'Transporteur' })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
