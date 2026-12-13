import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import ConditionsGenerales from './ConditionsGenerales'
import { problemesAccessibilite } from '../test/accessibilite'

describe('ConditionsGenerales', () => {
  it('présente les conditions de vente, dont le droit de rétractation', () => {
    render(<ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={vi.fn()} />)

    expect(
      screen.getByRole('heading', { level: 1, name: 'Conditions générales de vente' }),
    ).toBeInTheDocument()
    expect(screen.getByText(/projet pédagogique/)).toBeInTheDocument()
    for (const titre of ['3. Produits et prix', '7. Droit de rétractation', '8. Garantie']) {
      expect(screen.getByRole('heading', { name: titre })).toBeInTheDocument()
    }
    expect(screen.getByText('14 jours')).toBeInTheDocument()
  })

  // US10 : les vrais moyens de paiement de la page Paiement
  it('liste les moyens de paiement et nomme Stripe', () => {
    const { container } = render(
      <ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={vi.fn()} />,
    )

    for (const moyen of [
      'Carte de crédit',
      'Carte de débit',
      'Bancontact',
      'PayPal',
      'Virement bancaire',
      'Paysafecard',
    ]) {
      expect(screen.getByText(moyen, { selector: 'li' })).toBeInTheDocument()
    }
    expect(container).toHaveTextContent(/traités par Stripe/)
  })

  // US11 : les trois transporteurs, avec les frais appliqués par le serveur
  it('donne les transporteurs avec leurs délais et frais de port', () => {
    render(<ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={vi.fn()} />)

    const tableau = screen.getByRole('table', {
      name: 'Modes de livraison et frais de port',
    })
    const lignes = within(tableau).getAllByRole('row')
    // En-tête + 3 transporteurs
    expect(lignes).toHaveLength(4)
    const texte = (element: HTMLElement) =>
      element.textContent?.replace(/\u00a0|\u202f/g, ' ')
    expect(texte(lignes[1])).toBe('bpost à domicile2 à 3 jours ouvrables4,95 €')
    expect(texte(lignes[2])).toBe('Point relais bpost2 à 4 jours ouvrables3,50 €')
    expect(texte(lignes[3])).toBe('Retrait en magasindès le lendemainGratuit')
  })

  // La phrase « Elles seront complétées… » de l'ancienne version ne doit
  // plus apparaître : panier, livraison et paiement existent
  it('ne dit plus que les conditions seront complétées', () => {
    const { container } = render(
      <ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={vi.fn()} />,
    )

    expect(container).not.toHaveTextContent(/seront complétées/)
  })

  it('renvoie vers la page Confidentialité', async () => {
    const onConfidentialite = vi.fn()
    render(<ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={onConfidentialite} />)

    await userEvent.setup().click(screen.getByRole('button', { name: 'Confidentialité' }))

    expect(onConfidentialite).toHaveBeenCalledOnce()
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    const { container } = render(
      <ConditionsGenerales onAccueil={vi.fn()} onConfidentialite={vi.fn()} />,
    )

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
