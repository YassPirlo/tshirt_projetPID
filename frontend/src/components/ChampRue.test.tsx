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

// Faux GET /api/rues/existe : seules ces rues existent
const EXISTANTES = ['Rue Saint-Gilles|4000', 'Rue Haute|4000']

function fauxBack(statut = 200) {
  const faux = vi.fn(async (url: string) => {
    if (statut !== 200) return new Response('{}', { status: statut })
    const parametres = new URL(url, 'http://test').searchParams
    if (url.startsWith('/api/rues/existe')) {
      const cle = `${parametres.get('adresse')}|${parametres.get('codePostal')}`
      return new Response(JSON.stringify({ existe: EXISTANTES.includes(cle) }), { status: 200 })
    }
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
function Formulaire({ codePostal = '4000', initiale = '' }) {
  const [adresse, setAdresse] = useState(initiale)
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
    const urls = faux.mock.calls
      .map((appel) => appel[0])
      .filter((u) => !u.startsWith('/api/rues/existe'))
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

  it('affiche une erreur quand la rue n’existe pas, une fois le champ quitté', async () => {
    const faux = fauxBack()
    const user = userEvent.setup()
    render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Imaginaire 3')
    await waitFor(() => expect(faux).toHaveBeenCalled())
    // Pendant la frappe : rien
    expect(screen.queryByText(/Cette rue n’existe pas/)).not.toBeInTheDocument()

    await user.click(screen.getByLabelText('Autre champ'))
    const erreur = await screen.findByRole('alert')
    expect(erreur).toHaveTextContent('Cette rue n’existe pas dans le code postal 4000')
    const champ = screen.getByLabelText('Adresse')
    expect(champ).toHaveAttribute('aria-invalid', 'true')
    expect(champ).toHaveAttribute('aria-describedby', erreur.id)
    // Sans le numéro de maison
    expect(faux).toHaveBeenCalledWith(
      '/api/rues/existe?adresse=Rue%20Imaginaire&codePostal=4000',
      expect.anything(),
    )

    // Corrigée : l'erreur disparaît
    await user.clear(champ)
    await user.type(champ, 'Rue Haute 3')
    await user.click(screen.getByLabelText('Autre champ'))
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
    expect(champ).not.toHaveAttribute('aria-invalid')
  })

  it('vérifie aussi une adresse pré-remplie', async () => {
    fauxBack()
    render(<Formulaire initiale="rue mbayo 123" codePostal="4000" />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Cette rue n’existe pas')
  })

  it('accepte une rue qui existe', async () => {
    const faux = fauxBack()
    render(<Formulaire initiale="Rue Saint-Gilles 12" />)

    await waitFor(() =>
      expect(faux).toHaveBeenCalledWith(
        '/api/rues/existe?adresse=Rue%20Saint-Gilles&codePostal=4000',
        expect.anything(),
      ),
    )
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('reste un champ normal si le service de rues est en panne', async () => {
    const faux = fauxBack(502)
    const user = userEvent.setup()
    const { container } = render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Saint-Gilles 12')
    await waitFor(() => expect(faux).toHaveBeenCalled())
    await user.click(screen.getByLabelText('Autre champ'))

    expect(suggestions(container)).toEqual([])
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByTestId('adresse')).toHaveTextContent('Rue Saint-Gilles 12')
  })

  it('n’a pas de problème d’accessibilité, erreur affichée', async () => {
    fauxBack()
    const user = userEvent.setup()
    const { container } = render(<Formulaire />)

    await user.type(screen.getByLabelText('Adresse'), 'Rue Imaginaire')
    await user.click(screen.getByLabelText('Autre champ'))
    await screen.findByRole('alert')

    expect(await problemesAccessibilite(container)).toEqual([])
  })
})
