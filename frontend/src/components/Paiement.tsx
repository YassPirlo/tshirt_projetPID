// Paiement d'une commande (US10), sur /commandes/:id/paiement.
//
// Deux temps :
//  1. Choix du moyen de paiement (boutons radio dans un fieldset). Le
//     serveur démarre le paiement : POST /api/commandes/{id}/paiement.
//  2. Selon la réponse :
//     - moyen simulé (PayPal, virement, Paysafecard) : la commande est déjà
//       payée, on ouvre directement la page de confirmation ;
//     - carte ou Bancontact : on affiche le formulaire de Stripe (Payment
//       Element). La personne y tape ses données, qui partent directement
//       chez Stripe : elles ne passent JAMAIS par notre serveur.
//  3. Stripe renvoie ensuite la personne ICI, avec ?redirect_status=… dans
//     l'adresse (étape 11). La page demande au serveur de confirmer :
//     POST /api/commandes/{id}/paiement/confirmation. Le serveur vérifie
//     le paiement chez Stripe et, s'il a abouti, marque la commande payée
//     et vide le panier. La page ouvre alors la confirmation. Sinon, elle
//     propose de réessayer.
//
// Le montant n'est jamais envoyé par cette page : le serveur prend le total
// de la commande en base.

import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Elements, PaymentElement, useElements, useStripe } from '@stripe/react-stripe-js'
import type { Appearance, StripePaymentElementOptions } from '@stripe/stripe-js'
import { useNavigate, useSearchParams } from 'react-router'
import { ErreurHttp, formaterPrix } from '../api'
import {
  confirmerPaiement,
  moyensPaiement,
  payerCommande,
  type CodeMoyenPaiement,
  type MoyenPaiement,
} from '../apiPaiement'
import { chemins } from '../chemins'
import ConnexionRequise from './ConnexionRequise'
import { usePanier } from '../ContextePanier'
import { chargerStripe, stripeConfigure } from '../stripe'

const SERVEUR_INJOIGNABLE =
  'Le paiement n’a pas pu démarrer. Vérifiez votre connexion internet et réessayez.'
const PAIEMENT_NON_ABOUTI =
  'Le paiement n’a pas abouti. Vous pouvez réessayer, avec le même moyen de paiement ou un autre.'
const VERIFICATION_IMPOSSIBLE =
  'Nous n’avons pas pu vérifier votre paiement. Vérifiez votre connexion internet, puis rechargez la page.'
const STRIPE_NON_CONFIGURE =
  'Le paiement par carte et Bancontact n’est pas disponible pour le moment. Choisissez un autre moyen de paiement.'

// Le formulaire de Stripe aux couleurs du site (fond sombre, texte crème).
// Il est affiché dans un cadre (iframe) de Stripe : il ne voit pas notre
// CSS, on lui passe donc les couleurs ici (valeurs de index.css).
const apparence: Appearance = {
  theme: 'night',
  variables: {
    colorPrimary: '#f3f2de',
    colorBackground: '#1e1a17',
    colorText: '#f3f2de',
    colorTextSecondary: '#b5ac99',
    colorDanger: '#ff6b5b',
    fontFamily: "'Helvetica Neue', Arial, sans-serif",
    borderRadius: '0px',
  },
}

// Sans cela, Stripe ajoute de lui-même « Link » (enregistrer e-mail et
// téléphone chez Stripe pour payer plus vite), Apple Pay et Google Pay.
// Ils ne font pas partie des moyens prévus, et Link enverrait à Stripe des
// données que la page Confidentialité ne mentionne pas.
const OPTIONS_FORMULAIRE: StripePaymentElementOptions = {
  wallets: { link: 'never', applePay: 'never', googlePay: 'never' },
}

// Ce que la page garde quand le paiement passe par Stripe
type PaiementStripe = {
  clientSecret: string
  total: number
  moyen: MoyenPaiement
}

type Props = {
  // Lu dans l'adresse par App.tsx (toujours un nombre entier)
  commandeId: number
  onAccueil: () => void
}

function Paiement({ commandeId, onAccueil }: Props) {
  const navigate = useNavigate()
  const { rafraichirPanier } = usePanier()
  // Stripe ajoute redirect_status (et l'identifiant du paiement) à
  // l'adresse de retour. On ne se sert que de sa PRÉSENCE : le serveur
  // décide seul si le paiement a abouti.
  const [parametres] = useSearchParams()
  const retourDeStripe = parametres.has('redirect_status')

  const [moyen, setMoyen] = useState<CodeMoyenPaiement | null>(null)
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState<string | null>(null)
  // 404 : commande inexistante, ou passée par quelqu'un d'autre
  const [introuvable, setIntrouvable] = useState(false)
  // 401 : personne n'est connecté (session expirée, déconnexion)
  const [connexionRequise, setConnexionRequise] = useState(false)
  // 409 : la commande est déjà payée (ou expédiée, annulée)
  const [dejaPayee, setDejaPayee] = useState(false)
  const [stripe, setStripe] = useState<PaiementStripe | null>(null)
  // Retour de Stripe : vérification en cours auprès du serveur
  const [verification, setVerification] = useState(retourDeStripe)

  // Retour de Stripe : confirmer le paiement auprès du serveur, une seule
  // fois. La référence évite un second appel quand React relance l'effet
  // (StrictMode, en développement) ; le serveur l'accepterait de toute
  // façon : confirmer une commande déjà payée ne fait pas d'erreur.
  const confirmationLancee = useRef(false)
  useEffect(() => {
    if (!retourDeStripe || confirmationLancee.current) return
    confirmationLancee.current = true
    const verifier = async () => {
      try {
        await confirmerPaiement(commandeId)
        // Panier vidé par le serveur : on met à jour la pastille.
        // replace : « Précédent » ne ramène pas sur cette adresse de retour.
        await rafraichirPanier()
        navigate(chemins.confirmation(commandeId), { replace: true })
        return
      } catch (e) {
        if (e instanceof ErreurHttp && e.statut === 404) setIntrouvable(true)
        else if (e instanceof ErreurHttp && e.statut === 401) setConnexionRequise(true)
        else if (e instanceof ErreurHttp && e.statut === 409) setDejaPayee(true)
        else if (e instanceof ErreurHttp && e.statut === 400) setErreur(PAIEMENT_NON_ABOUTI)
        else setErreur(VERIFICATION_IMPOSSIBLE)
      }
      setVerification(false)
      // On retire les paramètres de Stripe de l'adresse : recharger la page
      // ne relance pas la vérification, et l'adresse reste propre.
      navigate(chemins.paiement(commandeId), { replace: true })
    }
    void verifier()
  }, [retourDeStripe, commandeId, navigate, rafraichirPanier])

  // Au passage d'une étape à l'autre, le focus va sur le titre de la
  // nouvelle étape : un lecteur d'écran annonce où l'on est.
  const titreCarte = useRef<HTMLHeadingElement>(null)
  const titreChoix = useRef<HTMLHeadingElement>(null)
  const etaitSurStripe = useRef(false)
  useEffect(() => {
    if (stripe) titreCarte.current?.focus()
    else if (etaitSurStripe.current) titreChoix.current?.focus()
    etaitSurStripe.current = stripe !== null
  }, [stripe])

  async function continuer(evenement: FormEvent<HTMLFormElement>) {
    evenement.preventDefault()
    if (envoi) return
    const choisi = moyensPaiement.find((m) => m.code === moyen)
    if (!choisi) {
      setErreur('Choisissez un moyen de paiement.')
      return
    }
    if (choisi.viaStripe && !stripeConfigure()) {
      setErreur(STRIPE_NON_CONFIGURE)
      return
    }

    setEnvoi(true)
    setErreur(null)
    try {
      const reponse = await payerCommande(commandeId, choisi.code)
      if (reponse.clientSecret) {
        setStripe({
          clientSecret: reponse.clientSecret,
          total: reponse.commande.total,
          moyen: choisi,
        })
        setEnvoi(false)
        return
      }
      // Moyen simulé : la commande est payée et le serveur a vidé le
      // panier. On met à jour la pastille de l'en-tête, puis on affiche
      // la confirmation.
      await rafraichirPanier()
      navigate(chemins.confirmation(commandeId))
    } catch (e) {
      if (e instanceof ErreurHttp && e.statut === 404) setIntrouvable(true)
      else if (e instanceof ErreurHttp && e.statut === 401) setConnexionRequise(true)
      else if (e instanceof ErreurHttp && e.statut === 409) setDejaPayee(true)
      // 400, 502 : le back renvoie une phrase prévue pour être affichée
      else if (e instanceof ErreurHttp && (e.statut === 400 || e.statut === 502))
        setErreur(e.message)
      else setErreur(SERVEUR_INJOIGNABLE)
      setEnvoi(false)
    }
  }

  const titre = `Paiement de la commande n° ${commandeId}`

  if (connexionRequise) {
    return (
      <ConnexionRequise
        titre={titre}
        message="Connectez-vous pour payer cette commande."
        suite={chemins.paiement(commandeId)}
        onAccueil={onAccueil}
      />
    )
  }

  if (introuvable) {
    return (
      <section className="formulaire" aria-labelledby="titre-paiement">
        <h1 id="titre-paiement">{titre}</h1>
        <p className="message message--erreur" role="alert">
          Cette commande n’existe pas, ou elle a été passée depuis un autre
          compte.
        </p>
        <button type="button" className="bouton" onClick={onAccueil}>
          Retour à l’accueil
        </button>
      </section>
    )
  }

  if (dejaPayee) {
    return (
      <section className="formulaire" aria-labelledby="titre-paiement">
        <h1 id="titre-paiement">{titre}</h1>
        <p className="message" role="status">
          Cette commande n’est plus en attente de paiement (déjà payée,
          expédiée ou annulée) : il n’y a rien à régler.
        </p>
        <button
          type="button"
          className="bouton"
          onClick={() => navigate(chemins.confirmation(commandeId))}
        >
          Voir la confirmation
        </button>
      </section>
    )
  }

  if (verification) {
    return (
      <section className="formulaire" aria-labelledby="titre-paiement">
        <h1 id="titre-paiement">{titre}</h1>
        <p role="status">Vérification de votre paiement…</p>
      </section>
    )
  }

  return (
    <section className="formulaire paiement" aria-labelledby="titre-paiement">
      <h1 id="titre-paiement">{titre}</h1>

      {stripe ? (
        <>
          <h2 id="titre-carte" ref={titreCarte} tabIndex={-1}>
            {stripe.moyen.nom}
          </h2>
          <p>
            Montant à payer : <strong>{formaterPrix(stripe.total)}</strong>
          </p>
          {/* Elements charge le formulaire de Stripe pour CE paiement
              (clientSecret). key : un nouveau paiement repart d'un
              formulaire neuf. */}
          <Elements
            key={stripe.clientSecret}
            stripe={chargerStripe()}
            options={{ clientSecret: stripe.clientSecret, locale: 'fr', appearance: apparence }}
          >
            <FormulaireStripe commandeId={commandeId} total={stripe.total} />
          </Elements>
          <button
            type="button"
            className="bouton bouton--contour"
            onClick={() => setStripe(null)}
          >
            Changer de moyen de paiement
          </button>
        </>
      ) : (
        <form onSubmit={continuer} noValidate>
          <h2 ref={titreChoix} tabIndex={-1} className="visuellement-cache">
            Choix du moyen de paiement
          </h2>
          <fieldset
            className="paiement-moyens"
            aria-describedby={erreur ? 'erreur-paiement' : undefined}
          >
            <legend>Moyen de paiement</legend>
            {moyensPaiement.map((m) => (
              <div className="paiement-moyen" key={m.code}>
                <input
                  type="radio"
                  id={`moyen-${m.code}`}
                  name="moyen"
                  value={m.code}
                  checked={moyen === m.code}
                  onChange={() => {
                    setMoyen(m.code)
                    setErreur(null)
                  }}
                  aria-describedby={`aide-${m.code}`}
                />
                <label htmlFor={`moyen-${m.code}`}>{m.nom}</label>
                <p id={`aide-${m.code}`} className="paiement-aide">
                  {m.aide}
                </p>
              </div>
            ))}
          </fieldset>

          {erreur && (
            <p id="erreur-paiement" className="message message--erreur" role="alert">
              {erreur}
            </p>
          )}

          <button type="submit" className="bouton" disabled={envoi}>
            {envoi ? 'Un instant…' : 'Continuer'}
          </button>
        </form>
      )}
    </section>
  )
}

// Le formulaire de Stripe et le bouton « Payer ». Séparé de la page parce
// que useStripe() et useElements() ne marchent qu'à l'intérieur de
// <Elements>.
function FormulaireStripe({ commandeId, total }: { commandeId: number; total: number }) {
  const stripe = useStripe()
  const elements = useElements()
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState<string | null>(null)

  async function payer(evenement: FormEvent<HTMLFormElement>) {
    evenement.preventDefault()
    // Stripe.js pas encore chargé : le bouton est désactivé, mais on garde
    // la vérification pour TypeScript et pour un éventuel envoi au clavier
    if (!stripe || !elements || envoi) return

    setEnvoi(true)
    setErreur(null)
    // Stripe envoie les données saisies, demande une authentification si
    // la banque l'exige (3D Secure, Bancontact), puis renvoie la personne
    // sur CETTE page, qui fait confirmer le paiement par le serveur.
    // confirmPayment ne rend la main ici qu'en cas d'erreur.
    const { error } = await stripe.confirmPayment({
      elements,
      confirmParams: {
        return_url: new URL(chemins.paiement(commandeId), window.location.origin).href,
      },
    })
    // Carte refusée, champ mal rempli : le message de Stripe est fait pour
    // être affiché. Pour le reste, une phrase à nous.
    setErreur(
      error.type === 'card_error' || error.type === 'validation_error'
        ? (error.message ?? 'Le paiement a été refusé.')
        : 'Le paiement n’a pas pu être effectué. Réessayez dans un instant.',
    )
    setEnvoi(false)
  }

  return (
    <form onSubmit={payer} noValidate>
      <PaymentElement options={OPTIONS_FORMULAIRE} />
      {erreur && (
        <p className="message message--erreur" role="alert">
          {erreur}
        </p>
      )}
      <button type="submit" className="bouton" disabled={!stripe || !elements || envoi}>
        {envoi ? 'Paiement en cours…' : `Payer ${formaterPrix(total)}`}
      </button>
    </form>
  )
}

export default Paiement
