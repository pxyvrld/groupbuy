import { createContext, useContext } from 'react';

import type { Place, RecentPlace } from './storage';

export interface LocationContextValue {
  /** The point searched around, or `null` before the first choice. */
  place: Place | null;
  radiusKm: number;
  recent: RecentPlace[];
  setRadius: (km: number) => void;
  /**
   * Sets the point at once with a fallback label, then asks for the place name (D34).
   * `accuracyM` comes from the browser location; a poor one asks the user to check the point.
   */
  choosePoint: (lat: number, lng: number, source: Place['source'], accuracyM?: number) => void;
  chooseRecent: (recent: RecentPlace) => void;
  /** Accuracy in metres of the current browser location when it is too poor to trust, otherwise `null`. */
  approximateM: number | null;
  dismissApproximate: () => void;
  /** The next map click sets the point. */
  picking: boolean;
  setPicking: (picking: boolean) => void;
  dialogOpen: boolean;
  openDialog: () => void;
  closeDialog: () => void;
}

export const LocationContext = createContext<LocationContextValue | null>(null);

export function useLocationChoice(): LocationContextValue {
  const value = useContext(LocationContext);
  if (!value) {
    throw new Error('useLocationChoice outside LocationProvider');
  }
  return value;
}
