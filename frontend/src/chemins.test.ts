import { describe, expect, it } from 'vitest'
import { chemins, lireSuite } from './chemins'

// La page où revenir après la connexion (?suite=…) : seulement une adresse
// du site, pour qu'un lien piégé ne puisse pas renvoyer ailleurs.
describe('lireSuite', () => {
  it('accepte une page du site', () => {
    expect(lireSuite('?suite=%2Flivraison')).toBe('/livraison')
    expect(lireSuite('?suite=/commandes/41/paiement')).toBe('/commandes/41/paiement')
  })

  it('relit ce que chemins.connexionPuis écrit', () => {
    const adresse = chemins.connexionPuis(chemins.paiement(41))
    expect(lireSuite(adresse.slice(adresse.indexOf('?')))).toBe('/commandes/41/paiement')
  })

  it.each([
    '',
    '?suite=',
    '?suite=livraison',
    '?suite=%2F%2Fexemple.com',
    '?suite=https%3A%2F%2Fexemple.com',
    '?suite=%2F%5Cexemple.com',
    '?suite=javascript%3Aalert(1)',
    '?suite=%2Flivraison%3Fx%3D1',
  ])('refuse %s', (recherche) => {
    expect(lireSuite(recherche)).toBeNull()
  })
})
