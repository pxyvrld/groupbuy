import { Apple, Dumbbell, Flower2, House, Package, Plug, Sparkles, type LucideIcon } from 'lucide-react';

export const CATEGORIES = ['FOOD', 'HOME', 'GARDEN', 'BEAUTY', 'SPORT', 'ELECTRONICS', 'OTHER'] as const;

export type Category = (typeof CATEGORIES)[number];

export const CATEGORY_LABELS: Record<Category, string> = {
  FOOD: 'Żywność',
  HOME: 'Dom',
  GARDEN: 'Ogród',
  BEAUTY: 'Uroda',
  SPORT: 'Sport',
  ELECTRONICS: 'Elektronika',
  OTHER: 'Inne',
};

export const CATEGORY_ICONS: Record<Category, LucideIcon> = {
  FOOD: Apple,
  HOME: House,
  GARDEN: Flower2,
  BEAUTY: Sparkles,
  SPORT: Dumbbell,
  ELECTRONICS: Plug,
  OTHER: Package,
};

export function isCategory(value: string | null): value is Category {
  return value !== null && (CATEGORIES as readonly string[]).includes(value);
}
