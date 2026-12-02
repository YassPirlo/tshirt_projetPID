import EnConstruction from './EnConstruction'

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

// Paiement de la commande (US10). Page provisoire : à remplacer par Yassine.
function Paiement({ commandeId, onAccueil }: Props) {
  return <EnConstruction titre={`Paiement de la commande n° ${commandeId}`} onAccueil={onAccueil} />
}

export default Paiement
