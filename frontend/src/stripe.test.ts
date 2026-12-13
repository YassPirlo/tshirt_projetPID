import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

// Étape 12 (US10) : chargement de Stripe.js. Le vrai script n'est jamais
// chargé ici : loadStripe est remplacé par un faux.
const loadStripe = vi.fn(async () => ({ faux: 'stripe' }))
vi.mock('@stripe/stripe-js/pure', () => ({ loadStripe }))

// stripe.ts lit la clé au moment où il est importé : on le réimporte
// après avoir choisi la clé
async function importerAvecCle(cle: string) {
  vi.stubEnv('VITE_STRIPE_PUBLISHABLE_KEY', cle)
  vi.resetModules()
  return import('./stripe')
}

describe('stripe', () => {
  beforeEach(() => loadStripe.mockClear())
  afterEach(() => vi.unstubAllEnvs())

  it('ne charge rien tant qu’on ne paie pas', async () => {
    await importerAvecCle('pk_test_123')

    expect(loadStripe).not.toHaveBeenCalled()
  })

  it('charge Stripe.js avec la clé publique, une seule fois', async () => {
    const { chargerStripe, stripeConfigure } = await importerAvecCle('pk_test_123')

    expect(stripeConfigure()).toBe(true)
    const premier = chargerStripe()
    const second = chargerStripe()

    expect(second).toBe(premier)
    expect(await premier).toEqual({ faux: 'stripe' })
    expect(loadStripe).toHaveBeenCalledTimes(1)
    expect(loadStripe).toHaveBeenCalledWith('pk_test_123')
  })

  // Membre de l'équipe sans frontend/.env.local : la page Paiement le sait
  // et ne propose pas le formulaire de Stripe
  it('sans clé, ne charge jamais Stripe.js', async () => {
    const { chargerStripe, stripeConfigure } = await importerAvecCle('')

    expect(stripeConfigure()).toBe(false)
    expect(await chargerStripe()).toBeNull()
    expect(loadStripe).not.toHaveBeenCalled()
  })
})
