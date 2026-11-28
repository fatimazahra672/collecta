/**
 * Valeurs partagées par les écrans collections / items.
 * Le backend (item-service) accepte une chaîne libre de 32 caractères max pour le statut :
 * la liste ci-dessous est donc une convention du frontend. Une valeur inconnue déjà
 * enregistrée (import CSV, ancienne donnée) reste affichable et sélectionnable.
 */
export const ITEM_STATUSES = ['Wishlist', 'Possédé', 'Terminé'] as const;
export type ItemStatus = (typeof ITEM_STATUSES)[number];
export const DEFAULT_ITEM_STATUS: ItemStatus = 'Wishlist';

/** Options du menu « Statut » : la liste standard + la valeur actuelle si elle est inconnue. */
export function statusOptionsFor(current?: string | null): string[] {
  const options: string[] = [...ITEM_STATUSES];
  const value = current?.trim();
  if (value && !options.includes(value)) {
    options.push(value);
  }
  return options;
}

/** Couleur du texte du badge de statut (classes littérales pour que Tailwind les génère). */
export function statusTextClass(status?: string | null): string {
  switch (status) {
    case 'Terminé': return 'text-emerald-600';
    case 'Possédé': return 'text-amber-600';
    case 'Wishlist': return 'text-indigo-600';
    default: return 'text-gray-600';
  }
}

/** Pastille de statut (fond + texte) pour la fiche détaillée. */
export function statusPillClass(status?: string | null): string {
  switch (status) {
    case 'Terminé': return 'bg-emerald-100 text-emerald-700';
    case 'Possédé': return 'bg-amber-100 text-amber-700';
    case 'Wishlist': return 'bg-indigo-100 text-indigo-700';
    default: return 'bg-gray-100 text-gray-700';
  }
}

export interface CollectionTypeOption {
  value: string;
  label: string;
}

export const COLLECTION_TYPES: CollectionTypeOption[] = [
  { value: 'book', label: 'Livres' },
  { value: 'movie', label: 'Films' },
  { value: 'game', label: 'Jeux' },
  { value: 'image', label: 'Images' },
  { value: 'other', label: 'Autre' }
];

/** Options du menu « Type » : la liste standard + le type actuel s'il n'en fait pas partie. */
export function typeOptionsFor(current?: string | null): CollectionTypeOption[] {
  const options = [...COLLECTION_TYPES];
  const value = current?.trim();
  if (value && !options.some((o) => o.value === value)) {
    options.push({ value, label: value });
  }
  return options;
}

export function collectionTypeLabel(type?: string | null): string {
  const value = type?.trim() ?? '';
  return COLLECTION_TYPES.find((o) => o.value === value.toLowerCase())?.label ?? value;
}

const PLACEHOLDER_COLORS = [
  'bg-indigo-400', 'bg-pink-400', 'bg-emerald-400',
  'bg-amber-400', 'bg-sky-400', 'bg-purple-400'
];

/** Couleur de repli stable : dérivée de l'identifiant, elle ne change plus quand la liste change. */
export function placeholderColor(id: string): string {
  let hash = 0;
  for (let i = 0; i < id.length; i++) {
    hash = (hash * 31 + id.charCodeAt(i)) >>> 0;
  }
  return PLACEHOLDER_COLORS[hash % PLACEHOLDER_COLORS.length];
}
