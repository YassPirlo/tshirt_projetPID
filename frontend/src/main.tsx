import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
// Police Barlow hébergée avec le site (paquet @fontsource) au lieu de
// Google Fonts : le visiteur ne contacte aucun serveur tiers (RGPD)
import '@fontsource/barlow/400.css'
import '@fontsource/barlow/500.css'
import '@fontsource/barlow/600.css'
import '@fontsource/barlow/700.css'
import '@fontsource/archivo-black/400.css'
import './index.css'
import App from './App.tsx'
import { FournisseurAuth } from './FournisseurAuth.tsx'
import { FournisseurPanier } from './FournisseurPanier.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {/* FournisseurAuth entoure toute l'application : useAuth() ne
        fonctionne que pour les composants placés à l'intérieur. */}
    <FournisseurAuth>
      {/* FournisseurPanier : le panier est lu au démarrage et partagé par
          l'en-tête, la fiche produit et la page Panier (US8, US9) */}
      <FournisseurPanier>
        {/* BrowserRouter relie l'application à la barre d'adresse : chaque
            page a sa propre adresse, sans rechargement */}
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </FournisseurPanier>
    </FournisseurAuth>
  </StrictMode>,
)
