import { keepPreviousData, useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { apiFetch } from './client';
import type {
  CampaignDetails,
  CampaignRequest,
  CampaignSummary,
  Category,
  Page,
  Participant,
  Participation,
  Savings,
  SortKey,
} from './types';

export const NEARBY_PAGE_SIZE = 50;

/** The next page of a paged list, while some elements are not loaded yet. */
const nextPage = <T>(last: Page<T>) => ((last.page + 1) * last.size < last.totalElements ? last.page + 1 : undefined);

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
    getNextPageParam: nextPage,
    enabled: params !== null,
    placeholderData: keepPreviousData,
  });
}

/** Campaign details with the caller's context (UC06, D25). */
export function useCampaign(id: string | undefined) {
  return useQuery({
    queryKey: ['campaign', id],
    queryFn: ({ signal }) => apiFetch<CampaignDetails>(`/campaigns/${id}`, { signal }),
    enabled: id !== undefined,
  });
}

/** The organizer's participant list (UC14): ACTIVE and PICKED_UP, oldest first. */
export function useParticipants(id: string | null, enabled = true) {
  return useQuery({
    queryKey: ['campaign', id, 'participants'],
    queryFn: ({ signal }) => apiFetch<Participant[]>(`/campaigns/${id}/participants`, { signal }),
    enabled: id !== null && enabled,
  });
}

export const MY_PAGE_SIZE = 50;

/** "Biorę udział" (UC09): every participation, also cancelled ones, newest first. */
export function useMyParticipations() {
  return useInfiniteQuery({
    queryKey: ['my', 'participations'],
    queryFn: ({ pageParam, signal }) =>
      apiFetch<Page<Participation>>('/me/participations', { query: { page: pageParam, size: MY_PAGE_SIZE }, signal }),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

/** "Organizuję" (FR17): the caller's campaigns in every state, newest first. */
export function useMyCampaigns() {
  return useInfiniteQuery({
    queryKey: ['my', 'campaigns'],
    queryFn: ({ pageParam, signal }) =>
      apiFetch<Page<CampaignSummary>>('/me/campaigns', { query: { page: pageParam, size: MY_PAGE_SIZE }, signal }),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

/** What the caller saved in finished campaigns (D38); refreshed with the other "my" lists. */
export function useMySavings() {
  return useQuery({
    queryKey: ['my', 'savings'],
    queryFn: ({ signal }) => apiFetch<Savings>('/me/savings', { signal }),
  });
}

/**
 * After any change of a campaign or a participation: its details (and participant list), the
 * search results and the caller's lists show the new state. A failed action is followed by the
 * same refresh, because a conflict (409) means the state on screen is out of date.
 */
function useRefreshCampaign() {
  const queryClient = useQueryClient();
  return (id: string) =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ['campaign', id] }),
      queryClient.invalidateQueries({ queryKey: ['campaigns'] }),
      queryClient.invalidateQueries({ queryKey: ['my'] }),
    ]);
}

function useCampaignAction<TVars, TResult>(
  campaignId: (vars: TVars) => string,
  action: (vars: TVars) => Promise<TResult>,
) {
  const refresh = useRefreshCampaign();
  return useMutation({
    mutationFn: action,
    onSettled: (_data, _error, vars) => refresh(campaignId(vars)),
  });
}

/** Join (UC07); rejoining reactivates the cancelled participation (D06). */
export function useJoin() {
  return useCampaignAction(
    (id: string) => id,
    (id: string) => apiFetch<Participation>(`/campaigns/${id}/participations`, { method: 'POST' }),
  );
}

/** Resign (UC08). */
export function useLeave() {
  return useCampaignAction(
    (id: string) => id,
    (id: string) => apiFetch<void>(`/campaigns/${id}/participations/me`, { method: 'DELETE' }),
  );
}

export function useCancelCampaign() {
  return useCampaignAction(
    (id: string) => id,
    (id: string) => apiFetch<CampaignDetails>(`/campaigns/${id}/cancel`, { method: 'POST' }),
  );
}

export function useCompleteCampaign() {
  return useCampaignAction(
    (id: string) => id,
    (id: string) => apiFetch<CampaignDetails>(`/campaigns/${id}/complete`, { method: 'POST' }),
  );
}

/** Marks a participant's pickup (UC15). */
export function useMarkPickedUp() {
  return useCampaignAction(
    (vars: { campaignId: string; participationId: string }) => vars.campaignId,
    ({ campaignId, participationId }) =>
      apiFetch<Participant>(`/campaigns/${campaignId}/participations/${participationId}/picked-up`, { method: 'POST' }),
  );
}

/** Creates a campaign (UC10); the new campaign is shown in the search at once. */
export function useCreateCampaign() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: CampaignRequest) =>
      apiFetch<CampaignDetails>('/campaigns', { method: 'POST', body: request }),
    onSuccess: (details) => {
      queryClient.setQueryData(['campaign', details.id], details);
      void queryClient.invalidateQueries({ queryKey: ['campaigns'] });
      void queryClient.invalidateQueries({ queryKey: ['my'] });
    },
  });
}

/** Edits a campaign (UC12) with the `version` the form was filled from (D05). */
export function useUpdateCampaign(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: CampaignRequest) =>
      apiFetch<CampaignDetails>(`/campaigns/${id}`, { method: 'PUT', body: request }),
    onSuccess: (details) => {
      queryClient.setQueryData(['campaign', id], details);
      void queryClient.invalidateQueries({ queryKey: ['campaigns'] });
      void queryClient.invalidateQueries({ queryKey: ['my'] });
    },
  });
}
