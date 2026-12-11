import L from 'leaflet';
import { Minus, Plus } from 'lucide-react';
import { useEffect, useRef, type ReactNode } from 'react';
import { useMap } from 'react-leaflet';

import styles from './Map.module.css';

/** Zoom buttons, and any extra map buttons after them. Clicks and scrolls on them do not reach the map. */
export function MapControls({ children, className }: { children?: ReactNode; className?: string }) {
  const map = useMap();
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (ref.current) {
      L.DomEvent.disableClickPropagation(ref.current);
      L.DomEvent.disableScrollPropagation(ref.current);
    }
  }, []);

  return (
    <div ref={ref} className={className ? `${styles.controls} ${className}` : styles.controls}>
      <button type="button" className={styles.control} onClick={() => map.zoomIn()} aria-label="Przybliż">
        <Plus size={18} aria-hidden="true" />
      </button>
      <button type="button" className={styles.control} onClick={() => map.zoomOut()} aria-label="Oddal">
        <Minus size={18} aria-hidden="true" />
      </button>
      {children}
    </div>
  );
}
