import { describe, expect, it } from 'vitest';

import { APPROXIMATE_ACCURACY_M, formatAccuracy, isApproximate } from './geolocation';

const text = (s: string) => s.replace(/\s/gu, ' ');

describe('isApproximate', () => {
  it('accepts a point accurate to 5 km', () => {
    expect(APPROXIMATE_ACCURACY_M).toBe(5000);
    expect(isApproximate(25)).toBe(false);
    expect(isApproximate(5000)).toBe(false);
  });

  it('flags a point less accurate than 5 km', () => {
    expect(isApproximate(5001)).toBe(true);
    expect(isApproximate(48_000)).toBe(true);
  });
});

describe('formatAccuracy', () => {
  it('shows one decimal below 10 km and whole kilometres above', () => {
    expect(text(formatAccuracy(5800))).toBe('±5,8 km');
    expect(text(formatAccuracy(6000))).toBe('±6 km');
    expect(text(formatAccuracy(12_400))).toBe('±12 km');
  });
});
