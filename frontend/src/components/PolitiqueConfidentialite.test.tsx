import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import PolitiqueConfidentialite from './PolitiqueConfidentialite'
import { problemesAccessibilite } from '../test/accessibilite'

describe('PolitiqueConfidentialite', () => {
  it('liste les données enregistrées à la création d’un compte', () => {
    render(<PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />)

    expect(screen.getByText(/Si vous créez un compte/)).toBeInTheDocument()
    expect(
      screen.getByText(/adresse e-mail, votre nom, votre prénom, votre adresse postale/),
    ).toBeInTheDocument()
    expect(screen.getByText(/code postal, ville/)).toBeInTheDocument()
  })

  // Le mot de passe est haché, pas chiffré : un chiffrement se déchiffre,
  // un hachage non. Écrire « chiffré » serait inexact.
  it('parle de hachage pour le mot de passe, jamais de chiffrement', () => {
    const { container } = render(
      <PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />,
    )

    expect(container).toHaveTextContent(/hachage/)
    expect(container).not.toHaveTextContent(/chiffrée/)
  })

  // Suggestions et vérification des rues : seuls le nom de rue et le code
  // postal partent chez Photon
  it('explique ce qui est envoyé pour les suggestions de rues', () => {
    const { container } = render(
      <PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />,
    )

    expect(screen.getByRole('heading', { name: 'Les suggestions de rues' })).toBeInTheDocument()
    expect(container).toHaveTextContent(/uniquement le nom de la rue et le code postal/)
    expect(container).toHaveTextContent(/Une rue qui n'existe pas dans le code postal indiqué est refusée/)
    // Le service de secours est nommé, avec ce qu'il reçoit
    expect(container).toHaveTextContent(/passe par Nominatim/)
    expect(container).toHaveTextContent(/Votre numéro de maison, votre nom/)
    expect(container).not.toHaveTextContent(/Le seul service extérieur/)
  })

  // US10 : Stripe reçoit les données de paiement, pas FACE
  it('explique que Stripe reçoit les données de paiement', () => {
    const { container } = render(
      <PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />,
    )

    expect(screen.getByRole('heading', { name: 'Le paiement' })).toBeInTheDocument()
    expect(container).toHaveTextContent(/Stripe reçoit vos données de paiement/)
    expect(container).toHaveTextContent(/ne passent jamais par le serveur de FACE/)
    expect(
      screen.getByRole('link', { name: 'politique de confidentialité' }),
    ).toHaveAttribute('href', 'https://stripe.com/fr-be/privacy')
  })

  // US11 : l'adresse de livraison est enregistrée avec la commande
  it('explique que l’adresse de livraison est gardée avec la commande', () => {
    const { container } = render(
      <PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />,
    )

    expect(
      screen.getByRole('heading', { name: 'Quand vous commandez' }),
    ).toBeInTheDocument()
    expect(container).toHaveTextContent(/adresse de livraison est gardée avec la commande/)
    // L'ancienne section au futur a disparu
    expect(container).not.toHaveTextContent(/Et quand vous pourrez commander/)
  })

  it('ne présente aucun problème d’accessibilité', async () => {
    const { container } = render(
      <PolitiqueConfidentialite onAccueil={vi.fn()} onCookies={vi.fn()} />,
    )

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
