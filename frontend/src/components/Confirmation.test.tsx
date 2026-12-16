import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import Confirmation from './Confirmation'
import { chemins, modeles } from '../chemins'
import { problemesAccessibilite } from '../test/accessibilite'
import { commande, simulerBack } from '../test/fauxCommandes'
import { rendreCommande } from '../test/rendreCommande'

const rendreConfirmation = () =>
  rendreCommande(
    chemins.confirmation(41),
    modeles.confirmation,
    <Confirmation commandeId={41} onAccueil={vi.fn()} />,
  )

describe('Confirmation', () => {
  it('remercie quand le serveur dit la commande payée, et y met le focus', async () => {
    simulerBack({
      'GET /api/commandes/41': { statut: 200, corps: commande({ statut: 'PAYEE' }) },
    })
    rendreConfirmation()

    const titre = await screen.findByRole('heading', { name: 'Merci pour votre commande' })
    expect(titre).toHaveFocus()
    expect(screen.getByText(/votre commande n° 41 est payée/)).toBeInTheDocument()
  })

  it('propose de réessayer si la commande attend encore son paiement', async () => {
    simulerBack({ 'GET /api/commandes/41': { statut: 200, corps: commande() } })
    const utilisateur = userEvent.setup()
    rendreConfirmation()

    expect(
      await screen.findByRole('heading', { name: 'Le paiement n’a pas abouti' }),
    ).toBeInTheDocument()
    await utilisateur.click(screen.getByRole('button', { name: 'Réessayer' }))
    expect(await screen.findByRole('heading', { name: 'Page Paiement' })).toBeInTheDocument()
  })

  it('404 : commande inconnue', async () => {
    simulerBack()
    rendreConfirmation()

    expect(await screen.findByRole('alert')).toHaveTextContent(/Cette commande n’existe pas/)
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    simulerBack({
      'GET /api/commandes/41': { statut: 200, corps: commande({ statut: 'PAYEE' }) },
    })
    const { container } = rendreConfirmation()
    await screen.findByRole('heading', { name: 'Merci pour votre commande' })

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
