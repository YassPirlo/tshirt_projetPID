// Affiche une page du tunnel de commande (US10, US11) avec ses contextes
// (connexion, panier) et un routeur en mémoire. Les autres pages du tunnel
// sont remplacées par un simple titre, pour vérifier qu'on y arrive.

import { render } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { chemins, modeles } from '../chemins'
import { FournisseurAuth } from '../FournisseurAuth'
import { FournisseurPanier } from '../FournisseurPanier'
import { Adresse } from './Adresse'

export function rendreCommande(adresse: string, modele: string, page: ReactNode) {
  const autres: Record<string, string> = {
    [chemins.livraison]: 'Page Livraison',
    [chemins.connexion]: 'Page Connexion',
    [chemins.inscription]: 'Page Inscription',
    [chemins.mesCommandes]: 'Page Mes commandes',
    [modeles.commande]: 'Page Récapitulatif',
    [modeles.paiement]: 'Page Paiement',
    [modeles.confirmation]: 'Page Confirmation',
  }
  delete autres[modele]

  return render(
    <FournisseurAuth>
      <FournisseurPanier>
        <MemoryRouter initialEntries={[adresse]}>
          <Routes>
            <Route path={modele} element={page} />
            {Object.entries(autres).map(([chemin, titre]) => (
              <Route key={chemin} path={chemin} element={<h1>{titre}</h1>} />
            ))}
          </Routes>
          <Adresse />
        </MemoryRouter>
      </FournisseurPanier>
    </FournisseurAuth>,
  )
}
