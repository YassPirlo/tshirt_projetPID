import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it, vi } from 'vitest'
import ChampRue from './ChampRue'
import { problemesAccessibilite } from '../test/accessibilite'

// Faux GET /api/rues : quelques rues de 4000 Liège et de 1060
const RUES = [
  { nom: 'Rue Saint-Gilles', codePostal: '4000', ville: 'Liège' },
  { nom: 'Rue Saint-Gilles', codePostal: '1060', ville: 'Saint-Gilles' },
  { nom: 'Rue Saint-Léonard', codePostal: '4000', ville: 'Liège' },
]

function fauxBack(statut = 200) {
  const faux = vi.fn(async (url: string) => {
    if (statut !== 200) return new Response('{}', { status: statut })
    const parametres = new URL(url, 'http://test').searchParams
    const debut = (parametres.get('q') ?? '').toLowerCase()
    const code = parametres.get('codePostal') ?? ''
    const rues = RUES.filter(
      (r) => r.nom.toLowerCase().includes(debut) && (code === '' || r.codePostal === code),
    )
    return new Response(JSON.stringify(rues), { status: 200 })
  })
  vi.stubGlobal('fetch', faux)
  return faux
}

// Le formulaire parent garde la valeur, comme Livraison
function Formulaire({ codePostal = '4000' }) {
  const [adresse, setAdresse] = useState('')
  return (
    <form className="formulaire" aria-label="Livraison">
      <ChampRue adresse={adresse} codePostal={codePostal} onAdresse={setAdresse} />
      <label>
        Autre champ
        <input type="text" />
      </label>
      <output data-testid="adresse">{adresse}</output>
    </form>
  )
}

function suggestions(conteneur: HTMLElement) {
  return [...conteneur.querySelectorAll('datalist option')].map(
    (o) => `${(o as HTMLOptionElement).value} — ${o.textContent}`,
  )
}

describe('ChampRue', () => {
  it('propose les rues du code postal, sans envoyer le numéro de maison', async () => {
    const faux = fauxBack()
    const user = userEvent.setup()
    const { container } = render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Saint 12')

    await waitFor(() =>
      expect(suggestions(container)).toEqual([
        'Rue Saint-Gilles — 4000 Liège',
        'Rue Saint-Léonard — 4000 Liège',
      ]),
    )
    // Le numéro reste dans le champ, mais ne part pas au back
    expect(screen.getByTestId('adresse')).toHaveTextContent('Rue Saint 12')
    const urls = faux.mock.calls.map((appel) => appel[0])
    const recherches = urls.map((u) => new URL(u, 'http://test').searchParams.get('q'))
    expect(recherches.every((q) => !/\d/.test(q ?? ''))).toBe(true)
    expect(urls.at(-1)).toBe('/api/rues?q=Rue%20Saint&codePostal=4000')
    // Le champ est relié à la liste
    expect(screen.getByLabelText('Adresse')).toHaveAttribute(
      'list',
      container.querySelector('datalist')!.id,
    )
  })

  it('cherche dans toute la Belgique sans code postal complet', async () => {
    fauxBack()
    const user = userEvent.setup()
    const { container } = render(<Formulaire codePostal="40" />)

    await user.type(screen.getByLabelText('Adresse'), 'Saint-Gilles')

    await waitFor(() =>
      expect(suggestions(container)).toEqual([
        'Rue Saint-Gilles — 4000 Liège',
        'Rue Saint-Gilles — 1060 Saint-Gilles',
      ]),
    )
  })

  it('attend 3 lettres et une pause dans la frappe avant d’appeler le back', async () => {
    const faux = fauxBack()
    const user = userEvent.setup()
    render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), '12 Ru')
    await new Promise((r) => setTimeout(r, 400))
    expect(faux).not.toHaveBeenCalled()

    // Frappe rapide : un seul appel, pour le texte final
    await user.type(screen.getByLabelText('Adresse'), 'e Saint')
    await waitFor(() => expect(faux).toHaveBeenCalledOnce())
    expect(faux.mock.calls[0][0]).toBe('/api/rues?q=Rue%20Saint&codePostal=4000')
  })

  it('avertit sans bloquer quand la rue est introuvable, une fois le champ quitté', async () => {
    const faux = fauxBack()
    const user = userEvent.setup()
    render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Imaginaire 3')
    await waitFor(() => expect(faux).toHaveBeenCalled())
    // Pendant la frappe : rien
    expect(screen.queryByText(/Nous ne trouvons pas cette rue/)).not.toBeInTheDocument()

    await user.click(screen.getByLabelText('Autre champ'))
    const avertissement = await screen.findByText(
      /Nous ne trouvons pas cette rue dans le code postal 4000/,
    )
    expect(avertissement).toHaveTextContent('vous pouvez quand même continuer')
    expect(screen.getByLabelText('Adresse')).toHaveAttribute('aria-describedby', avertissement.id)
    // Ce n'est pas une erreur : le champ reste valide
    expect(screen.getByLabelText('Adresse')).not.toHaveAttribute('aria-invalid')
  })

  it('reste un champ normal si le service de rues est en panne', async () => {
    const faux = fauxBack(502)
    const user = userEvent.setup()
    const { container } = render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Saint-Gilles 12')
    await waitFor(() => expect(faux).toHaveBeenCalled())
    await user.click(screen.getByLabelText('Autre champ'))

    expect(suggestions(container)).toEqual([])
    expect(screen.queryByText(/Nous ne trouvons pas cette rue/)).not.toBeInTheDocument()
    expect(screen.getByTestId('adresse')).toHaveTextContent('Rue Saint-Gilles 12')
  })

  it('n’a pas de problème d’accessibilité, avertissement affiché', async () => {
    fauxBack()
    const user = userEvent.setup()
    const { container } = render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Imaginaire')
    await user.click(screen.getByLabelText('Autre champ'))
    await screen.findByText(/Nous ne trouvons pas cette rue/)

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
