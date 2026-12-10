import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router';

import { ApiError } from './api/client';
import { NearbyPage } from './features/nearby/NearbyPage';
import { AppLayout } from './layout/AppLayout';
import { LocationProvider } from './location/LocationProvider';
import {
  CampaignDetailsPage,
  CreateCampaignPage,
  DashboardPage,
  LoginPage,
  NotFoundPage,
  SignUpPage,
} from './pages/pages';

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
              <Route path="dashboard" element={<DashboardPage />} />
              <Route path="create" element={<CreateCampaignPage />} />
              <Route path="login" element={<LoginPage />} />
              <Route path="signup" element={<SignUpPage />} />
              <Route path="*" element={<NotFoundPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </LocationProvider>
    </QueryClientProvider>
  );
}
