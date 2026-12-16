import { describe, expect, it } from 'vitest'
import { nomDeRue } from './rue'

describe('nomDeRue', () => {
  it('retire le numéro de maison et la boîte', () => {
    expect(nomDeRue('Rue Saint-Gilles 12')).toBe('Rue Saint-Gilles')
    expect(nomDeRue('Avenue Louise 54A')).toBe('Avenue Louise')
    expect(nomDeRue('  Rue  du Pont 12 / 3 ')).toBe('Rue du Pont')
    expect(nomDeRue('12, rue Haute')).toBe('rue Haute')
  })

  it('garde les accents et les apostrophes', () => {
    expect(nomDeRue('Chaussée d’Alsemberg 7')).toBe('Chaussée d’Alsemberg')
  })
})
