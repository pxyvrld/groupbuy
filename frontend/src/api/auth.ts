import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { useEffect, useSyncExternalStore } from 'react';

import { apiFetch } from './client';
import { AUTH_CHANGE_EVENT, getToken, setToken } from './token';
import type { TokenResponse, User } from './types';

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

export interface Credentials {
  email: string;
  password: string;
}

export interface Registration extends Credentials {
  displayName: string;
}

/** `POST /api/auth/login` (UC02); stores the token (D09). */
export async function login(credentials: Credentials): Promise<void> {
  const { token } = await apiFetch<TokenResponse>('/auth/login', { method: 'POST', body: credentials });
  setToken(token);
}

/** `POST /api/auth/register` (UC01). Registration returns no token, so it logs in right after. */
export async function register(registration: Registration): Promise<void> {
  await apiFetch<User>('/auth/register', { method: 'POST', body: registration });
  await login({ email: registration.email, password: registration.password });
}

/**
 * After the caller changes: their lists are dropped, and campaign details are fetched again,
 * because they hold the caller's context (D25).
 */
export function resetCallerData(queryClient: QueryClient) {
  queryClient.removeQueries({ queryKey: ['my'] });
  void queryClient.invalidateQueries({ queryKey: ['campaign'] });
}

export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({ mutationFn: login, onSuccess: () => resetCallerData(queryClient) });
}

export function useRegister() {
  const queryClient = useQueryClient();
  return useMutation({ mutationFn: register, onSuccess: () => resetCallerData(queryClient) });
}
