import { keepPreviousData, useInfiniteQuery } from '@tanstack/react-query';

import { apiFetch } from './client';
import type { CampaignSummary, Category, Page, SortKey } from './types';

export const NEARBY_PAGE_SIZE = 50;

export interface NearbyParams {
  lat: number;
  lng: number;
  radiusKm: number;
  q: string;
  category: Category | null;
  sort: SortKey;
}

export function fetchNearby(params: NearbyParams, page: number, signal?: AbortSignal) {
  return apiFetch<Page<CampaignSummary>>('/campaigns/nearby', {
    query: {
      lat: params.lat,
      lng: params.lng,
      radiusKm: params.radiusKm,
      q: params.q.trim() || undefined,
      category: params.category,
      sort: params.sort,
      page,
      size: NEARBY_PAGE_SIZE,
    },
    signal,
  });
}

/** Radius search (UC04, UC05); disabled until a location is chosen. Keeps old results while refetching. */
export function useNearbyCampaigns(params: NearbyParams | null) {
  return useInfiniteQuery({
    queryKey: ['campaigns', 'nearby', params],
    queryFn: ({ pageParam, signal }) => fetchNearby(params!, pageParam, signal),
    initialPageParam: 0,
    getNextPageParam: (last) =>
      (last.page + 1) * last.size < last.totalElements ? last.page + 1 : undefined,
    enabled: params !== null,
    placeholderData: keepPreviousData,
  });
}
