import EnConstruction from './EnConstruction'

type Props = {
  onAccueil: () => void
}

// Mes commandes (US11). Page provisoire : à remplacer par Lauryne.
function MesCommandes({ onAccueil }: Props) {
  return <EnConstruction titre="Mes commandes" onAccueil={onAccueil} />
}

export default MesCommandes
