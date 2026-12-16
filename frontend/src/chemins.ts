// Toutes les adresses du site sont écrites ici, une seule fois.
// Les composants n'écrivent jamais une adresse « à la main » : ils
// passent par ces fonctions, comme ils passent par api.ts pour le back.

export const chemins = {
  accueil: '/',
  categorie: (id: number) => `/categories/${id}`,
  produit: (categorieId: number, produitId: number) =>
    `/categories/${categorieId}/produits/${produitId}`,
  inscription: '/inscription',
  connexion: '/connexion',
  profil: '/profil',
  mentions: '/mentions-legales',
  confidentialite: '/confidentialite',
  cookies: '/cookies',
  cgv: '/conditions-generales',
  // Sprint 3 : panier, livraison, commande et paiement (US8 à US11)
  panier: '/panier',
  livraison: '/livraison',
  mesCommandes: '/mes-commandes',
  commande: (id: number) => `/commandes/${id}`,
  paiement: (id: number) => `/commandes/${id}/paiement`,
  confirmation: (id: number) => `/commandes/${id}/confirmation`,
  // Connexion ou inscription, puis retour à la page « suite » (par exemple
  // /livraison : un visiteur doit se connecter pour commander)
  connexionPuis: (suite: string) => `/connexion?suite=${encodeURIComponent(suite)}`,
  inscriptionPuis: (suite: string) => `/inscription?suite=${encodeURIComponent(suite)}`,
}

// Les mêmes adresses sous forme de modèles, pour <Route path="…"> :
// « :categorieId » est remplacé par ce qui se trouve dans l'adresse.
export const modeles = {
  categorie: '/categories/:categorieId',
  produit: '/categories/:categorieId/produits/:produitId',
  commande: '/commandes/:commandeId',
  paiement: '/commandes/:commandeId/paiement',
  confirmation: '/commandes/:commandeId/confirmation',
}

// Lit la page où aller après la connexion (« ?suite=/livraison »).
// Seulement une adresse DU SITE : « /quelque-chose », jamais « //autre-site »
// ni « https://… ». Sinon null, et la page fait comme d'habitude. Un lien
// piégé ne peut donc pas renvoyer vers un autre site après la connexion.
export function lireSuite(recherche: string): string | null {
  const suite = new URLSearchParams(recherche).get('suite')
  return suite && /^\/(?!\/)[\w\-/]*$/.test(suite) ? suite : null
}

// Lit un identifiant dans l'adresse. Tout ce qui n'est pas un nombre
// entier (« /categories/abc ») donne null : la page est introuvable.
export function lireId(texte: string | undefined): number | null {
  return texte && /^\d+$/.test(texte) ? Number(texte) : null
}
