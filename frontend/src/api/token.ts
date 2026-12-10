/** JWT in localStorage (D09). Changes are announced with a window event, so the UI can refresh. */

const TOKEN_KEY = 'groupbuy.token';
/** Set for this tab when the API rejected the token, so the login page can say the session expired. */
const EXPIRED_KEY = 'groupbuy.sessionExpired';
export const AUTH_CHANGE_EVENT = 'groupbuy:auth-change';

export function getToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token: string): void {
  forgetSessionExpired();
  localStorage.setItem(TOKEN_KEY, token);
  window.dispatchEvent(new Event(AUTH_CHANGE_EVENT));
}

/**
 * Removes the token: on logout, or with `expired` when the API rejected it (D30), which the login
 * page then explains.
 */
export function clearToken(reason?: 'expired'): void {
  try {
    localStorage.removeItem(TOKEN_KEY);
  } catch {
    // Storage blocked: nothing to remove.
  }
  if (reason === 'expired') {
    try {
      sessionStorage.setItem(EXPIRED_KEY, '1');
    } catch {
      // Not remembered: the login page shows no note.
    }
  }
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event(AUTH_CHANGE_EVENT));
  }
}

/** Whether the last session ended because the token expired (not by logging out). */
export function sessionExpired(): boolean {
  try {
    return sessionStorage.getItem(EXPIRED_KEY) === '1';
  } catch {
    return false;
  }
}

export function forgetSessionExpired(): void {
  try {
    sessionStorage.removeItem(EXPIRED_KEY);
  } catch {
    // Nothing stored.
  }
}
