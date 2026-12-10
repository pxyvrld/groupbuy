/** Response types of docs/api.md. Coordinates in (lat, lng) order, times as ISO 8601 strings in UTC. */
import type { Category } from '../lib/categories';
import type { NextTier, PriceTier } from '../lib/tiers';

export type { Category, NextTier, PriceTier };

export type CampaignStatus = 'OPEN' | 'THRESHOLD_REACHED' | 'CLOSED' | 'COMPLETED' | 'CANCELLED';

export type SortKey = 'distance' | 'deadline' | 'newest';

export interface Pickup {
  lat: number;
  lng: number;
  address: string;
}

export interface CampaignSummary {
  id: string;
  title: string;
  category: Category;
  imageUrl: string | null;
  basePrice: number;
  currentUnitPrice: number;
  priceTiers: PriceTier[];
  nextTier: NextTier | null;
  participantCount: number;
  minParticipants: number;
  maxParticipants: number;
  deadline: string;
  pickupTime: string;
  pickup: Pickup;
  /** Only in radius search results. */
  distanceKm: number | null;
  status: CampaignStatus;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
}

export interface User {
  id: string;
  email: string;
  displayName: string;
  createdAt: string;
}
