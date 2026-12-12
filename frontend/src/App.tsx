import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router';

import { ApiError } from './api/client';
import { GuestOnly, RequireAuth } from './auth/guards';
import { AuthPage } from './features/auth/AuthPage';
import { CampaignDetailsPage } from './features/campaign/CampaignDetailsPage';
import { CreateCampaignPage, EditCampaignPage } from './features/campaign-form/CampaignFormPages';
import { DashboardPage } from './features/dashboard/DashboardPage';
import { NearbyPage } from './features/nearby/NearbyPage';
import { AppLayout } from './layout/AppLayout';
import { LocationProvider } from './location/LocationProvider';
import { NotFoundPage } from './pages/pages';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      // Client errors (4xx) will not change on retry; network and server errors may.
      retry: (failureCount, error) =>
        failureCount < 2 && !(error instanceof ApiError && error.status >= 400 && error.status < 500),
    },
  },
});

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <LocationProvider>
        <BrowserRouter>
          <Routes>
            <Route element={<AppLayout />}>
              <Route index element={<Navigate to="/campaigns" replace />} />
              <Route path="campaigns" element={<NearbyPage />} />
              <Route path="campaign/:id" element={<CampaignDetailsPage />} />
              <Route
                path="campaign/:id/edit"
                element={
                  <RequireAuth>
                    <EditCampaignPage />
                  </RequireAuth>
                }
              />
              <Route
                path="dashboard"
                element={
                  <RequireAuth>
                    <DashboardPage />
                  </RequireAuth>
                }
              />
              <Route
                path="create"
                element={
                  <RequireAuth>
                    <CreateCampaignPage />
                  </RequireAuth>
                }
              />
              <Route
                path="login"
                element={
                  <GuestOnly>
                    <AuthPage key="login" mode="login" />
                  </GuestOnly>
                }
              />
              <Route
                path="signup"
                element={
                  <GuestOnly>
                    <AuthPage key="signup" mode="signup" />
                  </GuestOnly>
                }
              />
              <Route path="*" element={<NotFoundPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </LocationProvider>
    </QueryClientProvider>
  );
}
