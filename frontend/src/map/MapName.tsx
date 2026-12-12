import { useEffect } from 'react';
import { useMap } from 'react-leaflet';

/**
 * Names a map for assistive technology: a region with a label on the Leaflet container. Set after
 * the map is created, because react-leaflet's `MapContainer` passes only `id`, `className` and
 * `style` to its element, so ARIA attributes given to it as props never reach the page.
 */
export function MapName({ label }: { label: string }) {
  const map = useMap();
  useEffect(() => {
    const container = map.getContainer();
    container.setAttribute('role', 'region');
    container.setAttribute('aria-label', label);
  }, [map, label]);
  return null;
}
