/** Formatting for the Polish UI: prices in zł, distances, time left, pickup dates. */

const LOCALE = 'pl-PL';

const priceWhole = new Intl.NumberFormat(LOCALE, { style: 'currency', currency: 'PLN', maximumFractionDigits: 0 });
const priceCents = new Intl.NumberFormat(LOCALE, {
  style: 'currency',
  currency: 'PLN',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/** 36 → "36 zł", 36.5 → "36,50 zł". Whole amounts drop the decimals, as on the mockups. */
export function formatPrice(value: number): string {
  const cents = Math.round(value * 100);
  return cents % 100 === 0 ? priceWhole.format(cents / 100) : priceCents.format(cents / 100);
}

/** A formatted price split into the amount and the currency, so the currency can be set apart: "79 zł" → ["79", "zł"]. */
export function splitPrice(text: string): [string, string | null] {
  const match = /^(.*?)[\s\u00a0\u202f]+(zł)$/.exec(text);
  return match ? [match[1]!, match[2]!] : [text, null];
}

const oneDecimal = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 1 });
const noDecimals = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 0 });

/** Distance from the search point: "850 m" below 1 km, "1,2 km" below 10 km, then "12 km". */
export function formatDistance(km: number): string {
  if (km < 1) {
    const metres = Math.max(10, Math.round((km * 1000) / 10) * 10);
    return metres >= 1000 ? '1 km' : `${noDecimals.format(metres)} m`;
  }
  if (km < 10) {
    return `${oneDecimal.format(Math.round(km * 10) / 10)} km`;
  }
  return `${noDecimals.format(Math.round(km))} km`;
}

/** Search radius: 0.5 → "0,5 km", 5 → "5 km". */
export function formatRadius(km: number): string {
  return `${oneDecimal.format(km)} km`;
}

/**
 * Polish plural form: `one` for 1, `few` for 2–4 (but not 12–14) and 22–24, 32–34…,
 * `many` otherwise ("1 osoba", "3 osoby", "5 osób", "12 osób", "22 osoby").
 */
export function plural(count: number, one: string, few: string, many: string): string {
  const n = Math.abs(count);
  if (n === 1) {
    return one;
  }
  const lastDigit = n % 10;
  const lastTwo = n % 100;
  if (lastDigit >= 2 && lastDigit <= 4 && (lastTwo < 12 || lastTwo > 14)) {
    return few;
  }
  return many;
}

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

/** Time to the campaign deadline for the badge: "3 dni", "1 dzień", "18 h", "45 min", "< 1 min". */
export function formatTimeLeft(deadline: string | Date, now: Date = new Date()): string {
  const left = new Date(deadline).getTime() - now.getTime();
  if (left <= 0) {
    return 'zakończona';
  }
  if (left >= DAY) {
    const days = Math.floor(left / DAY);
    return `${days} ${plural(days, 'dzień', 'dni', 'dni')}`;
  }
  if (left >= HOUR) {
    return `${Math.floor(left / HOUR)} h`;
  }
  if (left >= MINUTE) {
    return `${Math.floor(left / MINUTE)} min`;
  }
  return '< 1 min';
}

/** Whether less than a day is left, so the badge can say it more urgently. */
export function endsWithinDay(deadline: string | Date, now: Date = new Date()): boolean {
  const left = new Date(deadline).getTime() - now.getTime();
  return left > 0 && left < DAY;
}

/** Pickup time in the map popup: "sob. 19.12, 10:00". */
export function formatPickupTime(value: string | Date, timeZone?: string): string {
  const date = new Date(value);
  const weekday = new Intl.DateTimeFormat(LOCALE, { weekday: 'short', timeZone }).format(date);
  const day = new Intl.DateTimeFormat(LOCALE, { day: '2-digit', month: '2-digit', timeZone }).format(date);
  const time = new Intl.DateTimeFormat(LOCALE, { hour: '2-digit', minute: '2-digit', timeZone }).format(date);
  return `${weekday} ${day}, ${time}`;
}

/** Deadline in a sentence: "czw. 17.12 o 20:00" ("Zbiórka kończy się w …"). */
export function formatDeadline(value: string | Date, timeZone?: string): string {
  const date = new Date(value);
  const weekday = new Intl.DateTimeFormat(LOCALE, { weekday: 'short', timeZone }).format(date);
  const day = new Intl.DateTimeFormat(LOCALE, { day: '2-digit', month: '2-digit', timeZone }).format(date);
  const time = new Intl.DateTimeFormat(LOCALE, { hour: '2-digit', minute: '2-digit', timeZone }).format(date);
  return `${weekday} ${day} o ${time}`;
}

/** Date and time of a list row: "02.12, 18:40". */
export function formatShortDateTime(value: string | Date, timeZone?: string): string {
  const date = new Date(value);
  const day = new Intl.DateTimeFormat(LOCALE, { day: '2-digit', month: '2-digit', timeZone }).format(date);
  const time = new Intl.DateTimeFormat(LOCALE, { hour: '2-digit', minute: '2-digit', timeZone }).format(date);
  return `${day}, ${time}`;
}

/** Short coordinates for labels: "50,06 · 19,94". */
export function formatCoords(lat: number, lng: number): string {
  const two = new Intl.NumberFormat(LOCALE, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `${two.format(lat)} · ${two.format(lng)}`;
}
