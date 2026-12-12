/**
 * Router state of the login page: where to go back after logging in (the page that sent the user
 * there) and, from a protected page whose token the API rejected, why the user has to log in again.
 */
export interface AuthRedirectState {
  from?: string;
  reason?: 'expired';
}

/**
 * The state a protected page sends to the login page. It says the session expired only when the
 * page had a token when it opened and the API rejected it: not for a guest, not after logging out.
 */
export function loginState(from: string, hadToken: boolean, tokenExpired: boolean): AuthRedirectState {
  return hadToken && tokenExpired ? { from, reason: 'expired' } : { from };
}

/** Whether the login page should say the session expired. */
export function sessionExpired(state: unknown): boolean {
  return (state as AuthRedirectState | null)?.reason === 'expired';
}

/**
 * The state without the reason, put back in place of the history entry once the note is on screen:
 * a reload or a return to this entry does not show it again, and the return path stays.
 */
export function withoutReason(state: unknown): AuthRedirectState | null {
  if (state === null || typeof state !== 'object') return null;
  const rest = { ...(state as AuthRedirectState) };
  delete rest.reason;
  return rest;
}

/**
 * The return path from the router state, only when it is a path of this app: `//host` or a full
 * URL would leave the site.
 */
export function returnPath(state: unknown, fallback = '/campaigns'): string {
  const from = (state as AuthRedirectState | null)?.from;
  if (
    typeof from === 'string' &&
    from.startsWith('/') &&
    !from.startsWith('//') &&
    !from.startsWith('/login') &&
    !from.startsWith('/signup')
  ) {
    return from;
  }
  return fallback;
}
