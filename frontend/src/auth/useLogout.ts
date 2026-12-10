import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router';

import { resetCallerData } from '../api/auth';
import { clearToken } from '../api/token';

interface LogoutState {
  logout?: boolean;
}

/**
 * Logout (FR02): there is no server session (D30), so it forgets the token and the caller's data.
 * It first goes to the map and forgets the token only there (`useFinishLogout`): a protected page
 * still on screen would see the token gone and send the user to the login page, as after an
 * expired session.
 */
export function useLogout() {
  const navigate = useNavigate();
  return () => {
    const state: LogoutState = { logout: true };
    void navigate('/campaigns', { state });
  };
}

/** Completes a logout once its navigation has happened; mounted once in the layout. */
export function useFinishLogout() {
  const location = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const logout = (location.state as LogoutState | null)?.logout === true;

  useEffect(() => {
    if (!logout) return;
    clearToken();
    resetCallerData(queryClient);
    // Drop the flag, so going back to this entry does not log out again.
    void navigate(location.pathname + location.search, { replace: true, state: null });
  }, [logout, location.pathname, location.search, navigate, queryClient]);
}
