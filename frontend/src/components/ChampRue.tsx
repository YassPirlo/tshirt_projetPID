// Champ « Adresse » (rue et numéro), avec des suggestions de rues pendant
// la frappe. Utilisé par l'inscription, le profil et la livraison.
//
// Les suggestions viennent de GET /api/rues (OpenStreetMap, via Photon
// côté back). On n'envoie que le nom de la rue, sans le numéro de maison,
// et seulement à partir de 3 lettres, après une courte pause dans la frappe.
//
// Une rue qui n'existe pas dans ce code postal est une erreur : le back
// refuse le formulaire. Le champ le dit dès qu'on le quitte (et dès
// l'affichage si l'adresse est pré-remplie, comme sur la page Livraison),
// via GET /api/rues/existe. Si le service est en panne, le champ marche
// comme un champ texte normal et le back laisse passer.
//
// La liste utilise <datalist>, que les navigateurs et les lecteurs d'écran
// gèrent eux-mêmes au clavier.

import { useEffect, useId, useState } from 'react'
import { getRues, verifierRue, type Rue } from '../api'
import { DELAI_SUGGESTIONS, LETTRES_MIN, nomDeRue } from '../rue'

type Props = {
  adresse: string
  codePostal: string
  onAdresse: (adresse: string) => void
}

type Resultat = { cle: string; rues: Rue[] | null }
// existe null : le service n'a pas répondu, on ne dit rien
type Verification = { cle: string; existe: boolean | null }

function ChampRue({ adresse, codePostal, onAdresse }: Props) {
  const idListe = useId()
  const idErreur = useId()
  const [resultat, setResultat] = useState<Resultat | null>(null)
  const [verification, setVerification] = useState<Verification | null>(null)
  // Vrai tant que le champ n'a pas le focus : au départ aussi, pour
  // vérifier une adresse pré-remplie
  const [quitte, setQuitte] = useState(true)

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

  // Vérification quand le champ est quitté (pas pendant la frappe), avec
  // un code postal complet : sinon c'est le champ Code postal qui se plaint
  useEffect(() => {
    if (!quitte || !assezLong || !code) return
    const controleur = new AbortController()
    verifierRue(rue, code, controleur.signal)
      .then((existe) => setVerification({ cle, existe }))
      .catch((e) => {
        if (e instanceof DOMException && e.name === 'AbortError') return
        setVerification({ cle, existe: null })
      })
    return () => controleur.abort()
  }, [quitte, cle, rue, code, assezLong])

  // Le résultat ne vaut que pour la rue et le code affichés
  const rues = assezLong && resultat?.cle === cle ? resultat.rues : null
  const suggestions = rues ?? []
  const introuvable = quitte && verification?.cle === cle && verification.existe === false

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
          aria-invalid={introuvable || undefined}
          aria-describedby={introuvable ? idErreur : undefined}
        />
      </label>
      <datalist id={idListe}>
        {suggestions.map((r) => (
          <option key={`${r.nom}|${r.codePostal}|${r.ville}`} value={r.nom}>
            {`${r.codePostal} ${r.ville}`.trim()}
          </option>
        ))}
      </datalist>
      {introuvable && (
        <p id={idErreur} className="message message--erreur" role="alert">
          Cette rue n’existe pas dans le code postal {code}. Vérifiez l’orthographe ou
          choisissez-la dans les suggestions.
        </p>
      )}
    </>
  )
}

export default ChampRue
