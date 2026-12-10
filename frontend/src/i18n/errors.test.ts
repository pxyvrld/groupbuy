import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

import { describe, expect, it } from 'vitest';

import { ApiError } from '../api/client';
import { ERROR_MESSAGES, fieldErrors, messageFor } from './errors';

/** Every `code` of the error table in docs/api.md (section "Błędy"). */
function codesFromApiDoc(): string[] {
  const doc = readFileSync(fileURLToPath(new URL('../../../docs/api.md', import.meta.url)), 'utf8');
  const section = doc.slice(doc.indexOf('## Błędy'), doc.indexOf('## Uwierzytelnianie'));
  return [...section.matchAll(/^\| `([A-Z_]+)` \|/gm)].map((m) => m[1]!);
}

describe('ERROR_MESSAGES', () => {
  const codes = codesFromApiDoc();

  it('reads the error table of docs/api.md', () => {
    expect(codes.length).toBeGreaterThanOrEqual(19);
    expect(codes).toContain('VALIDATION_ERROR');
    expect(codes).toContain('INTERNAL_ERROR');
  });

  it('has a Polish message for every code of docs/api.md', () => {
    const missing = codes.filter((code) => !ERROR_MESSAGES[code]);
    expect(missing).toEqual([]);
  });
});

describe('messageFor', () => {
  it.each([
    ['CAMPAIGN_FULL', 409, 'Wszystkie miejsca w tej kampanii są zajęte.'],
    ['INVALID_CREDENTIALS', 401, 'Nieprawidłowy e-mail lub hasło.'],
    ['VERSION_CONFLICT', 409, 'Kampania zmieniła się w międzyczasie. Wczytaj ją ponownie i wprowadź zmiany jeszcze raz.'],
    ['NETWORK_ERROR', 0, 'Brak połączenia z serwerem. Sprawdź internet i spróbuj ponownie.'],
  ])('maps %s by its code', (code, status, expected) => {
    expect(messageFor(new ApiError({ status, code }))).toBe(expected);
  });

  it('does not show the English detail of the server', () => {
    const error = new ApiError({ status: 409, code: 'DEADLINE_PASSED', title: 'Conflict', detail: 'Deadline passed' });
    expect(messageFor(error)).toBe('Termin zbiórki minął.');
  });

  it('gives a general message for an unknown code and for other errors', () => {
    expect(messageFor(new ApiError({ status: 418, code: 'TEAPOT' }))).toBe('Coś poszło nie tak. Spróbuj ponownie.');
    expect(messageFor(new TypeError('x'))).toBe('Coś poszło nie tak. Spróbuj ponownie.');
  });
});

describe('fieldErrors', () => {
  it('keys the server messages by field path', () => {
    const error = new ApiError({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [
        { field: 'radiusKm', message: 'musi być równe lub mniejsze od 50' },
        { field: 'priceTiers[1].unitPrice', message: 'musi być większe od 0' },
        { field: 'priceTiers[1].unitPrice', message: 'za dużo cyfr' },
        { field: null, message: 'Progi muszą rosnąć.' },
      ],
    });
    expect(fieldErrors(error)).toEqual({
      radiusKm: 'musi być równe lub mniejsze od 50',
      'priceTiers[1].unitPrice': 'musi być większe od 0 za dużo cyfr',
      '': 'Progi muszą rosnąć.',
    });
  });

  it('is empty for other errors', () => {
    expect(fieldErrors(new ApiError({ status: 409, code: 'CONFLICT' }))).toEqual({});
  });
});
