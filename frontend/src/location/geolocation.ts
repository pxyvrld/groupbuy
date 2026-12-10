/** Browser Geolocation API wrapped in a promise, with Polish error messages. */

export class GeolocationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'GeolocationError';
  }
}

export function geolocationMessage(code: number | null): string {
  switch (code) {
    case 1:
      return 'Przeglądarka nie ma zgody na lokalizację. Wskaż punkt na mapie albo zmień ustawienia strony.';
    case 2:
      return 'Nie udało się ustalić lokalizacji. Wskaż punkt na mapie.';
    case 3:
      return 'Ustalanie lokalizacji trwało zbyt długo. Spróbuj ponownie albo wskaż punkt na mapie.';
    default:
      return 'Ta przeglądarka nie udostępnia lokalizacji. Wskaż punkt na mapie.';
  }
}

/**
 * Above this radius of uncertainty the point usually comes from the IP address or Wi-Fi, not GPS,
 * and can be in another district or town: the user is asked to check it on the map.
 */
export const APPROXIMATE_ACCURACY_M = 5000;

export function isApproximate(accuracyM: number): boolean {
  return accuracyM > APPROXIMATE_ACCURACY_M;
}

/** "±12 km", "±5,8 km". */
export function formatAccuracy(accuracyM: number): string {
  const km = accuracyM / 1000;
  const value = new Intl.NumberFormat('pl-PL', { maximumFractionDigits: km < 10 ? 1 : 0 }).format(km);
  return `±${value}\u00a0km`;
}

export interface Position {
  lat: number;
  lng: number;
  /** Radius of uncertainty in metres (95% confidence), as reported by the browser. */
  accuracyM: number;
}

export function currentPosition(): Promise<Position> {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new GeolocationError(geolocationMessage(null)));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({ lat: coords.latitude, lng: coords.longitude, accuracyM: coords.accuracy }),
      (error) => reject(new GeolocationError(geolocationMessage(error.code))),
      { enableHighAccuracy: true, timeout: 10_000, maximumAge: 0 },
    );
  });
}
