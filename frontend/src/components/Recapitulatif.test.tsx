import { screen, within } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import Recapitulatif from './Recapitulatif'
import { chemins, modeles } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { commande, simulerBack } from '../test/fauxCommandes'
import { rendreCommande } from '../test/rendreCommande'

const rendreRecap = () =>
  rendreCommande(
    chemins.commande(41),
    modeles.commande,
    <Recapitulatif commandeId={41} onAccueil={vi.fn()} />,
  )

describe('Récapitulatif', () => {
  it('affiche ce que le serveur a retenu : articles, frais, total et adresse', async () => {
    simulerBack({ 'GET /api/commandes/41': { statut: 200, corps: commande() } })
    rendreRecap()

    const tableau = await screen.findByRole('table', { name: 'Articles de la commande' })
    expect(within(tableau).getByText('T-shirt Pirlo')).toBeInTheDocument()
    expect(within(tableau).getByText(/Frais de port \(Point relais bpost\)/)).toBeInTheDocument()
    expect(within(tableau).getByText(/53,50/)).toBeInTheDocument()
    expect(screen.getByText(/Rue de la Gare 12/)).toBeInTheDocument()
    expect(screen.getByText('En attente de paiement')).toBeInTheDocument()
  })

  it('propose de payer ou de modifier la livraison tant que la commande attend', async () => {
    simulerBack({ 'GET /api/commandes/41': { statut: 200, corps: commande() } })
    rendreRecap()

    expect(await screen.findByRole('link', { name: 'Payer' })).toHaveAttribute(
      'href',
      chemins.paiement(41),
    )
    expect(screen.getByRole('button', { name: 'Modifier la livraison' })).toBeInTheDocument()
  })

  it('une commande payée affiche son moyen en toutes lettres, sans bouton Payer', async () => {
    simulerBack({
      'GET /api/commandes/41': {
        statut: 200,
        corps: commande({ statut: 'PAYEE', moyenPaiement: 'BANCONTACT' }),
      },
    })
    rendreRecap()

    expect(await screen.findByText(/payée par Bancontact/)).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Payer' })).not.toBeInTheDocument()
  })

  it('404 : la commande n’existe pas ou n’est pas la sienne', async () => {
    simulerBack()
    rendreRecap()

    expect(await screen.findByRole('alert')).toHaveTextContent(/Cette commande n’existe pas/)
  })

  // Session expirée ou déconnexion : se connecter ramène à cette commande
  it('401 : propose de se connecter puis de revenir à la commande', async () => {
    simulerBack({ 'GET /api/commandes/41': { statut: 401, corps: {} } })
    rendreRecap()

    expect(
      await screen.findByText('Connectez-vous pour voir cette commande.'),
    ).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    screen.getByRole('button', { name: 'Se connecter' }).click()
    expect(await screen.findByRole('heading', { name: 'Page Connexion' })).toBeInTheDocument()
    expect(screen.getByTestId('adresse')).toHaveTextContent('/connexion?suite=%2Fcommandes%2F41')
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack({ 'GET /api/commandes/41': { statut: 200, corps: commande() } })
    const { container } = rendreRecap()
    await screen.findByRole('link', { name: 'Payer' })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
