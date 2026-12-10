/** Where to go back after logging in: the page that sent the user to the login page. */
export interface AuthRedirectState {
  from?: string;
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
