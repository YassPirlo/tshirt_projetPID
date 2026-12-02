import EnConstruction from './EnConstruction'

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

// Commande (US11). Page provisoire : à remplacer par Lauryne.
function Recapitulatif({ commandeId, onAccueil }: Props) {
  return <EnConstruction titre={`Commande n° ${commandeId}`} onAccueil={onAccueil} />
}

export default Recapitulatif
