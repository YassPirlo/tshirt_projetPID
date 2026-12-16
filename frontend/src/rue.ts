// Règles des suggestions de rues (voir components/ChampRue.tsx)

// Pause dans la frappe avant d'appeler le back, en millisecondes
export const DELAI_SUGGESTIONS = 300
export const LETTRES_MIN = 3

// Le nom de la rue seul : sans numéro de maison, boîte ni espaces en trop.
// Même règle que RueService.nettoyer côté back.
export function nomDeRue(saisie: string): string {
  return saisie
    .replace(/[0-9]+[a-zA-Z]?\b/g, ' ')
    .replace(/[,/]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
}
