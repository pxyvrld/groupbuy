import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';

import { useToken } from '../api/auth';
import { returnPath, type AuthRedirectState } from './redirect';

/**
 * A screen for logged-in users. A guest, also one whose token has just expired (D30), goes to the
 * login page and comes back here after logging in.
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const token = useToken();
  const location = useLocation();
  if (!token) {
    const state: AuthRedirectState = { from: location.pathname + location.search };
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
