import L from 'leaflet';

import styles from './Map.module.css';

/** The pickup point pin, shared by the details mini-map and the campaign form. */
export const pointIcon = L.divIcon({
  className: styles.pinAnchor,
  html: `<span class="${styles.point}"></span>`,
  iconSize: [0, 0],
});
