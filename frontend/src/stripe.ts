// Chargement de Stripe.js (US10), le script de Stripe qui affiche le
// formulaire de carte et de Bancontact.
//
// On importe la version « pure » : le script n'est PAS chargé au démarrage
// du site, seulement au premier appel de chargerStripe(), c'est-à-dire
// quand la personne paie par carte ou Bancontact. Stripe.js dépose des
// cookies antifraude : la page Cookies promet qu'ils ne le sont que sur la
// page Paiement, et c'est ce qui le garantit.
import type { Stripe } from '@stripe/stripe-js'
import { loadStripe } from '@stripe/stripe-js/pure'

// Clé PUBLIQUE de test (pk_test_…), dans frontend/.env.local : voir le
// README. Jamais la clé secrète, qui reste sur le serveur.
const clePublique: string | undefined = import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY

export const stripeConfigure = () => Boolean(clePublique)

// Un seul chargement pour toute la visite, même si on paie plusieurs fois
let chargement: Promise<Stripe | null> | null = null

export function chargerStripe(): Promise<Stripe | null> {
  if (!clePublique) return Promise.resolve(null)
  chargement ??= loadStripe(clePublique)
  return chargement
}
