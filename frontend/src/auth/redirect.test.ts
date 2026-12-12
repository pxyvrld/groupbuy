import { describe, expect, it } from 'vitest';

import { loginState, returnPath, sessionExpired, withoutReason } from './redirect';

describe('loginState', () => {
  it('says the session expired when the page had a token and the API rejected it', () => {
    const state = loginState('/dashboard', true, true);
    expect(state).toEqual({ from: '/dashboard', reason: 'expired' });
    expect(sessionExpired(state)).toBe(true);
  });

  it('says nothing to a guest who opened a protected page without a token', () => {
    // Also when an old token was rejected earlier, on a public page of this tab.
    expect(sessionExpired(loginState('/dashboard', false, true))).toBe(false);
    expect(sessionExpired(loginState('/dashboard', false, false))).toBe(false);
  });

  it('says nothing when the token went by logging out', () => {
    expect(sessionExpired(loginState('/create', true, false))).toBe(false);
  });

  it('keeps the return path', () => {
    expect(returnPath(loginState('/dashboard?tab=organizing', true, true))).toBe('/dashboard?tab=organizing');
  });
});

describe('sessionExpired', () => {
  it('is false on a plain visit to the login page', () => {
    expect(sessionExpired(null)).toBe(false);
    expect(sessionExpired(undefined)).toBe(false);
    expect(sessionExpired({ from: '/dashboard' })).toBe(false);
  });
});

describe('withoutReason', () => {
  it('drops the reason and keeps the return path, so a reload shows no note', () => {
    const after = withoutReason({ from: '/create', reason: 'expired' });
    expect(after).toEqual({ from: '/create' });
    expect(sessionExpired(after)).toBe(false);
    expect(returnPath(after)).toBe('/create');
  });

  it('accepts a missing state', () => {
    expect(withoutReason(null)).toBeNull();
    expect(withoutReason(undefined)).toBeNull();
  });
});
