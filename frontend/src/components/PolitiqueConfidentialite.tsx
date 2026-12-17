import { infosLegales } from '../infosLegales'

type Props = {
  onAccueil: () => void
  onCookies: () => void
}

// Politique de confidentialité (RGPD) : ce que le site fait de vos données.
// À mettre à jour à chaque nouvelle fonctionnalité qui touche aux données
// personnelles (connexion, panier, commande, livraison).
function PolitiqueConfidentialite({ onAccueil, onCookies }: Props) {
  const { responsable, emailContact, miseAJour, autorite } = infosLegales

  return (
    <article className="page-texte" aria-labelledby="titre-confidentialite">
      <nav aria-label="Fil d'Ariane" className="ariane">
        <ol>
          <li>
            <button type="button" onClick={onAccueil}>
              Accueil
            </button>
          </li>
          <li aria-current="page">Confidentialité</li>
        </ol>
      </nav>

      <h1 id="titre-confidentialite">Politique de confidentialité</h1>
      <p className="page-texte-date">Dernière mise à jour : {miseAJour}</p>

      <h2>Qui est responsable de vos données ?</h2>
      <p>
        {responsable}. Pour toute question sur vos données, écrivez à{' '}
        <a href={`mailto:${emailContact}`}>{emailContact}</a>.
      </p>

      <h2>Quelles données collectons-nous ?</h2>
      <p>
        <strong>Si vous naviguez sans compte, aucune donnée personnelle.</strong>{' '}
        Le site n'utilise aucun cookie publicitaire. La police de caractères
        et les images sont hébergées avec le site. Deux services extérieurs
        sont utilisés : Photon et, s'il est en panne, Nominatim, pour proposer
        et vérifier les noms de rues de votre adresse, et Stripe, uniquement
        sur la page Paiement (voir plus bas).
      </p>
      <p>
        <strong>Si vous créez un compte</strong>, nous enregistrons votre
        adresse e-mail, votre nom, votre prénom, votre adresse postale (rue,
        code postal, ville, pays), votre mot de passe, la date de création du
        compte et la date à laquelle vous avez accepté les conditions
        générales de vente. Ils servent uniquement à vous identifier quand vous vous
        connectez et à afficher votre profil, que vous pouvez modifier à tout
        moment depuis la page Mon profil (article 6.1.b du RGPD :
        ces données sont nécessaires au service que vous demandez). Ils sont
        conservés tant que votre compte existe ; pour le supprimer, écrivez à
        l'adresse ci-dessus.
      </p>
      <p>
        Votre mot de passe n'est jamais enregistré tel quel : nous n'en gardons
        qu'une empreinte (un <em>hachage</em>). Contrairement à un chiffrement,
        une empreinte ne peut pas être reconvertie en mot de passe, ni par nous
        ni par quelqu'un qui accéderait à la base de données. Elle permet
        seulement de vérifier, à la connexion, que le mot de passe tapé est le
        bon.
      </p>
      <p>
        Pour vous afficher une page, le serveur reçoit forcément l'adresse IP de
        votre appareil. Il s'en sert pour répondre, puis ne la conserve pas.
      </p>
      <p>
        Votre navigateur garde votre choix sur les cookies et, si vous êtes
        connecté ou si vous avez rempli un panier, un cookie de session. Le
        détail est dans la page{' '}
        <button type="button" className="lien" onClick={onCookies}>
          Cookies
        </button>
        .
      </p>

      <h2>Votre panier</h2>
      <p>
        Le panier contient les articles choisis et leur quantité. Sans compte,
        il est rattaché à votre visite par le cookie de session et n'est plus
        accessible quand la session se termine. Avec un compte, il est
        rattaché à votre compte et conservé tant que celui-ci existe, pour que
        vous le retrouviez à votre prochaine connexion.
      </p>

      <h2>Quand vous commandez</h2>
      <p>
        Nous enregistrons avec la commande votre prénom, votre nom, votre
        adresse e-mail et votre <strong>adresse de livraison</strong> (rue,
        code postal et localité, pays). L'adresse de livraison est{' '}
        <strong>gardée avec la commande</strong> : si vous modifiez plus tard
        l'adresse de votre profil, la commande garde celle où elle a été
        livrée. Nous enregistrons aussi les articles commandés (nom, prix et
        quantité au moment de la commande), le mode de livraison, les frais de
        port, le total, le moyen de paiement et la référence du paiement.
      </p>
      <p>
        Ces données servent à préparer et livrer votre commande (article 6.1.b
        du RGPD) et à respecter nos obligations comptables (article 6.1.c).
        Elles sont conservées pendant la durée imposée par ces obligations,
        puis supprimées. Elles ne sont jamais vendues. Si vous avez un compte,
        vous retrouvez vos commandes dans la page Mes commandes.
      </p>

      <h2>Les suggestions de rues</h2>
      <p>
        Quand vous tapez votre adresse (inscription, profil ou livraison), le
        site vous propose des noms de rues et vérifie que la rue existe. Pour
        cela, le serveur de FACE envoie à <strong>Photon</strong>, un service
        de recherche gratuit basé sur les données OpenStreetMap et géré par la
        société komoot,{' '}
        <strong>uniquement le nom de la rue et le code postal</strong>.
        Votre numéro de maison, votre nom, votre adresse e-mail et votre
        adresse IP ne lui sont jamais envoyés : votre navigateur ne contacte
        pas Photon, c'est le serveur de FACE qui le fait.
      </p>
      <p>
        Si Photon est en panne, la vérification de la rue (pas les
        suggestions) passe par <strong>Nominatim</strong>, le service de
        recherche d'OpenStreetMap géré par la Fondation OpenStreetMap, avec
        exactement les mêmes données : le nom de la rue et le code postal.
      </p>
      <p>
        Une rue qui n'existe pas dans le code postal indiqué est refusée :
        corrigez l'orthographe ou choisissez-la dans les suggestions. Si aucun
        de ces deux services ne répond, la rue n'est pas vérifiée et vous
        pouvez valider votre adresse.
      </p>

      <h2>Le paiement</h2>
      <p>
        Les paiements par carte et par Bancontact sont traités par{' '}
        <strong>Stripe</strong>. <strong>Stripe reçoit vos données de
        paiement</strong> (numéro de carte ou données Bancontact) directement
        dans son formulaire, ainsi que le montant à payer : ces données ne
        passent jamais par le serveur de FACE, qui ne reçoit que la référence
        du paiement et sa confirmation. Stripe est responsable des données
        qu'il reçoit, selon sa propre{' '}
        <a href="https://stripe.com/fr-be/privacy" rel="noopener noreferrer">
          politique de confidentialité
        </a>
        . Pour détecter la fraude, Stripe dépose aussi des cookies sur la page
        Paiement : ils sont décrits dans la page Cookies.
      </p>
      <p>
        FACE est un projet d'école : Stripe fonctionne en mode test, aucun
        paiement n'est réellement encaissé, et les paiements par PayPal,
        virement et Paysafecard sont simulés, sans aucune donnée envoyée à ces
        services.
      </p>

      <h2>Vos droits</h2>
      <p>
        Vous pouvez à tout moment demander à consulter, corriger ou supprimer
        vos données, limiter leur utilisation, vous y opposer, les recevoir dans
        un format réutilisable, ou retirer votre consentement. Écrivez à{' '}
        <a href={`mailto:${emailContact}`}>{emailContact}</a> : nous vous
        répondons dans un délai d'un mois.
      </p>
      <p>
        Si vous pensez que vos droits ne sont pas respectés, vous pouvez
        introduire une plainte auprès de l'{autorite.nom} :{' '}
        <a href={autorite.site} target="_blank" rel="noreferrer">
          {autorite.site.replace('https://', '')}
        </a>
        .
      </p>
    </article>
  )
}

export default PolitiqueConfidentialite
