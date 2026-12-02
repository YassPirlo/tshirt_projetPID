type Props = {
  titre: string
  onAccueil: () => void
}

// Page provisoire du sprint 3 : chaque page du panier, de la livraison et
// du paiement l'affiche tant que son auteur ne l'a pas écrite. Elle a déjà
// un vrai titre de niveau 1, pour que la navigation et l'accessibilité
// fonctionnent dès maintenant.
function EnConstruction({ titre, onAccueil }: Props) {
  return (
    <section className="page-texte" aria-labelledby="titre-en-construction">
      <h1 id="titre-en-construction">{titre}</h1>
      <p className="page-texte-date">Cette page est en construction.</p>
      <button type="button" className="bouton" onClick={onAccueil}>
        Retour à l’accueil
      </button>
    </section>
  )
}

export default EnConstruction
