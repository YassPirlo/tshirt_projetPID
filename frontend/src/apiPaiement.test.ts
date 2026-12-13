import { describe, expect, it, vi } from 'vitest'
import { ErreurHttp } from './api'
import { confirmerPaiement, moyensPaiement, payerCommande } from './apiPaiement'

// Étape 12 (US10) : les appels du paiement partent sur la bonne route,
// avec la bonne méthode, et n'envoient JAMAIS de montant.

const COMMANDE = { id: 41, statut: 'EN_ATTENTE_PAIEMENT', total: 48.93, moyenPaiement: null }

function simulerFetch(corps: unknown, status = 200) {
  const faux = vi.fn(async () => new Response(JSON.stringify(corps), { status }))
  vi.stubGlobal('fetch', faux)
  return faux
}

function premierAppel(faux: ReturnType<typeof simulerFetch>) {
  const [url, options] = faux.mock.calls[0] as unknown as [string, RequestInit]
  return {
    url,
    methode: options?.method,
    corps: options?.body ? JSON.parse(options.body as string) : undefined,
    credentials: options?.credentials,
  }
}

describe('apiPaiement', () => {
  it('démarre le paiement avec POST et le seul moyen choisi', async () => {
    const faux = simulerFetch({ clientSecret: 'pi_1_secret_2', commande: COMMANDE })

    const reponse = await payerCommande(41, 'BANCONTACT')

    expect(premierAppel(faux)).toEqual({
      url: '/api/commandes/41/paiement',
      methode: 'POST',
      corps: { moyen: 'BANCONTACT' },
      // Le cookie de session part avec la requête : c'est lui qui dit à
      // qui est la commande
      credentials: 'include',
    })
    expect(reponse.clientSecret).toBe('pi_1_secret_2')
  })

  it('confirme le paiement avec POST, sans aucun corps', async () => {
    const faux = simulerFetch({ ...COMMANDE, statut: 'PAYEE' })

    const commande = await confirmerPaiement(41)

    expect(premierAppel(faux)).toEqual({
      url: '/api/commandes/41/paiement/confirmation',
      methode: 'POST',
      corps: undefined,
      credentials: 'include',
    })
    expect(commande.statut).toBe('PAYEE')
  })

  it('transmet le code et le message d’erreur du serveur', async () => {
    simulerFetch({ message: 'Cette commande n’est plus en attente de paiement' }, 409)

    const erreur = await payerCommande(41, 'PAYPAL').catch((e: unknown) => e)

    expect(erreur).toBeInstanceOf(ErreurHttp)
    expect(erreur).toMatchObject({
      statut: 409,
      message: 'Cette commande n’est plus en attente de paiement',
    })
  })

  // Les codes doivent rester ceux de backend/model/MoyenPaiement.java
  it('propose les six moyens du back, carte et Bancontact via Stripe', () => {
    expect(moyensPaiement.map((m) => m.code)).toEqual([
      'CARTE_CREDIT',
      'CARTE_DEBIT',
      'BANCONTACT',
      'PAYPAL',
      'VIREMENT',
      'PAYSAFECARD',
    ])
    expect(moyensPaiement.filter((m) => m.viaStripe).map((m) => m.code)).toEqual([
      'CARTE_CREDIT',
      'CARTE_DEBIT',
      'BANCONTACT',
    ])
  })
})
