import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { clearToken, getToken, setToken, tokenExpired } from './token';

beforeEach(() => {
  const items = new Map<string, string>();
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => items.get(key) ?? null,
    setItem: (key: string, value: string) => items.set(key, value),
    removeItem: (key: string) => items.delete(key),
  });
  vi.stubGlobal('window', { dispatchEvent: () => true });
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('tokenExpired', () => {
  it('is set when the API rejected the token', () => {
    setToken('jwt');
    clearToken('expired');
    expect(getToken()).toBeNull();
    expect(tokenExpired()).toBe(true);
  });

  it('is not set by logging out', () => {
    setToken('jwt');
    clearToken();
    expect(tokenExpired()).toBe(false);
  });

  it('is forgotten after logging in again', () => {
    clearToken('expired');
    setToken('new jwt');
    expect(tokenExpired()).toBe(false);
  });

  it('is forgotten by a later logout', () => {
    clearToken('expired');
    clearToken();
    expect(tokenExpired()).toBe(false);
  });
});
