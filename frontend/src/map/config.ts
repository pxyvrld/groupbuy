import L from 'leaflet';

/** Kraków, Rynek Główny: the view before a location is chosen. */
export const DEFAULT_CENTER: L.LatLngTuple = [50.0614, 19.9366];
export const DEFAULT_ZOOM = 12;

export const TILE_URL = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
export const ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';
export const MAX_ZOOM = 19;

export const escapeHtml = (text: string) =>
  text.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);
