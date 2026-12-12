import { describe, expect, it, vi } from 'vitest';

import { canInvite, inviteText, quotedTitle, shareInvite, type InviteData } from './invite';

const plain = (text: string) => text.replace(/\s/gu, ' ');

const coffee = {
  title: 'Kawa speciality z palarni w Podgórzu, 1 kg',
  participantCount: 7,
  minParticipants: 6,
  currentUnitPrice: 115,
  nextTier: { minParticipants: 12, unitPrice: 99, participantsNeeded: 5 },
};

describe('quotedTitle', () => {
  it('keeps a short title whole', () => {
    expect(quotedTitle('Miód lipowy')).toBe('„Miód lipowy”');
  });

  it('cuts a long title at a word, without a trailing comma', () => {
    expect(quotedTitle(coffee.title)).toBe('„Kawa speciality z palarni w Podgórzu…”');
  });
});

describe('inviteText', () => {
  it('names the people missing to the next price', () => {
    expect(plain(inviteText(coffee))).toBe(
      'Brakuje 5 osób do ceny 99 zł za „Kawa speciality z palarni w Podgórzu…”, dołączysz?',
    );
    expect(plain(inviteText({ ...coffee, nextTier: { ...coffee.nextTier, participantsNeeded: 1 } }))).toMatch(
      /^Brakuje 1 osoby do ceny/u,
    );
  });

  it('asks for the minimum first when it comes before the next tier', () => {
    const honey = {
      title: 'Miód lipowy',
      participantCount: 3,
      minParticipants: 5,
      currentUnitPrice: 40,
      nextTier: { minParticipants: 10, unitPrice: 35, participantsNeeded: 7 },
    };
    expect(inviteText(honey)).toBe('Brakuje 2 osób, żeby zakup „Miód lipowy” doszedł do skutku. Dołączysz?');
    // The minimum and the first tier at the same count: the price says more.
    expect(plain(inviteText({ ...honey, minParticipants: 10, nextTier: { ...honey.nextTier } }))).toMatch(
      /^Brakuje 7 osób do ceny 35 zł/u,
    );
  });

  it('tells the lowest price when every tier is reached', () => {
    expect(plain(inviteText({ ...coffee, currentUnitPrice: 99, nextTier: null }))).toBe(
      'Kupujemy razem „Kawa speciality z palarni w Podgórzu…” po 99 zł. Dołączysz?',
    );
  });
});

describe('canInvite', () => {
  const now = new Date('2026-12-10T12:00:00Z');
  const open = { status: 'OPEN' as const, deadline: '2026-12-11T12:00:00Z', participantCount: 7, maxParticipants: 20 };

  it('while the campaign takes people', () => {
    expect(canInvite(open, now)).toBe(true);
    expect(canInvite({ ...open, participantCount: 20 }, now)).toBe(false);
    expect(canInvite({ ...open, status: 'CLOSED' }, now)).toBe(false);
    expect(canInvite({ ...open, deadline: '2026-12-10T12:00:00Z' }, now)).toBe(false);
  });
});

describe('shareInvite', () => {
  const data: InviteData = { title: 'Kawa', text: 'Brakuje 5 osób, dołączysz?', url: 'https://groupbuy.example/campaign/1' };

  it('uses the system share sheet when there is one', async () => {
    const share = vi.fn(() => Promise.resolve());
    expect(await shareInvite(data, { share })).toBe('shared');
    expect(share).toHaveBeenCalledWith(data);
  });

  it('treats closing the sheet as cancelling, not as an error', async () => {
    const share = vi.fn(() => Promise.reject(new DOMException('closed', 'AbortError')));
    const writeText = vi.fn(() => Promise.resolve());
    expect(await shareInvite(data, { share, clipboard: { writeText } })).toBe('cancelled');
    expect(writeText).not.toHaveBeenCalled();
  });

  it('copies the text and the link without sharing', async () => {
    const writeText = vi.fn(() => Promise.resolve());
    expect(await shareInvite(data, { clipboard: { writeText } })).toBe('copied');
    expect(writeText).toHaveBeenCalledWith('Brakuje 5 osób, dołączysz? https://groupbuy.example/campaign/1');
  });

  it('copies when sharing fails or the data cannot be shared', async () => {
    const writeText = vi.fn(() => Promise.resolve());
    const failing = vi.fn(() => Promise.reject(new DOMException('denied', 'NotAllowedError')));
    expect(await shareInvite(data, { share: failing, clipboard: { writeText } })).toBe('copied');
    const share = vi.fn(() => Promise.resolve());
    expect(await shareInvite(data, { share, canShare: () => false, clipboard: { writeText } })).toBe('copied');
    expect(share).not.toHaveBeenCalled();
  });

  it('fails when the clipboard is not there or refuses', async () => {
    expect(await shareInvite(data, {})).toBe('failed');
    expect(await shareInvite(data, { clipboard: { writeText: () => Promise.reject(new Error('denied')) } })).toBe(
      'failed',
    );
  });
});
