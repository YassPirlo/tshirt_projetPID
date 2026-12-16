// Livraison (US11), sur /livraison : l'adresse et le mode de livraison.
//
// Arrivée ici : bouton « Passer commande » de la page Panier.
//  1. Il faut un compte : un visiteur voit « Se connecter » et « Créer un
//     compte », qui le ramènent ici ensuite (le back répondrait 401). Son
//     panier est rattaché à son compte à la connexion.
//  2. Le panier doit contenir au moins un article, sinon on renvoie au
//     panier (le back refuserait la commande avec un 400).
//  3. Les modes de livraison viennent de GET /api/livraison/transporteurs :
//     nom, délai et frais. Ces frais ne sont qu'affichés : le serveur les
//     relit dans l'enum Transporteur à la création de la commande.
//  4. L'adresse est pré-remplie avec celle du compte, et reste modifiable
//     (livraison chez quelqu'un d'autre, par exemple).
//  5. « Valider la livraison » envoie POST /api/commandes, puis ouvre le
//     récapitulatif de la commande créée.
//
// Le front n'envoie ni prix ni articles : le serveur prend le panier du
// compte.

import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ErreurHttp, formaterPrix, type Utilisateur } from '../api'
import { creerCommande, getTransporteurs, type Transporteur } from '../apiCommande'
import { chemins } from '../chemins'
import { useAuth } from '../ContexteAuth'
import { usePanier } from '../ContextePanier'
import { PAYS_PAR_DEFAUT } from '../pays'
import ChampsAdresse from './ChampsAdresse'
import ConnexionRequise from './ConnexionRequise'

type Props = {
  onAccueil: () => void
}

function Livraison({ onAccueil }: Props) {
  const { utilisateur, chargement: verificationSession } = useAuth()
  const { panier, chargement: chargementPanier } = usePanier()

  // On attend de savoir qui est connecté (pré-remplissage) et ce que
  // contient le panier avant d'afficher le formulaire.
  if (verificationSession || chargementPanier) {
    return (
      <section className="page-texte" aria-labelledby="titre-livraison">
        <h1 id="titre-livraison">Livraison</h1>
        <p role="status" aria-busy="true">
          Chargement…
        </p>
      </section>
    )
  }

  if (!utilisateur) {
    return (
      <ConnexionRequise
        titre="Livraison"
        message="Pour passer commande, connectez-vous ou créez un compte. Votre panier est conservé."
        suite={chemins.livraison}
        onAccueil={onAccueil}
      />
    )
  }

  if (panier.lignes.length === 0) {
    return (
      <section className="page-texte" aria-labelledby="titre-livraison">
        <h1 id="titre-livraison">Livraison</h1>
        <p className="message">
          Votre panier est vide : ajoutez d’abord un article avant de choisir la livraison.
        </p>
        <button type="button" className="bouton" onClick={onAccueil}>
          Découvrir la boutique
        </button>
      </section>
    )
  }

  return (
    <FormulaireLivraison
      utilisateur={utilisateur}
      sousTotal={panier.total}
      nombreArticles={panier.nombreArticles}
    />
  )
}

type PropsFormulaire = {
  // Le membre connecté, pour pré-remplir l'adresse
  utilisateur: Utilisateur
  sousTotal: number
  nombreArticles: number
}

function FormulaireLivraison({ utilisateur, sousTotal, nombreArticles }: PropsFormulaire) {
  const navigate = useNavigate()

  const [prenom, setPrenom] = useState(utilisateur.prenom)
  const [nom, setNom] = useState(utilisateur.nom)
  const [email, setEmail] = useState(utilisateur.email)
  const [adresse, setAdresse] = useState(utilisateur.adresse ?? '')
  const [codePostal, setCodePostal] = useState(utilisateur.codePostal ?? '')
  const [ville, setVille] = useState(utilisateur.ville ?? '')
  const [pays, setPays] = useState(utilisateur.pays || PAYS_PAR_DEFAUT)

  const [transporteurs, setTransporteurs] = useState<Transporteur[] | null>(null)
  const [erreurTransporteurs, setErreurTransporteurs] = useState(false)
  const [transporteur, setTransporteur] = useState<string | null>(null)

  const [erreur, setErreur] = useState<string | null>(null)
  const [envoi, setEnvoi] = useState(false)
  const zoneErreur = useRef<HTMLParagraphElement>(null)

  useEffect(() => {
    const controleur = new AbortController()
    getTransporteurs(controleur.signal)
      .then((liste) => {
        setTransporteurs(liste)
        // Le premier mode est choisi d'office : la personne peut changer
        if (liste.length > 0) setTransporteur((actuel) => actuel ?? liste[0].code)
      })
      .catch((e) => {
        if (e.name !== 'AbortError') setErreurTransporteurs(true)
      })
    return () => controleur.abort()
  }, [])

  // Le message d'erreur reçoit le focus pour être lu tout de suite
  useEffect(() => {
    if (erreur) zoneErreur.current?.focus()
  }, [erreur])

  const envoyer = async (evenement: FormEvent<HTMLFormElement>) => {
    evenement.preventDefault()
    if (!transporteur) return
    setErreur(null)
    setEnvoi(true)

    try {
      const commande = await creerCommande({
        transporteur,
        adresseLivraison: { prenom, nom, email, adresse, codePostal, ville, pays },
      })
      navigate(chemins.commande(commande.id))
    } catch (e) {
      // 400 : panier vide, champ refusé, adresse inconnue… le back envoie
      // une phrase prévue pour être affichée.
      if (e instanceof ErreurHttp && e.statut === 400) {
        setErreur(e.message)
      } else if (e instanceof ErreurHttp && e.statut === 401) {
        // Session expirée (30 minutes sans activité) pendant la saisie
        setErreur('Votre session a expiré. Reconnectez-vous, puis validez à nouveau.')
      } else {
        setErreur('Impossible de créer la commande. Vérifiez votre connexion, puis réessayez.')
      }
      setEnvoi(false)
    }
  }

  return (
    <section className="formulaire" aria-labelledby="titre-livraison">
      <h1 id="titre-livraison">Livraison</h1>

      <p>
        {nombreArticles} {nombreArticles > 1 ? 'articles' : 'article'} pour un sous-total de{' '}
        <strong>{formaterPrix(sousTotal)}</strong>. <Link to={chemins.panier}>Modifier le panier</Link>
      </p>

      {erreur && (
        <p
          id="erreur-livraison"
          ref={zoneErreur}
          tabIndex={-1}
          className="message message--erreur"
          role="alert"
        >
          {erreur}
        </p>
      )}

      <form onSubmit={envoyer} aria-label="Adresse et mode de livraison">
        <h2>Adresse de livraison</h2>

        <label>
          Prénom
          <input
            type="text"
            name="prenom"
            autoComplete="given-name"
            required
            maxLength={100}
            value={prenom}
            onChange={(e) => setPrenom(e.target.value)}
          />
        </label>

        <label>
          Nom
          <input
            type="text"
            name="nom"
            autoComplete="family-name"
            required
            maxLength={100}
            value={nom}
            onChange={(e) => setNom(e.target.value)}
          />
        </label>

        <label>
          Email
          <input
            type="email"
            name="email"
            autoComplete="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>

        <label>
          Adresse
          <input
            type="text"
            name="adresse"
            autoComplete="street-address"
            required
            maxLength={255}
            value={adresse}
            onChange={(e) => setAdresse(e.target.value)}
          />
        </label>

        <ChampsAdresse
          pays={pays}
          codePostal={codePostal}
          ville={ville}
          onPays={setPays}
          onCodePostal={setCodePostal}
          onVille={setVille}
        />

        <h2>Mode de livraison</h2>

        {erreurTransporteurs && (
          <p className="message message--erreur" role="alert">
            Impossible de charger les modes de livraison. Vérifiez votre connexion, puis
            rechargez la page.
          </p>
        )}

        {!erreurTransporteurs && transporteurs === null && (
          <p role="status" aria-busy="true">
            Chargement des modes de livraison…
          </p>
        )}

        {transporteurs !== null && (
          <fieldset className="paiement-moyens">
            <legend>Transporteur</legend>
            {transporteurs.map((t) => (
              <div className="paiement-moyen" key={t.code}>
                <input
                  type="radio"
                  id={`transporteur-${t.code}`}
                  name="transporteur"
                  value={t.code}
                  checked={transporteur === t.code}
                  onChange={() => setTransporteur(t.code)}
                  aria-describedby={`aide-${t.code}`}
                />
                <label htmlFor={`transporteur-${t.code}`}>
                  {t.nom} : {t.frais === 0 ? 'gratuit' : formaterPrix(t.frais)}
                </label>
                <p id={`aide-${t.code}`} className="paiement-aide">
                  Délai : {t.delai}
                </p>
              </div>
            ))}
          </fieldset>
        )}

        <p className="aide-champ">
          Le total, frais de port compris, s’affiche au récapitulatif, avant le paiement.
        </p>

        <button type="submit" className="bouton" disabled={envoi || !transporteur}>
          {envoi ? 'Création de la commande…' : 'Valider la livraison'}
        </button>
      </form>
    </section>
  )
}

export default Livraison
