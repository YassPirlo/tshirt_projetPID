// L'adresse affichée (chemin et ?paramètres), pour vérifier par exemple
// qu'un visiteur part vers /connexion?suite=… et non vers /connexion seul.

import { useLocation } from 'react-router'

export function Adresse() {
  const { pathname, search } = useLocation()
  return <p data-testid="adresse">{pathname + search}</p>
}
