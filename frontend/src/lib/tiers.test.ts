import { describe, expect, it } from 'vitest';

import { nextTierFor, nextTierMessage, nextTierShort, tierChips, unitPriceFor } from './tiers';

const plain = (text: string) => text.replace(/\s/gu, ' ');

describe('tierChips', () => {
  // The mockup card: base 42 zł, from 10 people 36 zł, from 20 people 32 zł.
  const tiers = [
    { minParticipants: 20, unitPrice: 32 },
    { minParticipants: 10, unitPrice: 36 },
  ];

  it('starts with the base price and ends with an open range', () => {
    expect(tierChips(42, tiers, 14).map((c) => [c.range, c.price])).toEqual([
      ['1–9', 42],
      ['10–19', 36],
      ['20+', 32],
    ]);
  });

  it.each([
    [0, '1–9'],
    [9, '1–9'],
    [10, '10–19'],
    [14, '10–19'],
    [20, '20+'],
    [30, '20+'],
  ])('%s participants → active %s', (count, range) => {
    expect(tierChips(42, tiers, count).filter((c) => c.active).map((c) => c.range)).toEqual([range]);
  });

  it('has no base chip when the first tier starts at one person', () => {
    const chips = tierChips(89, [{ minParticipants: 1, unitPrice: 79 }, { minParticipants: 8, unitPrice: 72 }], 0);
    expect(chips.map((c) => c.range)).toEqual(['1–7', '8+']);
    expect(chips.some((c) => c.active)).toBe(false);
  });

  it('shows a single number for a one-person range', () => {
    const chips = tierChips(50, [{ minParticipants: 2, unitPrice: 45 }, { minParticipants: 3, unitPrice: 40 }], 2);
    expect(chips.map((c) => c.range)).toEqual(['1', '2', '3+']);
  });

  it('without tiers gives only the base price', () => {
    expect(tierChips(42, [], 3)).toEqual([{ range: '1+', price: 42, active: true }]);
  });
});

describe('nextTierMessage', () => {
  it.each([
    [6, 'Jeszcze 6 osób i cena spadnie do 32 zł'],
    [1, 'Jeszcze 1 osoba i cena spadnie do 32 zł'],
    [3, 'Jeszcze 3 osoby i cena spadnie do 32 zł'],
  ])('%s people needed', (needed, expected) => {
    expect(plain(nextTierMessage({ minParticipants: 20, unitPrice: 32, participantsNeeded: needed }))).toBe(expected);
  });

  it('tells when the lowest price is reached', () => {
    expect(nextTierMessage(null)).toBe('Najniższa cena osiągnięta');
  });

  it('has a short form for the phone card', () => {
    expect(plain(nextTierShort({ minParticipants: 20, unitPrice: 32, participantsNeeded: 6 }))).toBe('−6 osób do 32 zł');
  });
});

describe('nextTierFor and unitPriceFor', () => {
  const tiers = [
    { minParticipants: 20, unitPrice: 32 },
    { minParticipants: 10, unitPrice: 36 },
  ];

  it.each([
    [0, { minParticipants: 10, unitPrice: 36, participantsNeeded: 10 }, 42],
    [9, { minParticipants: 10, unitPrice: 36, participantsNeeded: 1 }, 42],
    [10, { minParticipants: 20, unitPrice: 32, participantsNeeded: 10 }, 36],
    [19, { minParticipants: 20, unitPrice: 32, participantsNeeded: 1 }, 36],
    [20, null, 32],
    [25, null, 32],
  ])('%s participants', (count, next, price) => {
    expect(nextTierFor(tiers, count)).toEqual(next);
    expect(unitPriceFor(42, tiers, count)).toBe(price);
  });
});
