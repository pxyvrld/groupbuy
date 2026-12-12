import { describe, expect, it } from 'vitest';

import { campaignBadge, peopleToNextGoal } from './badges';

const NOW = new Date('2026-12-10T12:00:00Z');
const HOUR = 3600_000;
const at = (ms: number) => new Date(NOW.getTime() + ms).toISOString();

// Collecting, nowhere near a goal, created long ago, deadline in a week: no badge.
const base = {
  status: 'OPEN' as const,
  deadline: at(7 * 24 * HOUR),
  createdAt: at(-5 * 24 * HOUR),
  participantCount: 10,
  minParticipants: 5,
  maxParticipants: 30,
  nextTier: { minParticipants: 20, unitPrice: 32, participantsNeeded: 10 },
};

describe('peopleToNextGoal', () => {
  it('counts to the minimum first, then to the next tier', () => {
    expect(peopleToNextGoal({ ...base, participantCount: 3 })).toBe(2);
    expect(peopleToNextGoal(base)).toBe(10);
    expect(peopleToNextGoal({ ...base, nextTier: null })).toBeNull();
  });
});

describe('campaignBadge', () => {
  it('gives no badge without a reason', () => {
    expect(campaignBadge(base, NOW)).toBeNull();
  });

  it.each([1, 2])('"Prawie próg" when %s people are missing to the next tier', (needed) => {
    expect(campaignBadge({ ...base, nextTier: { ...base.nextTier, participantsNeeded: needed } }, NOW)).toBe('almost');
  });

  it('"Prawie próg" when 1–2 people are missing to the minimum', () => {
    expect(campaignBadge({ ...base, participantCount: 4 }, NOW)).toBe('almost');
    expect(campaignBadge({ ...base, participantCount: 3 }, NOW)).toBe('almost');
    expect(campaignBadge({ ...base, participantCount: 2 }, NOW)).toBeNull();
  });

  it('no "Prawie próg" at three people or after the last tier', () => {
    expect(campaignBadge({ ...base, nextTier: { ...base.nextTier, participantsNeeded: 3 } }, NOW)).toBeNull();
    expect(campaignBadge({ ...base, nextTier: null }, NOW)).toBeNull();
  });

  it('"Ostatnia doba" below 24 hours to the deadline', () => {
    expect(campaignBadge({ ...base, deadline: at(23 * HOUR) }, NOW)).toBe('lastDay');
    expect(campaignBadge({ ...base, deadline: at(24 * HOUR) }, NOW)).toBeNull();
  });

  it('"Nowa" below 24 hours since creation', () => {
    expect(campaignBadge({ ...base, createdAt: at(-23 * HOUR) }, NOW)).toBe('new');
    expect(campaignBadge({ ...base, createdAt: at(-24 * HOUR) }, NOW)).toBeNull();
    expect(campaignBadge({ ...base, createdAt: at(5000) }, NOW)).toBe('new');
  });

  it('shows one badge: almost before the last day before new', () => {
    const all = {
      ...base,
      deadline: at(2 * HOUR),
      createdAt: at(-HOUR),
      nextTier: { ...base.nextTier, participantsNeeded: 1 },
    };
    expect(campaignBadge(all, NOW)).toBe('almost');
    expect(campaignBadge({ ...all, nextTier: null }, NOW)).toBe('lastDay');
    expect(campaignBadge({ ...all, nextTier: null, deadline: base.deadline }, NOW)).toBe('new');
  });

  it('gives no badge when the campaign no longer takes people', () => {
    const almost = { ...base, createdAt: at(-HOUR), nextTier: { ...base.nextTier, participantsNeeded: 1 } };
    expect(campaignBadge({ ...almost, status: 'CLOSED' }, NOW)).toBeNull();
    expect(campaignBadge({ ...almost, status: 'CANCELLED' }, NOW)).toBeNull();
    expect(campaignBadge({ ...almost, deadline: at(0) }, NOW)).toBeNull();
    expect(campaignBadge({ ...almost, participantCount: 30 }, NOW)).toBeNull();
    expect(campaignBadge({ ...almost, status: 'THRESHOLD_REACHED' }, NOW)).toBe('almost');
  });
});
