import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useSyncExternalStore } from 'react';

import { apiFetch } from './client';
import { AUTH_CHANGE_EVENT, getToken } from './token';
import type { User } from './types';

function subscribe(onChange: () => void) {
  window.addEventListener(AUTH_CHANGE_EVENT, onChange);
  window.addEventListener('storage', onChange);
  return () => {
    window.removeEventListener(AUTH_CHANGE_EVENT, onChange);
    window.removeEventListener('storage', onChange);
  };
}

/** The stored token, updated when it is set, removed, or changed in another tab. */
export function useToken(): string | null {
  return useSyncExternalStore(subscribe, getToken, () => null);
}

/** The logged-in user (`GET /api/me`), or `null` for a guest. */
export function useMe() {
  const token = useToken();
  const queryClient = useQueryClient();

  useEffect(() => {
    if (!token) {
      queryClient.removeQueries({ queryKey: ['me'] });
    }
  }, [token, queryClient]);

  return useQuery({
    queryKey: ['me', token],
    queryFn: ({ signal }) => apiFetch<User>('/me', { signal }),
    enabled: token !== null,
    staleTime: 5 * 60_000,
    retry: false,
  });
}
