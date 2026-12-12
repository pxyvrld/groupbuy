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

/** An uploaded photo (D39): both versions are JPEG served by the API, never changing under one id. */
export interface CampaignImage {
  imageId: string;
  /** Full version, longer side at most 1200 px. */
  url: string;
  /** Thumbnail, longer side at most 400 px. */
  thumbnailUrl: string;
}

export interface CampaignSummary {
  id: string;
  title: string;
  category: Category;
  image: CampaignImage | null;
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
  createdAt: string;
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

export type ParticipationStatus = 'ACTIVE' | 'CANCELLED' | 'PICKED_UP';

export interface Organizer {
  id: string;
  displayName: string;
}

/** `GET /api/campaigns/{id}`: the summary fields without `distanceKm`, the details and the caller's context (D25). */
export interface CampaignDetails extends Omit<CampaignSummary, 'distanceKm'> {
  description: string | null;
  organizer: Organizer;
  version: number;
  /** The caller's participation; `null` for a guest and a user who never joined. */
  myParticipationStatus: ParticipationStatus | null;
  isOrganizer: boolean;
  /** The organizer may edit now: OPEN without participants (D16); `false` for everyone else. */
  isEditable: boolean;
}

/** The caller's participation (`POST …/participations`, `GET /api/me/participations`). */
export interface Participation {
  id: string;
  status: ParticipationStatus;
  joinedAt: string;
  campaignId: string;
  campaignTitle: string;
  campaignStatus: CampaignStatus;
  currentUnitPrice: number;
  participantCount: number;
  maxParticipants: number;
  deadline: string;
  pickupTime: string;
  pickup: Pickup;
}

/** A row of the organizer's participant list (`GET /api/campaigns/{id}/participants`). */
export interface Participant {
  participationId: string;
  userId: string;
  displayName: string;
  status: ParticipationStatus;
  joinedAt: string;
}

/** `GET /api/me/savings` (D38): base price minus the final price over finished campaigns. */
export interface Savings {
  totalSaved: number;
  campaignsCount: number;
}

export interface TokenResponse {
  token: string;
  /** Seconds. */
  expiresIn: number;
}

/** Body of `POST /api/campaigns` and `PUT /api/campaigns/{id}`. */
export interface CampaignRequest {
  title: string;
  description: string | null;
  category: Category;
  /** An uploaded photo of the caller (D39). */
  imageId: string | null;
  basePrice: number;
  minParticipants: number;
  maxParticipants: number;
  priceTiers: PriceTier[];
  deadline: string;
  pickupTime: string;
  pickup: Pickup;
  /** Only for PUT: the `version` of the details the form was filled from (D05). */
  version?: number;
}
