import { useState, type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';

import { useToken } from '../api/auth';
import { tokenExpired } from '../api/token';
import { loginState, returnPath } from './redirect';

/**
 * A screen for logged-in users. A guest goes to the login page and comes back here after logging
 * in. When the screen opened with a token and the API has just rejected it (D30), the login page
 * also says the session expired.
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const token = useToken();
  const location = useLocation();
  const [hadToken] = useState(() => token !== null);
  if (!token) {
    const state = loginState(location.pathname + location.search, hadToken, tokenExpired());
    return <Navigate to="/login" replace state={state} />;
  }
  return children;
}

/** Login and registration: a logged-in user does not log in again (docs/use-cases.md). */
export function GuestOnly({ children }: { children: ReactNode }) {
  const token = useToken();
  const location = useLocation();
  if (token) {
    return <Navigate to={returnPath(location.state)} replace />;
  }
  return children;
}
