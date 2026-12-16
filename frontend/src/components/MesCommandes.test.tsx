import { screen, within } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import MesCommandes from './MesCommandes'
import { chemins } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { MEMBRE, commande, simulerBack } from '../test/fauxCommandes'
import { rendreCommande } from '../test/rendreCommande'

const rendreMesCommandes = () =>
  rendreCommande(chemins.mesCommandes, chemins.mesCommandes, <MesCommandes onAccueil={vi.fn()} />)

const CONNECTE = { 'GET /api/profil': { statut: 200, corps: MEMBRE } }

describe('Mes commandes', () => {
  it('invite un visiteur à se connecter', async () => {
    simulerBack()
    rendreMesCommandes()

    expect(await screen.findByRole('button', { name: 'Se connecter' })).toBeInTheDocument()
  })

  it('liste les commandes du membre, avec leur statut en toutes lettres', async () => {
    simulerBack({
      ...CONNECTE,
      'GET /api/commandes': {
        statut: 200,
        corps: [commande({ id: 42, statut: 'PAYEE', total: 58.45 }), commande()],
      },
    })
    rendreMesCommandes()

    const tableau = await screen.findByRole('table', { name: /2 commandes/ })
    const lignes = within(tableau).getAllByRole('row')
    // En-tête + 2 commandes, la plus récente d'abord (ordre du serveur)
    expect(lignes).toHaveLength(3)
    expect(within(lignes[1]).getByText('n° 42')).toBeInTheDocument()
    expect(within(lignes[1]).getByText('Payée')).toBeInTheDocument()
    expect(within(lignes[2]).getByText('En attente de paiement')).toBeInTheDocument()
    expect(within(lignes[1]).getByRole('link', { name: /la commande n° 42/ })).toHaveAttribute(
      'href',
      chemins.commande(42),
    )
  })

  it('dit quand le membre n’a encore rien commandé', async () => {
    simulerBack({ ...CONNECTE, 'GET /api/commandes': { statut: 200, corps: [] } })
    rendreMesCommandes()

    expect(await screen.findByText('Vous n’avez pas encore passé de commande.')).toBeInTheDocument()
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack({ ...CONNECTE, 'GET /api/commandes': { statut: 200, corps: [commande()] } })
    const { container } = rendreMesCommandes()
    await screen.findByRole('table')

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
