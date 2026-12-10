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

export function currentPosition(): Promise<{ lat: number; lng: number }> {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new GeolocationError(geolocationMessage(null)));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ lat: position.coords.latitude, lng: position.coords.longitude }),
      (error) => reject(new GeolocationError(geolocationMessage(error.code))),
      { enableHighAccuracy: false, timeout: 10_000, maximumAge: 60_000 },
    );
  });
}
