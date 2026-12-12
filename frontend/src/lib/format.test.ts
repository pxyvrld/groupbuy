import { describe, expect, it } from 'vitest';

import {
  splitPrice,
  endsWithinDay,
  formatCoords,
  formatDistance,
  formatDeadline,
  formatPickupTime,
  formatShortDateTime,
  formatPrice,
  formatRadius,
  formatTimeLeft,
  plural,
} from './format';
import { clampRadius, parseRadius } from './radius';

/** Intl puts non-breaking spaces between the amount and "zł"; compare with plain spaces. */
const plain = (text: string) => text.replace(/\s/gu, ' ');

describe('formatPrice', () => {
  it.each([
    [36, '36 zł'],
    [36.5, '36,50 zł'],
    [32.05, '32,05 zł'],
    [0.99, '0,99 zł'],
    [42.0, '42 zł'],
    [1500, '1500 zł'],
  ])('%s → %s', (value, expected) => {
    expect(plain(formatPrice(value))).toBe(expected);
  });

  it('does not show floating point noise', () => {
    expect(plain(formatPrice(0.1 + 0.2))).toBe('0,30 zł');
  });
});

describe('splitPrice', () => {
  it('sets the currency apart from a formatted price', () => {
    expect(splitPrice(formatPrice(79))).toEqual(['79', 'zł']);
    expect(splitPrice(formatPrice(1234.5))[1]).toBe('zł');
    expect(splitPrice(formatPrice(1234.5))[0]).not.toContain('zł');
  });

  it('leaves text without a currency whole', () => {
    expect(splitPrice('?')).toEqual(['?', null]);
  });
});

describe('formatDistance', () => {
  it.each([
    [0.004, '10 m'],
    [0.85, '850 m'],
    [0.996, '1 km'],
    [1, '1 km'],
    [1.24, '1,2 km'],
    [2.4, '2,4 km'],
    [9.94, '9,9 km'],
    [12.3, '12 km'],
    [49.6, '50 km'],
  ])('%s km → %s', (km, expected) => {
    expect(plain(formatDistance(km))).toBe(expected);
  });
});

describe('formatRadius', () => {
  it.each([
    [0.5, '0,5 km'],
    [5, '5 km'],
    [12.5, '12,5 km'],
    [50, '50 km'],
  ])('%s → %s', (km, expected) => {
    expect(formatRadius(km)).toBe(expected);
  });
});

describe('plural', () => {
  const people = (n: number) => `${n} ${plural(n, 'osoba', 'osoby', 'osób')}`;

  it.each([
    [0, '0 osób'],
    [1, '1 osoba'],
    [2, '2 osoby'],
    [4, '4 osoby'],
    [5, '5 osób'],
    [12, '12 osób'],
    [14, '14 osób'],
    [22, '22 osoby'],
    [25, '25 osób'],
    [112, '112 osób'],
    [124, '124 osoby'],
  ])('%s → %s', (n, expected) => {
    expect(people(n)).toBe(expected);
  });
});

describe('formatTimeLeft', () => {
  const now = new Date('2026-12-10T12:00:00Z');
  const plus = (ms: number) => new Date(now.getTime() + ms).toISOString();
  const MIN = 60_000;
  const HOUR = 60 * MIN;
  const DAY = 24 * HOUR;

  it.each([
    [2 * DAY + 5 * HOUR, '2 dni'],
    [DAY, '1 dzień'],
    [5 * DAY, '5 dni'],
    [18 * HOUR + 59 * MIN, '18 h'],
    [HOUR, '1 h'],
    [45 * MIN, '45 min'],
    [30_000, '< 1 min'],
    [0, 'zakończona'],
    [-HOUR, 'zakończona'],
  ])('%s ms → %s', (ms, expected) => {
    expect(formatTimeLeft(plus(ms), now)).toBe(expected);
  });

  it('marks the last day', () => {
    expect(endsWithinDay(plus(18 * HOUR), now)).toBe(true);
    expect(endsWithinDay(plus(2 * DAY), now)).toBe(false);
    expect(endsWithinDay(plus(-HOUR), now)).toBe(false);
  });
});

describe('formatPickupTime', () => {
  it('gives weekday, date and time in the given time zone', () => {
    // Saturday 19.12.2026, 10:00 in Warsaw (UTC+1).
    expect(formatPickupTime('2026-12-19T09:00:00Z', 'Europe/Warsaw')).toBe('sob. 19.12, 10:00');
  });
});

describe('formatDeadline', () => {
  it('names the day and the time in Polish', () => {
    expect(formatDeadline('2026-12-17T19:00:00Z', 'Europe/Warsaw')).toBe('czw. 17.12 o 20:00');
  });
});

describe('formatShortDateTime', () => {
  it('gives the day, the month and the time', () => {
    expect(formatShortDateTime('2026-12-02T17:40:00Z', 'Europe/Warsaw')).toBe('02.12, 18:40');
  });
});

describe('formatCoords', () => {
  it('shows two decimal places with a Polish comma', () => {
    expect(formatCoords(50.0614, 19.9366)).toBe('50,06 · 19,94');
  });
});

describe('radius', () => {
  it.each([
    [5, 5],
    [0.2, 0.5],
    [80, 50],
    [3.3, 3.5],
    [3.2, 3],
    [Number.NaN, 5],
  ])('clampRadius(%s) → %s', (value, expected) => {
    expect(clampRadius(value)).toBe(expected);
  });

  it.each([
    [null, 5],
    ['', 5],
    ['20', 20],
    ['2,5', 2.5],
    ['abc', 5],
    ['100', 50],
  ])('parseRadius(%s) → %s', (raw, expected) => {
    expect(parseRadius(raw)).toBe(expected);
  });
});
