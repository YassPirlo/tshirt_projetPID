// Appels à l'API de la livraison et des commandes (US10, US11).
//
// Même principe que apiPanier.ts : les types suivent le contrat (onglet
// « Règles communes » des consignes du sprint 3), et le front ne calcule
// jamais un prix lui-même. Les frais de port et le total d'une commande
// viennent du serveur, qui les relit dans l'enum Transporteur.

import { ErreurHttp, envoyer, lireJson } from './api'

// GET /api/livraison/transporteurs : un mode de livraison proposé.
// « code » est celui qu'on renvoie à la création de la commande
// (BPOST_DOMICILE, POINT_RELAIS, RETRAIT).
export type Transporteur = {
  code: string
  nom: string
  frais: number
  delai: string
}

export type StatutCommande =
  | 'EN_ATTENTE_PAIEMENT'
  | 'PAYEE'
  | 'EXPEDIEE'
  | 'ANNULEE'

// Le statut s'affiche toujours en toutes lettres : la couleur ne fait
// qu'accompagner le mot, jamais le remplacer.
export const LIBELLES_STATUT: Record<StatutCommande, string> = {
  EN_ATTENTE_PAIEMENT: 'En attente de paiement',
  PAYEE: 'Payée',
  EXPEDIEE: 'Expédiée',
  ANNULEE: 'Annulée',
}

export type AdresseLivraison = {
  prenom: string
  nom: string
  email: string
  adresse: string
  codePostal: string
  ville: string
  // Code pays à deux lettres (BE)
  pays: string
}

// Une ligne telle qu'elle était au moment de la commande : nom et prix
// sont copiés, ils ne changent plus si le produit change ensuite.
export type LigneCommande = {
  nom: string
  prixUnitaire: number
  quantite: number
  total: number
}

export type Commande = {
  id: number
  // Date ISO sans fuseau, par exemple « 2026-12-08T14:32:00 »
  date: string
  statut: StatutCommande
  lignes: LigneCommande[]
  sousTotal: number
  transporteur: { code: string; nom: string }
  fraisPort: number
  total: number
  adresseLivraison: AdresseLivraison
  // null tant que la commande n'est pas payée
  moyenPaiement: string | null
}

// Ce que le front envoie pour créer une commande. Ni prix, ni articles,
// ni frais : le serveur les prend dans le panier de la session et dans
// l'enum Transporteur.
export type DemandeCommande = {
  transporteur: string
  adresseLivraison: AdresseLivraison
}

// GET /api/livraison/transporteurs : les modes de livraison, avec délai et
// frais. Route publique.
export const getTransporteurs = (signal?: AbortSignal) =>
  lireJson<Transporteur[]>('/api/livraison/transporteurs', signal)

// POST /api/commandes : crée la commande à partir du panier de la session.
// Lève une ErreurHttp 400 si le panier est vide, si un champ est refusé,
// si le transporteur est inconnu ou si l'adresse n'existe pas : le back
// renvoie alors une phrase prévue pour être affichée (e.message).
export const creerCommande = async (
  demande: DemandeCommande,
  signal?: AbortSignal,
) => {
  const commande = await envoyer<Commande>('POST', '/api/commandes', demande, signal)
  // Le back renvoie toujours la commande créée (201)
  if (!commande) throw new ErreurHttp(500)
  return commande
}

// GET /api/commandes/{id} : le récapitulatif d'une commande. Lève une
// ErreurHttp 404 si elle n'existe pas ou si ce n'est pas la sienne : le
// back ne distingue pas les deux cas, la page non plus.
export const getCommande = (id: number, signal?: AbortSignal) =>
  lireJson<Commande>(`/api/commandes/${id}`, signal)

// GET /api/commandes : les commandes du membre connecté, les plus récentes
// d'abord. Lève une ErreurHttp 401 pour un visiteur.
// Pourquoi une commande n'a pas pu être lue, pour choisir le message :
//  - 404 : inexistante, ou celle d'un autre compte (le back ne distingue
//    pas les deux cas, les pages non plus) ;
//  - 401 : personne n'est connecté (session expirée, déconnexion) ;
//  - autre : réseau ou serveur.
export type ErreurLecture = 'introuvable' | 'connexion' | 'reseau'

export const erreurLecture = (e: unknown): ErreurLecture => {
  if (e instanceof ErreurHttp && e.statut === 404) return 'introuvable'
  if (e instanceof ErreurHttp && e.statut === 401) return 'connexion'
  return 'reseau'
}

export const getMesCommandes = (signal?: AbortSignal) =>
  lireJson<Commande[]>('/api/commandes', signal)

// « 8 décembre 2026 à 14:32 ». La date du back n'a pas de fuseau : elle
// est lue telle quelle, comme l'heure du serveur.
const formatDate = new Intl.DateTimeFormat('fr-BE', {
  dateStyle: 'long',
  timeStyle: 'short',
})

export const formaterDate = (iso: string) => formatDate.format(new Date(iso))