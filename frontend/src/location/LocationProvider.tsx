import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';

import { formatCoords } from '../lib/format';
import { clampRadius } from '../lib/radius';
import { cachedPlaceName, reverseGeocode } from './geocode';
import { isApproximate } from './geolocation';
import { LocationContext, type LocationContextValue } from './LocationContext';
import { addRecent, loadLocationState, saveLocationState, type LocationState, type Place } from './storage';

function fallbackLabel(lat: number, lng: number, source: Place['source']): string {
  return `${source === 'gps' ? 'Moja lokalizacja' : 'Punkt na mapie'} (${formatCoords(lat, lng)})`;
}

export function LocationProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<LocationState>(() => loadLocationState(localStorage));
  const [picking, setPickingState] = useState(false);
  // Not stored: after a reload the warning would refer to a choice made earlier.
  const [approximateM, setApproximateM] = useState<number | null>(null);

  const setPicking = useCallback((value: boolean) => {
    setPickingState(value);
    if (value) {
      setApproximateM(null);
    }
  }, []);
  // The first visit has no location yet: ask for one straight away.
  const [dialogOpen, setDialogOpen] = useState(() => state.place === null);
  const requestId = useRef(0);

  useEffect(() => {
    saveLocationState(localStorage, state);
  }, [state]);

  const setRadius = useCallback((km: number) => {
    setState((s) => {
      const radiusKm = clampRadius(km);
      const recent = s.place ? addRecent(s.recent, { ...s.place, radiusKm }) : s.recent;
      return { ...s, radiusKm, recent };
    });
  }, []);

  const choosePoint = useCallback((lat: number, lng: number, source: Place['source'], accuracyM?: number) => {
    const cached = cachedPlaceName(lat, lng);
    const place: Place = cached
      ? { lat, lng, source, label: cached, named: true }
      : { lat, lng, source, label: fallbackLabel(lat, lng, source), named: false };
    setState((s) => ({ ...s, place, recent: addRecent(s.recent, { ...place, radiusKm: s.radiusKm }) }));
    setPickingState(false);
    setApproximateM(accuracyM !== undefined && isApproximate(accuracyM) ? accuracyM : null);
    if (cached) {
      return;
    }
    const id = ++requestId.current;
    void reverseGeocode(lat, lng).then((name) => {
      if (!name || id !== requestId.current) {
        return;
      }
      setState((s) => {
        if (!s.place || s.place.lat !== lat || s.place.lng !== lng) {
          return s;
        }
        const named: Place = { ...s.place, label: name, named: true };
        const recent = s.recent.map((r) => (r.lat === lat && r.lng === lng ? { ...r, label: name, named: true } : r));
        return { ...s, place: named, recent };
      });
    });
  }, []);

  const chooseRecent = useCallback<LocationContextValue['chooseRecent']>((recent) => {
    const { radiusKm, ...place } = recent;
    setState((s) => ({
      place,
      radiusKm,
      recent: addRecent(s.recent, recent),
    }));
    setPickingState(false);
    setApproximateM(null);
  }, []);

  const value = useMemo<LocationContextValue>(
    () => ({
      place: state.place,
      radiusKm: state.radiusKm,
      recent: state.recent,
      setRadius,
      choosePoint,
      chooseRecent,
      approximateM,
      dismissApproximate: () => setApproximateM(null),
      picking,
      setPicking,
      dialogOpen,
      openDialog: () => setDialogOpen(true),
      closeDialog: () => setDialogOpen(false),
    }),
    [state, setRadius, choosePoint, chooseRecent, approximateM, picking, setPicking, dialogOpen],
  );

  return <LocationContext value={value}>{children}</LocationContext>;
}
