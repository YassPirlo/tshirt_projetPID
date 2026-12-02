import EnConstruction from './EnConstruction'

type Props = {
  onAccueil: () => void
}

// Mon panier (US8, US9). Page provisoire : à remplacer par Loïc.
function Panier({ onAccueil }: Props) {
  return <EnConstruction titre="Mon panier" onAccueil={onAccueil} />
}

export default Panier
