/** JWT in localStorage (D09). Changes are announced with a window event, so the UI can refresh. */

const TOKEN_KEY = 'groupbuy.token';
export const AUTH_CHANGE_EVENT = 'groupbuy:auth-change';

/**
 * Whether the token went because the API rejected it (D30), not by logging out. Kept in memory: it
 * belongs to this tab and is gone after a reload.
 */
let expired = false;

export function getToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token: string): void {
  expired = false;
  localStorage.setItem(TOKEN_KEY, token);
  window.dispatchEvent(new Event(AUTH_CHANGE_EVENT));
}

/** Removes the token: on logout, or with `expired` when the API rejected the one it was sent (D30). */
export function clearToken(reason?: 'expired'): void {
  try {
    localStorage.removeItem(TOKEN_KEY);
  } catch {
    // Storage blocked: nothing to remove.
  }
  expired = reason === 'expired';
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event(AUTH_CHANGE_EVENT));
  }
}

/** Whether the last token of this tab was rejected by the API rather than removed on logout. */
export function tokenExpired(): boolean {
  return expired;
}
