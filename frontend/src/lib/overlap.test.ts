import { describe, expect, it } from 'vitest';

import { groupOverlapping } from './overlap';

const box = { width: 72, height: 34 };
const at = (p: { x: number; y: number }) => p;

describe('groupOverlapping', () => {
  it('keeps labels that do not touch apart', () => {
    const a = { x: 0, y: 0 };
    const b = { x: 80, y: 0 };
    const c = { x: 0, y: 40 };
    expect(groupOverlapping([a, b, c], at, box)).toEqual([[a], [b], [c]]);
  });

  it('groups labels that would cover each other', () => {
    const a = { x: 0, y: 0 };
    const b = { x: 50, y: 10 };
    const c = { x: -30, y: -20 };
    const d = { x: 300, y: 300 };
    expect(groupOverlapping([a, b, c, d], at, box)).toEqual([[a, b, c], [d]]);
  });

  it('needs overlap on both axes', () => {
    const a = { x: 0, y: 0 };
    const b = { x: 10, y: 34 };
    expect(groupOverlapping([a, b], at, box)).toEqual([[a], [b]]);
  });

  it('returns nothing for no items', () => {
    expect(groupOverlapping([], at, box)).toEqual([]);
  });
});
