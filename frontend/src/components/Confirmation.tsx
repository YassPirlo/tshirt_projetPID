import EnConstruction from './EnConstruction'

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

// Confirmation de la commande (US10). Page provisoire : à remplacer par Lauryne.
function Confirmation({ commandeId, onAccueil }: Props) {
  return <EnConstruction titre={`Confirmation de la commande n° ${commandeId}`} onAccueil={onAccueil} />
}

export default Confirmation
