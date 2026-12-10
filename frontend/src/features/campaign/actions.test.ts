import { describe, expect, it } from 'vitest';

import { deadlinePassed, pickAction } from './actions';

const NOW = new Date('2026-12-10T12:00:00Z');

const open = {
  status: 'OPEN' as const,
  deadline: '2026-12-17T19:00:00Z',
  participantCount: 4,
  maxParticipants: 30,
  myParticipationStatus: null,
  isOrganizer: false,
  isEditable: false,
};

const user = { loggedIn: true, now: NOW };
const guest = { loggedIn: false, now: NOW };

describe('pickAction', () => {
  it('offers joining to a logged-in user without a participation', () => {
    expect(pickAction(open, user)).toEqual({ kind: 'join', requiresLogin: false });
    expect(pickAction({ ...open, status: 'THRESHOLD_REACHED' }, user)).toEqual({ kind: 'join', requiresLogin: false });
  });

  it('sends a guest to log in before joining', () => {
    expect(pickAction(open, guest)).toEqual({ kind: 'join', requiresLogin: true });
  });

  it('offers joining again after resigning (D06)', () => {
    expect(pickAction({ ...open, myParticipationStatus: 'CANCELLED' }, user)).toEqual({
      kind: 'join',
      requiresLogin: false,
    });
  });

  it('shows the active participation with resigning', () => {
    expect(pickAction({ ...open, myParticipationStatus: 'ACTIVE' }, user)).toEqual({ kind: 'participating' });
  });

  it('says the campaign is full when every place is taken', () => {
    expect(pickAction({ ...open, participantCount: 30 }, user)).toEqual({ kind: 'full' });
    expect(pickAction({ ...open, participantCount: 30 }, guest)).toEqual({ kind: 'full' });
  });

  it('keeps resigning for a participant of a full campaign', () => {
    expect(pickAction({ ...open, participantCount: 30, myParticipationStatus: 'ACTIVE' }, user)).toEqual({
      kind: 'participating',
    });
  });

  it('ends joining and resigning at the deadline, before the scheduler closes the campaign (D18)', () => {
    const atDeadline = { loggedIn: true, now: new Date(open.deadline) };
    expect(pickAction(open, atDeadline)).toEqual({ kind: 'ended', completed: false, participation: null });
    expect(pickAction({ ...open, myParticipationStatus: 'ACTIVE' }, atDeadline)).toEqual({
      kind: 'ended',
      completed: false,
      participation: 'ACTIVE',
    });
  });

  it('says the collection is over for CLOSED and COMPLETED, with the caller participation', () => {
    expect(pickAction({ ...open, status: 'CLOSED', myParticipationStatus: 'ACTIVE' }, user)).toEqual({
      kind: 'ended',
      completed: false,
      participation: 'ACTIVE',
    });
    expect(pickAction({ ...open, status: 'COMPLETED', myParticipationStatus: 'PICKED_UP' }, user)).toEqual({
      kind: 'ended',
      completed: true,
      participation: 'PICKED_UP',
    });
    expect(pickAction({ ...open, status: 'CLOSED' }, guest)).toEqual({
      kind: 'ended',
      completed: false,
      participation: null,
    });
  });

  it('says the campaign is cancelled even to an active participant (D32)', () => {
    expect(pickAction({ ...open, status: 'CANCELLED', myParticipationStatus: 'ACTIVE' }, user)).toEqual({
      kind: 'cancelled',
      participation: 'ACTIVE',
    });
    expect(pickAction({ ...open, status: 'CANCELLED' }, guest)).toEqual({ kind: 'cancelled', participation: null });
  });

  describe('organizer', () => {
    const own = { ...open, isOrganizer: true };

    it('may edit and cancel an open campaign without participants', () => {
      expect(pickAction({ ...own, participantCount: 0, isEditable: true }, user)).toEqual({
        kind: 'organizer',
        canEdit: true,
        canCancel: true,
        canComplete: false,
        ended: false,
      });
    });

    it('may only cancel once someone joined', () => {
      expect(pickAction({ ...own, status: 'THRESHOLD_REACHED' }, user)).toEqual({
        kind: 'organizer',
        canEdit: false,
        canCancel: true,
        canComplete: false,
        ended: false,
      });
    });

    it('may complete or cancel a closed campaign (D17)', () => {
      expect(pickAction({ ...own, status: 'CLOSED' }, user)).toEqual({
        kind: 'organizer',
        canEdit: false,
        canCancel: true,
        canComplete: true,
        ended: true,
      });
    });

    it('has nothing to do with a completed campaign', () => {
      expect(pickAction({ ...own, status: 'COMPLETED' }, user)).toEqual({
        kind: 'organizer',
        canEdit: false,
        canCancel: false,
        canComplete: false,
        ended: true,
      });
    });

    it('sees the cancelled message like everybody else', () => {
      expect(pickAction({ ...own, status: 'CANCELLED' }, user)).toEqual({ kind: 'cancelled', participation: null });
    });

    it('is never offered joining, even of a campaign with free places', () => {
      expect(pickAction(own, user).kind).toBe('organizer');
    });
  });
});

describe('deadlinePassed', () => {
  it('is true from the deadline on', () => {
    expect(deadlinePassed('2026-12-10T12:00:00Z', NOW)).toBe(true);
    expect(deadlinePassed('2026-12-10T12:00:01Z', NOW)).toBe(false);
  });
});
