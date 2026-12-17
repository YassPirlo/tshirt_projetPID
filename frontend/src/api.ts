// Tout ce qui parle au back-end est regroupé ici : les types renvoyés par
// l'API et les fonctions d'appel. Les composants n'écrivent jamais d'URL.

// Par défaut, les appels partent vers /api sur le serveur Vite, qui les
// transmet au back (voir le proxy dans vite.config.ts). Le navigateur ne
// parle qu'à une seule adresse : pas de blocage CORS, même si le site est
// ouvert via 127.0.0.1 ou si Vite démarre sur un autre port que 5173.
// Pour viser un autre back, définir VITE_API_URL dans un fichier .env.
const API_URL = import.meta.env.VITE_API_URL ?? ''

export type Categorie = {
  id: number
  nom: string
}

export type Marque = {
  id: number
  nom: string
}

export type Produit = {
  id: number
  nom: string
  prix: number
  imageUrl: string
  // Champs facultatifs : certains produits de test n'ont pas de fiche détaillée.
  description?: string
  matiere?: string
  entretien?: string
  marque: Marque
  // Renvoyée par le back sur le détail d'un produit. Sert à corriger une
  // adresse qui placerait le produit dans la mauvaise catégorie.
  categorie?: Categorie
}

// Compte client (US4 à US7). Le mot de passe n'y figure pas : le back
// ne le renvoie jamais, même haché.
export type Utilisateur = {
  id: number
  email: string
  nom: string
  prenom: string
  // US5 : demandés à l'inscription
  adresse: string
  codePostal: string
  ville: string
  // Code pays à deux lettres (BE). Seule la Belgique pour l'instant.
  pays: string
}

// Erreur qui conserve le code HTTP, pour que l'appelant puisse réagir
// différemment selon le cas : 409 = email déjà pris (US5),
// 401 = identifiants refusés (US4) ou personne de connecté (profil, US6).
export class ErreurHttp extends Error {
  readonly statut: number

  constructor(statut: number, message?: string) {
    super(message ?? 'Erreur ' + statut)
    this.statut = statut
  }
}

// credentials: 'include' est indispensable dès qu'il y a une session :
// sans lui, le navigateur n'envoie pas le cookie JSESSIONID et le back
// considère chaque appel comme anonyme. On le met sur TOUS les appels,
// pas seulement ceux du compte, pour ne pas avoir à y penser plus tard.
const optionsCommunes: RequestInit = { credentials: 'include' }

// Lit une réponse JSON et lève une erreur si le serveur répond 4xx ou 5xx.
// Le signal permet d'annuler la requête si l'utilisateur change d'avis.
// Exportée pour apiPanier.ts, apiCommande.ts et apiPaiement.ts (sprint 3).
export async function lireJson<T>(chemin: string, signal?: AbortSignal): Promise<T> {
  const reponse = await fetch(API_URL + chemin, { ...optionsCommunes, signal })
  if (!reponse.ok) throw new ErreurHttp(reponse.status)
  return reponse.json()
}

// Envoie du JSON au back. Utilisé par l'inscription (US5), la connexion
// (US4), le profil (US6), la déconnexion (US7), et au sprint 3 par le
// panier (PATCH pour la quantité, DELETE pour retirer une ligne), la
// commande et le paiement.
//
// Le back peut répondre sans corps (déconnexion) : on renvoie alors null,
// d'où le type de retour T | null.
export async function envoyer<T>(
  methode: 'POST' | 'PUT' | 'PATCH' | 'DELETE',
  chemin: string,
  corps?: unknown,
  signal?: AbortSignal,
): Promise<T | null> {
  const reponse = await fetch(API_URL + chemin, {
    ...optionsCommunes,
    method: methode,
    headers: { 'Content-Type': 'application/json' },
    body: corps === undefined ? undefined : JSON.stringify(corps),
    signal,
  })

  if (!reponse.ok) {
    // On tente de lire le message d'erreur du back s'il en a mis un,
    // sinon on garde le message par défaut lié au code HTTP.
    let message: string | undefined
    try {
      const donnees = await reponse.json()
      if (typeof donnees?.message === 'string') message = donnees.message
    } catch {
      // Réponse sans JSON exploitable : on ignore.
    }
    throw new ErreurHttp(reponse.status, message)
  }

  // 204 No Content, ou corps vide : rien à décoder.
  if (reponse.status === 204) return null
  const texte = await reponse.text()
  return texte ? (JSON.parse(texte) as T) : null
}

// POST en JSON : le cas le plus courant, gardé tel quel pour ne pas
// changer les appels déjà écrits.
const envoyerJson = <T>(chemin: string, corps?: unknown, signal?: AbortSignal) =>
  envoyer<T>('POST', chemin, corps, signal)

export { envoyerJson }

// US1
export const getCategories = (signal?: AbortSignal) =>
  lireJson<Categorie[]>('/api/categories', signal)

// US2
export const getProduitsDeCategorie = (id: number, signal?: AbortSignal) =>
  lireJson<Produit[]>(`/api/categories/${id}/produits`, signal)

// US3
export const getProduit = (id: number, signal?: AbortSignal) =>
  lireJson<Produit>(`/api/produits/${id}`, signal)

// Les villes d'un code postal belge, par ordre alphabétique
// (4000 -> Glain, Liège, Rocourt). Liste vide si le code n'existe pas.
export const getLocalites = (codePostal: string, signal?: AbortSignal) =>
  lireJson<string[]>(`/api/localites?codePostal=${encodeURIComponent(codePostal)}`, signal)

// Une rue proposée pendant la saisie de l'adresse
export type Rue = {
  nom: string
  codePostal: string
  ville: string
}

// Suggestions de rues (OpenStreetMap, via Photon côté back). Avec un code
// postal à 4 chiffres, seules les rues de ce code. Lève une ErreurHttp 502
// si le service est indisponible : le formulaire s'en passe alors.
export const getRues = (debut: string, codePostal: string, signal?: AbortSignal) =>
  lireJson<Rue[]>(
    `/api/rues?q=${encodeURIComponent(debut)}&codePostal=${encodeURIComponent(codePostal)}`,
    signal,
  )

// La rue existe-t-elle dans ce code postal ? (OpenStreetMap, via Photon
// côté back). Le back refuse de toute façon une rue inconnue à l'envoi du
// formulaire : ceci sert à le dire dès qu'on quitte le champ. Lève une
// ErreurHttp 502 si le service est indisponible.
export const verifierRue = async (rue: string, codePostal: string, signal?: AbortSignal) => {
  const reponse = await lireJson<{ existe: boolean }>(
    `/api/rues/existe?adresse=${encodeURIComponent(rue)}&codePostal=${encodeURIComponent(codePostal)}`,
    signal,
  )
  return reponse.existe
}

// US6 : le compte actuellement connecté, d'après le cookie de session.
// Lève une ErreurHttp 401 si personne n'est connecté : c'est ce que
// ContexteAuth utilise au démarrage pour savoir s'il reste une session.
export const getProfil = (signal?: AbortSignal) =>
  lireJson<Utilisateur>('/api/profil', signal)

// US6 : les informations modifiables du profil. Ni id ni mot de passe :
// le back modifie toujours le compte de la session, et le mot de passe
// se change à part (changerMotDePasse).
export type ModificationProfil = Omit<Utilisateur, 'id'>

// US6 : enregistre les nouvelles informations et renvoie le compte à jour.
// Lève une ErreurHttp 409 si l'email est pris par un autre compte, 400 si
// un champ est refusé, 401 si la session a expiré.
export const modifierProfil = async (
  modification: ModificationProfil,
  signal?: AbortSignal,
) => {
  const compte = await envoyer<Utilisateur>('PUT', '/api/profil', modification, signal)
  // Le back renvoie toujours le compte en cas de succès
  if (!compte) throw new ErreurHttp(500)
  return compte
}

// Change le mot de passe du compte connecté (le back répond 204).
// Lève une ErreurHttp 400 si le mot de passe actuel est faux ou si le
// nouveau est refusé, 401 si la session a expiré.
export const changerMotDePasse = async (
  ancienMotDePasse: string,
  nouveauMotDePasse: string,
  signal?: AbortSignal,
) => {
  await envoyer<void>(
    'PUT',
    '/api/profil/mot-de-passe',
    { ancienMotDePasse, nouveauMotDePasse },
    signal,
  )
}

// US7 : ferme la session côté serveur (le back répond 204, sans corps).
// Lève une ErreurHttp si le serveur refuse, ou une TypeError s'il est
// injoignable : l'appelant doit alors rester connecté.
export const deconnecter = (signal?: AbortSignal) =>
  envoyerJson<void>('/api/deconnexion', undefined, signal)

// Prix à la française : « 19,99 € » et non « 19.99 € »
const formatEuro = new Intl.NumberFormat('fr-FR', {
  style: 'currency',
  currency: 'EUR',
})

export const formaterPrix = (prix: number) => formatEuro.format(prix)
