import { ApiError } from '../api/client';

/**
 * Polish messages for the `code` field of Problem Details (docs/api.md, section "Błędy"),
 * plus the client's own codes. A test checks that every code of the table has a message.
 */
export const ERROR_MESSAGES: Record<string, string> = {
  VALIDATION_ERROR: 'Popraw zaznaczone dane i spróbuj ponownie.',
  MALFORMED_REQUEST: 'Serwer nie mógł odczytać żądania. Odśwież stronę i spróbuj ponownie.',
  UNAUTHORIZED: 'Zaloguj się, aby to zrobić.',
  INVALID_TOKEN: 'Sesja wygasła. Zaloguj się ponownie.',
  INVALID_CREDENTIALS: 'Nieprawidłowy e-mail lub hasło.',
  FORBIDDEN: 'Nie masz uprawnień do tej operacji.',
  NOT_FOUND: 'Nie znaleziono tej strony ani kampanii.',
  UNSUPPORTED_REQUEST: 'Serwer nie obsługuje tego żądania.',
  CONFLICT: 'Tej operacji nie można teraz wykonać. Odśwież stronę i sprawdź aktualny stan.',
  EMAIL_TAKEN: 'Konto z tym adresem e-mail już istnieje. Zaloguj się albo użyj innego adresu.',
  CAMPAIGN_NOT_EDITABLE: 'Kampanii nie można już edytować: ma uczestników albo nie jest otwarta.',
  VERSION_CONFLICT: 'Kampania zmieniła się w międzyczasie. Wczytaj ją ponownie i wprowadź zmiany jeszcze raz.',
  CAMPAIGN_NOT_CANCELLABLE: 'Zakończonej ani anulowanej kampanii nie można anulować.',
  CAMPAIGN_NOT_ACTIVE: 'Ta kampania nie przyjmuje już zgłoszeń.',
  DEADLINE_PASSED: 'Termin zbiórki minął.',
  ALREADY_JOINED: 'Już uczestniczysz w tej kampanii.',
  CAMPAIGN_FULL: 'Wszystkie miejsca w tej kampanii są zajęte.',
  NOT_PARTICIPATING: 'Nie uczestniczysz w tej kampanii.',
  CAMPAIGN_NOT_CLOSED: 'Tę operację można wykonać dopiero po zamknięciu zbiórki.',
  PARTICIPATION_NOT_ACTIVE: 'To uczestnictwo zostało już anulowane albo odebrane.',
  IMAGE_TOO_LARGE: 'Zdjęcie jest za duże. Wybierz plik do 5 MB.',
  IMAGE_TYPE_NOT_SUPPORTED: 'To nie jest zdjęcie JPEG, PNG ani WebP. Wybierz inny plik.',
  IMAGE_UNREADABLE: 'Nie udało się odczytać zdjęcia. Plik może być uszkodzony albo mieć zbyt dużą rozdzielczość.',
  IMAGE_UPLOAD_LIMIT: 'Wysłano zbyt wiele zdjęć w ciągu godziny. Spróbuj ponownie później.',
  INTERNAL_ERROR: 'Wystąpił błąd serwera. Spróbuj ponownie za chwilę.',
  NETWORK_ERROR: 'Brak połączenia z serwerem. Sprawdź internet i spróbuj ponownie.',
  UNKNOWN_ERROR: 'Coś poszło nie tak. Spróbuj ponownie.',
};

const FALLBACK = 'Coś poszło nie tak. Spróbuj ponownie.';

/** Message to show for any error thrown by a request; unknown codes get a general message. */
export function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return ERROR_MESSAGES[error.code] ?? FALLBACK;
  }
  return FALLBACK;
}

/**
 * Field messages of a `VALIDATION_ERROR` keyed by field path (`pickup.lat`, `priceTiers[1].unitPrice`);
 * an error of the whole object is under `''`. The server writes them in Polish, so forms show them
 * next to the field as they are. Empty for any other error.
 */
export function fieldErrors(error: unknown): Record<string, string> {
  if (!(error instanceof ApiError) || error.code !== 'VALIDATION_ERROR') {
    return {};
  }
  const result: Record<string, string> = {};
  for (const { field, message } of error.errors) {
    const key = field ?? '';
    result[key] = result[key] ? `${result[key]} ${message}` : message;
  }
  return result;
}
