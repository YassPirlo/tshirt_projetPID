import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import type { ReactNode } from 'react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import Paiement from './Paiement'
import { chemins, modeles } from '../chemins'
import { FournisseurPanier } from '../FournisseurPanier'
import { problemesAccessibilite } from '../test/accessibilite'

// Étape 10 (US10) : la page Paiement. Stripe est remplacé par un faux :
// les tests n'appellent jamais Stripe et ne chargent pas Stripe.js.

// Faux Stripe : confirmPayment répond ce que le test a prévu
const confirmPayment = vi.fn()
const optionsElements = vi.fn()
const optionsFormulaire = vi.fn()

vi.mock('@stripe/react-stripe-js', () => ({
  Elements: ({ children, options }: { children: ReactNode; options: unknown }) => {
    optionsElements(options)
    return <div data-testid="stripe-elements">{children}</div>
  },
  PaymentElement: ({ options }: { options: unknown }) => {
    optionsFormulaire(options)
    return <div data-testid="formulaire-stripe" />
  },
  useStripe: () => ({ confirmPayment }),
  useElements: () => ({}),
}))

const configure = vi.hoisted(() => ({ oui: true }))
vi.mock('../stripe', () => ({
  stripeConfigure: () => configure.oui,
  chargerStripe: () => Promise.resolve({}),
}))

const COMMANDE = { id: 41, statut: 'EN_ATTENTE_PAIEMENT', total: 68.92, moyenPaiement: null }
const PANIER_VIDE = { lignes: [], nombreArticles: 0, total: 0 }

type ReponseSimulee = { statut: number; corps: unknown }

// Faux back : GET /api/panier répond un panier vide ; POST .../paiement et
// POST .../paiement/confirmation répondent ce que le test a prévu.
function simulerBack(paiement: ReponseSimulee, confirmation?: ReponseSimulee) {
  const faux = vi.fn(async (url: string, options?: RequestInit) => {
    if (options?.method === 'POST' && url.endsWith('/api/commandes/41/paiement')) {
      return new Response(JSON.stringify(paiement.corps), { status: paiement.statut })
    }
    if (options?.method === 'POST' && url.endsWith('/api/commandes/41/paiement/confirmation')) {
      const r = confirmation ?? { statut: 500, corps: {} }
      return new Response(JSON.stringify(r.corps), { status: r.statut })
    }
    return new Response(JSON.stringify(PANIER_VIDE), { status: 200 })
  })
  vi.stubGlobal('fetch', faux)
  return faux
}

// La page dans un routeur : la confirmation est une vraie route, pour
// vérifier qu'on y arrive
// adresse : avec « ?redirect_status=… » pour simuler le retour de Stripe
function rendrePaiement(adresse = chemins.paiement(41)) {
  return render(
    <FournisseurPanier>
      <MemoryRouter initialEntries={[adresse]}>
        <Routes>
          <Route path={modeles.paiement} element={<Paiement commandeId={41} onAccueil={vi.fn()} />} />
          <Route path={modeles.confirmation} element={<h1>Page de confirmation</h1>} />
        </Routes>
      </MemoryRouter>
    </FournisseurPanier>,
  )
}

async function choisirEtContinuer(nom: string) {
  const utilisateur = userEvent.setup()
  await utilisateur.click(screen.getByRole('radio', { name: nom }))
  await utilisateur.click(screen.getByRole('button', { name: 'Continuer' }))
  return utilisateur
}

describe('Paiement', () => {
  beforeEach(() => {
    configure.oui = true
    confirmPayment.mockReset()
    optionsElements.mockReset()
  })

  it('propose les six moyens de paiement dans un groupe nommé', () => {
    simulerBack({ statut: 200, corps: {} })
    rendrePaiement()

    expect(
      screen.getByRole('heading', { level: 1, name: 'Paiement de la commande n° 41' }),
    ).toBeInTheDocument()
    const groupe = screen.getByRole('group', { name: 'Moyen de paiement' })
    const radios = within(groupe).getAllByRole<HTMLInputElement>('radio')
    expect(radios.map((radio) => radio.labels?.[0]?.textContent)).toEqual([
      'Carte de crédit',
      'Carte de débit',
      'Bancontact',
      'PayPal',
      'Virement bancaire',
      'Paysafecard',
    ])
    // La phrase d'aide est reliée au bouton radio
    expect(screen.getByRole('radio', { name: 'PayPal' })).toHaveAccessibleDescription(
      /Simulé/,
    )
  })

  it('demande de choisir un moyen avant de continuer', async () => {
    const faux = simulerBack({ statut: 200, corps: {} })
    rendrePaiement()

    await userEvent.setup().click(screen.getByRole('button', { name: 'Continuer' }))

    expect(screen.getByRole('alert')).toHaveTextContent('Choisissez un moyen de paiement.')
    expect(faux).not.toHaveBeenCalledWith(expect.stringContaining('/paiement'), expect.anything())
  })

  // Moyen simulé : le serveur a déjà payé la commande
  it('ouvre la confirmation après un paiement simulé', async () => {
    const faux = simulerBack({
      statut: 200,
      corps: { clientSecret: null, commande: { ...COMMANDE, statut: 'PAYEE' } },
    })
    rendrePaiement()

    await choisirEtContinuer('PayPal')

    expect(
      await screen.findByRole('heading', { name: 'Page de confirmation' }),
    ).toBeInTheDocument()
    // Seul le moyen est envoyé : jamais de montant
    const appel = faux.mock.calls.find(([, options]) => options?.method === 'POST')
    expect(JSON.parse(appel?.[1]?.body as string)).toEqual({ moyen: 'PAYPAL' })
    // Le panier (vidé par le serveur) est relu pour la pastille de l'en-tête
    expect(faux.mock.calls.filter(([url]) => url.endsWith('/api/panier')).length).toBeGreaterThan(1)
  })

  it('affiche le formulaire de Stripe pour la carte, avec le montant du serveur', async () => {
    simulerBack({ statut: 200, corps: { clientSecret: 'pi_1_secret_2', commande: COMMANDE } })
    rendrePaiement()

    await choisirEtContinuer('Carte de crédit')

    expect(await screen.findByTestId('formulaire-stripe')).toBeInTheDocument()
    expect(optionsElements).toHaveBeenCalledWith(
      expect.objectContaining({ clientSecret: 'pi_1_secret_2', locale: 'fr' }),
    )
    // Ni Link, ni Apple Pay, ni Google Pay : seulement le moyen choisi
    expect(optionsFormulaire).toHaveBeenCalledWith({
      wallets: { link: 'never', applePay: 'never', googlePay: 'never' },
    })
    // Le focus passe sur le titre de l'étape, pour le lecteur d'écran
    expect(screen.getByRole('heading', { level: 2, name: 'Carte de crédit' })).toHaveFocus()
    expect(screen.getByRole('button', { name: /Payer 68,92/ })).toBeEnabled()
  })

  it('paie chez Stripe avec un retour vers la page Paiement', async () => {
    simulerBack({ statut: 200, corps: { clientSecret: 'pi_1_secret_2', commande: COMMANDE } })
    confirmPayment.mockResolvedValue({ error: { type: 'card_error', message: 'Votre carte a été refusée.' } })
    rendrePaiement()

    const utilisateur = await choisirEtContinuer('Bancontact')
    await utilisateur.click(await screen.findByRole('button', { name: /Payer/ }))

    expect(confirmPayment).toHaveBeenCalledWith({
      elements: {},
      // Stripe revient sur la page Paiement, qui fait confirmer par le serveur
      confirmParams: { return_url: `${window.location.origin}/commandes/41/paiement` },
    })
    // Carte refusée : le message de Stripe est affiché, on peut réessayer
    expect(await screen.findByRole('alert')).toHaveTextContent('Votre carte a été refusée.')
    expect(screen.getByRole('button', { name: /Payer/ })).toBeEnabled()
  })

  it('n’affiche pas les erreurs techniques de Stripe telles quelles', async () => {
    simulerBack({ statut: 200, corps: { clientSecret: 'pi_1_secret_2', commande: COMMANDE } })
    confirmPayment.mockResolvedValue({ error: { type: 'api_error', message: 'Internal error xyz' } })
    rendrePaiement()

    const utilisateur = await choisirEtContinuer('Carte de débit')
    await utilisateur.click(await screen.findByRole('button', { name: /Payer/ }))

    const alerte = await screen.findByRole('alert')
    expect(alerte).toHaveTextContent('Le paiement n’a pas pu être effectué')
    expect(alerte).not.toHaveTextContent('xyz')
  })

  it('permet de revenir au choix du moyen de paiement', async () => {
    simulerBack({ statut: 200, corps: { clientSecret: 'pi_1_secret_2', commande: COMMANDE } })
    rendrePaiement()

    const utilisateur = await choisirEtContinuer('Carte de crédit')
    await utilisateur.click(
      await screen.findByRole('button', { name: 'Changer de moyen de paiement' }),
    )

    expect(screen.getByRole('group', { name: 'Moyen de paiement' })).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: 'Carte de crédit' })).toBeChecked()
    expect(screen.getByRole('heading', { name: 'Choix du moyen de paiement' })).toHaveFocus()
  })

  it('n’appelle pas le serveur si Stripe n’est pas configuré', async () => {
    configure.oui = false
    const faux = simulerBack({ statut: 200, corps: {} })
    rendrePaiement()

    await choisirEtContinuer('Bancontact')

    expect(screen.getByRole('alert')).toHaveTextContent(/pas disponible/)
    expect(faux).not.toHaveBeenCalledWith(expect.stringContaining('/paiement'), expect.anything())
  })

  it('signale une commande introuvable (404)', async () => {
    simulerBack({ statut: 404, corps: { message: 'Cette commande n’existe pas' } })
    rendrePaiement()

    await choisirEtContinuer('PayPal')

    expect(await screen.findByRole('alert')).toHaveTextContent(/n’existe pas/)
    expect(screen.queryByRole('group')).not.toBeInTheDocument()
  })

  it('signale une commande déjà payée (409) et propose la confirmation', async () => {
    simulerBack({ statut: 409, corps: { message: 'Cette commande n’est plus en attente de paiement' } })
    rendrePaiement()

    const utilisateur = await choisirEtContinuer('Virement bancaire')
    expect(await screen.findByRole('status')).toHaveTextContent(/n’est plus en attente/)
    await utilisateur.click(screen.getByRole('button', { name: 'Voir la confirmation' }))

    expect(
      await screen.findByRole('heading', { name: 'Page de confirmation' }),
    ).toBeInTheDocument()
  })

  it('affiche le message du serveur quand Stripe est indisponible (502)', async () => {
    simulerBack({
      statut: 502,
      corps: { message: 'Le paiement est momentanément indisponible, réessayez plus tard' },
    })
    rendrePaiement()

    await choisirEtContinuer('Carte de crédit')

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Le paiement est momentanément indisponible, réessayez plus tard',
    )
    expect(screen.getByRole('button', { name: 'Continuer' })).toBeEnabled()
  })

  it('ne présente aucun problème d’accessibilité, aux deux étapes', async () => {
    simulerBack({ statut: 200, corps: { clientSecret: 'pi_1_secret_2', commande: COMMANDE } })
    const { container } = rendrePaiement()
    expect(await problemesAccessibilite(container)).toEqual([])

    await choisirEtContinuer('Carte de crédit')
    await screen.findByTestId('formulaire-stripe')
    await waitFor(async () => expect(await problemesAccessibilite(container)).toEqual([]))
  })

  // ---- Étape 11 : retour de Stripe ----

  const RETOUR = `${chemins.paiement(41)}?payment_intent=pi_1&payment_intent_client_secret=pi_1_secret_2&redirect_status=succeeded`

  it('au retour de Stripe, fait confirmer par le serveur puis ouvre la confirmation', async () => {
    const faux = simulerBack(
      { statut: 200, corps: {} },
      { statut: 200, corps: { ...COMMANDE, statut: 'PAYEE' } },
    )
    rendrePaiement(RETOUR)

    expect(screen.getByRole('status')).toHaveTextContent('Vérification de votre paiement…')
    expect(
      await screen.findByRole('heading', { name: 'Page de confirmation' }),
    ).toBeInTheDocument()
    const confirmations = faux.mock.calls.filter(([url]) => url.endsWith('/paiement/confirmation'))
    expect(confirmations).toHaveLength(1)
    // Rien n'est envoyé : le serveur relit lui-même le paiement chez Stripe
    expect(confirmations[0][1]?.body).toBeUndefined()
    // Panier vidé par le serveur : relu pour la pastille
    expect(faux.mock.calls.filter(([url]) => url.endsWith('/api/panier')).length).toBeGreaterThan(1)
  })

  // Même avec redirect_status=succeeded, c'est le serveur qui décide
  it('propose de réessayer quand le serveur dit que le paiement n’a pas abouti', async () => {
    simulerBack(
      { statut: 200, corps: {} },
      { statut: 400, corps: { message: 'Le paiement n’a pas abouti' } },
    )
    rendrePaiement(RETOUR)

    expect(await screen.findByRole('alert')).toHaveTextContent(/n’a pas abouti. Vous pouvez réessayer/)
    expect(screen.getByRole('group', { name: 'Moyen de paiement' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Page de confirmation' })).not.toBeInTheDocument()
  })

  it('au retour de Stripe, signale une commande qui n’est plus à payer (409)', async () => {
    simulerBack({ statut: 200, corps: {} }, { statut: 409, corps: {} })
    rendrePaiement(RETOUR)

    expect(await screen.findByRole('status')).toHaveTextContent(/n’est plus en attente/)
  })

  it('au retour de Stripe, signale une vérification impossible', async () => {
    simulerBack({ statut: 200, corps: {} }, { statut: 502, corps: {} })
    rendrePaiement(RETOUR)

    expect(await screen.findByRole('alert')).toHaveTextContent(/pas pu vérifier votre paiement/)
  })

  it('sans retour de Stripe, ne demande aucune confirmation', async () => {
    const faux = simulerBack({ statut: 200, corps: {} })
    rendrePaiement()

    await screen.findByRole('group', { name: 'Moyen de paiement' })
    expect(faux.mock.calls.some(([url]) => url.endsWith('/confirmation'))).toBe(false)
  })
})
