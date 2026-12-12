import { describe, expect, it } from 'vitest';

import { savingsCampaigns, savingText, unitSaving } from './savings';

const plain = (text: string | null) => text?.replace(/\s/gu, ' ') ?? null;

describe('unitSaving and savingText', () => {
  it('is the base price minus the current price', () => {
    expect(unitSaving(129, 115)).toBe(14);
    expect(plain(savingText(129, 115))).toBe('Razem taniej o 14 zł');
  });

  it('counts in grosze, without float errors', () => {
    expect(unitSaving(0.3, 0.1)).toBe(0.2);
    expect(unitSaving(129.99, 115.49)).toBe(14.5);
    expect(plain(savingText(129.99, 115.49))).toBe('Razem taniej o 14,50 zł');
  });

  it('hides when nothing is saved or a price is unknown', () => {
    expect(savingText(42, 42)).toBeNull();
    expect(savingText(42, 50)).toBeNull();
    expect(savingText(Number.NaN, Number.NaN)).toBeNull();
  });
});

describe('savingsCampaigns', () => {
  it.each([
    [1, 'w 1 zakończonej kampanii'],
    [2, 'w 2 zakończonych kampaniach'],
    [5, 'w 5 zakończonych kampaniach'],
  ])('%s campaigns', (count, text) => {
    expect(savingsCampaigns({ totalSaved: 10, campaignsCount: count })).toBe(text);
  });

  it('is hidden while nothing was saved', () => {
    expect(savingsCampaigns({ totalSaved: 0, campaignsCount: 3 })).toBeNull();
    expect(savingsCampaigns({ totalSaved: 0, campaignsCount: 0 })).toBeNull();
  });
});
