// Champ « Adresse » (rue et numéro), avec des suggestions de rues pendant
// la frappe. Utilisé par l'inscription, le profil et la livraison.
//
// Les suggestions viennent de GET /api/rues (OpenStreetMap, via Photon
// côté back). On n'envoie que le nom de la rue, sans le numéro de maison,
// et seulement à partir de 3 lettres, après une courte pause dans la frappe.
//
// C'est une aide, pas un blocage : une rue introuvable donne un simple
// avertissement quand on quitte le champ, et la commande reste possible
// (une rue toute neuve peut manquer dans OpenStreetMap). Si le service est
// en panne, le champ marche comme un champ texte normal.
//
// La liste utilise <datalist>, que les navigateurs et les lecteurs d'écran
// gèrent eux-mêmes au clavier.

import { useEffect, useId, useState } from 'react'
import { getRues, type Rue } from '../api'
import { DELAI_SUGGESTIONS, LETTRES_MIN, nomDeRue } from '../rue'

type Props = {
  adresse: string
  codePostal: string
  onAdresse: (adresse: string) => void
}

type Resultat = { cle: string; rues: Rue[] | null }

function ChampRue({ adresse, codePostal, onAdresse }: Props) {
  const idListe = useId()
  const idAide = useId()
  const [resultat, setResultat] = useState<Resultat | null>(null)
  const [quitte, setQuitte] = useState(false)

  const rue = nomDeRue(adresse)
  const code = /^\d{4}$/.test(codePostal.trim()) ? codePostal.trim() : ''
  const assezLong = rue.length >= LETTRES_MIN
  const cle = `${rue}|${code}`

  useEffect(() => {
    if (!assezLong) return
    const controleur = new AbortController()
    const minuterie = setTimeout(() => {
      getRues(rue, code, controleur.signal)
        .then((rues) => setResultat({ cle, rues }))
        .catch((e) => {
          if (e instanceof DOMException && e.name === 'AbortError') return
          // Service indisponible : pas de suggestions, pas d'avertissement
          setResultat({ cle, rues: null })
        })
    }, DELAI_SUGGESTIONS)
    return () => {
      clearTimeout(minuterie)
      controleur.abort()
    }
  }, [cle, rue, code, assezLong])

  // Le résultat ne vaut que pour la rue et le code affichés
  const rues = assezLong && resultat?.cle === cle ? resultat.rues : null
  const suggestions = rues ?? []
  // Introuvable : la réponse est arrivée, sans aucune rue. On ne le dit
  // qu'une fois le champ quitté, pour ne pas gêner pendant la frappe.
  const avertir = quitte && rues !== null && rues.length === 0

  return (
    <>
      <label>
        Adresse
        <input
          type="text"
          name="adresse"
          autoComplete="street-address"
          required
          maxLength={255}
          value={adresse}
          list={idListe}
          onChange={(e) => onAdresse(e.target.value)}
          onFocus={() => setQuitte(false)}
          onBlur={() => setQuitte(true)}
          aria-describedby={avertir ? idAide : undefined}
        />
      </label>
      <datalist id={idListe}>
        {suggestions.map((r) => (
          <option key={`${r.nom}|${r.codePostal}|${r.ville}`} value={r.nom}>
            {`${r.codePostal} ${r.ville}`.trim()}
          </option>
        ))}
      </datalist>
      {avertir && (
        <p id={idAide} className="aide-champ" role="status">
          Nous ne trouvons pas cette rue{code ? ` dans le code postal ${code}` : ''}. Vérifiez
          l’orthographe : vous pouvez quand même continuer.
        </p>
      )}
    </>
  )
}

export default ChampRue
