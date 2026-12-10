import { useCallback, useSyncExternalStore } from 'react';

export function useMediaQuery(query: string): boolean {
  const subscribe = useCallback(
    (onChange: () => void) => {
      const list = window.matchMedia(query);
      list.addEventListener('change', onChange);
      return () => list.removeEventListener('change', onChange);
    },
    [query],
  );
  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(query).matches,
    () => false,
  );
}

/** Phone layout: map/list toggle and bottom navigation (matches the CSS breakpoint). */
export const PHONE_QUERY = '(max-width: 767px)';

/** One-column layout of tablets and phones (matches the 1023px CSS breakpoint). */
export const SINGLE_COLUMN_QUERY = '(max-width: 1023px)';

export function usePrefersReducedMotion(): boolean {
  return useMediaQuery('(prefers-reduced-motion: reduce)');
}
