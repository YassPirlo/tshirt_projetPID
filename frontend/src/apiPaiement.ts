// Paiement d'une commande (US10) : les moyens proposés et l'appel au back.
import { envoyer, ErreurHttp } from './api'

// Codes acceptés par le back (backend : model/MoyenPaiement.java)
export type CodeMoyenPaiement =
  | 'CARTE_CREDIT'
  | 'CARTE_DEBIT'
  | 'BANCONTACT'
  | 'PAYPAL'
  | 'VIREMENT'
  | 'PAYSAFECARD'

export type MoyenPaiement = {
  code: CodeMoyenPaiement
  nom: string
  // Phrase affichée sous le moyen, pour savoir à quoi s'attendre
  aide: string
  // Carte et Bancontact passent par Stripe ; les autres sont simulés
  viaStripe: boolean
}

// Dans l'ordre de la page, avec les mêmes noms que le back et que les
// conditions générales (ConditionsGenerales.tsx)
export const moyensPaiement: MoyenPaiement[] = [
  {
    code: 'CARTE_CREDIT',
    nom: 'Carte de crédit',
    aide: 'Visa, Mastercard… Saisie sécurisée chez Stripe.',
    viaStripe: true,
  },
  {
    code: 'CARTE_DEBIT',
    nom: 'Carte de débit',
    aide: 'Saisie sécurisée chez Stripe.',
    viaStripe: true,
  },
  {
    code: 'BANCONTACT',
    nom: 'Bancontact',
    aide: 'Saisie chez Stripe, puis validation auprès de votre banque.',
    viaStripe: true,
  },
  {
    code: 'PAYPAL',
    nom: 'PayPal',
    aide: 'Simulé (projet d’école) : la commande est payée immédiatement.',
    viaStripe: false,
  },
  {
    code: 'VIREMENT',
    nom: 'Virement bancaire',
    aide: 'Simulé (projet d’école) : la commande est payée immédiatement.',
    viaStripe: false,
  },
  {
    code: 'PAYSAFECARD',
    nom: 'Paysafecard',
    aide: 'Simulé (projet d’école) : la commande est payée immédiatement.',
    viaStripe: false,
  },
]

// La partie de la commande dont la page Paiement a besoin. Le back renvoie
// la commande complète (format Commande du contrat, type complet dans
// apiCommande.ts de Lauryne) : ces champs en font partie.
export type CommandeAPayer = {
  id: number
  statut: string
  total: number
  moyenPaiement: string | null
}

// clientSecret : rempli pour la carte et Bancontact (le formulaire de
// Stripe en a besoin pour finir CE paiement), null pour un moyen simulé
// (la commande est alors déjà payée).
export type ReponsePaiement = {
  clientSecret: string | null
  commande: CommandeAPayer
}

// POST /api/commandes/{id}/paiement. Aucun montant n'est envoyé : le
// serveur prend le total de la commande en base.
// ErreurHttp : 400 moyen refusé, 404 commande introuvable (ou d'un autre),
// 409 plus en attente de paiement, 502 Stripe indisponible.
export const payerCommande = async (
  commandeId: number,
  moyen: CodeMoyenPaiement,
  signal?: AbortSignal,
) => {
  const reponse = await envoyer<ReponsePaiement>(
    'POST',
    `/api/commandes/${commandeId}/paiement`,
    { moyen },
    signal,
  )
  // Le back renvoie toujours un corps en cas de succès
  if (!reponse) throw new ErreurHttp(500)
  return reponse
}

// Étape 11 : POST /api/commandes/{id}/paiement/confirmation, sans corps.
// Appelé quand Stripe renvoie la personne sur la page Paiement. Le serveur
// relit le paiement chez Stripe ; s'il a abouti, la commande passe PAYEE et
// le panier est vidé. Renvoie la commande.
// ErreurHttp : 400 paiement non abouti, 404 commande introuvable (ou d'un
// autre), 409 commande expédiée ou annulée, 502 Stripe indisponible.
export const confirmerPaiement = async (commandeId: number, signal?: AbortSignal) => {
  const commande = await envoyer<CommandeAPayer>(
    'POST',
    `/api/commandes/${commandeId}/paiement/confirmation`,
    undefined,
    signal,
  )
  if (!commande) throw new ErreurHttp(500)
  return commande
}
