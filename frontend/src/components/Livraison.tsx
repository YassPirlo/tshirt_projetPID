import EnConstruction from './EnConstruction'

type Props = {
  onAccueil: () => void
}

// Livraison (US11). Page provisoire : à remplacer par Lauryne.
function Livraison({ onAccueil }: Props) {
  return <EnConstruction titre="Livraison" onAccueil={onAccueil} />
}

export default Livraison
