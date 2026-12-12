import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ApiError, apiFetch, buildUrl } from './client';
import { clearToken, tokenExpired } from './token';

class MemoryStorage {
  private items = new Map<string, string>();
  getItem(key: string) {
    return this.items.get(key) ?? null;
  }
  setItem(key: string, value: string) {
    this.items.set(key, value);
  }
  removeItem(key: string) {
    this.items.delete(key);
  }
}

const TOKEN_KEY = 'groupbuy.token';

function problem(status: number, code: string, extra: object = {}) {
  return new Response(JSON.stringify({ title: 'Error', status, detail: 'English detail', code, ...extra }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  });
}

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

let storage: MemoryStorage;
let fetchMock: ReturnType<typeof vi.fn>;
let authEvents: number;

beforeEach(() => {
  storage = new MemoryStorage();
  fetchMock = vi.fn();
  authEvents = 0;
  vi.stubGlobal('localStorage', storage);
  vi.stubGlobal('fetch', fetchMock);
  vi.stubGlobal('window', { dispatchEvent: () => (authEvents += 1) });
});

afterEach(() => {
  vi.unstubAllGlobals();
});

const authHeader = (call: number) => (fetchMock.mock.calls[call]![1] as RequestInit).headers as Record<string, string>;

describe('buildUrl', () => {
  it('adds the /api base and skips empty parameters', () => {
    expect(buildUrl('/campaigns/nearby', { lat: 50.06, lng: 19.94, radiusKm: 5, q: '', category: null, sort: undefined, page: 0 })).toBe(
      '/api/campaigns/nearby?lat=50.06&lng=19.94&radiusKm=5&page=0',
    );
  });

  it('encodes the phrase', () => {
    expect(buildUrl('/campaigns/nearby', { q: 'miód & kawa' })).toBe('/api/campaigns/nearby?q=mi%C3%B3d+%26+kawa');
  });
});

describe('apiFetch', () => {
  it('returns JSON and sends the stored token', async () => {
    storage.setItem(TOKEN_KEY, 'abc');
    fetchMock.mockResolvedValueOnce(json({ id: '1' }));

    await expect(apiFetch('/me')).resolves.toEqual({ id: '1' });
    expect(fetchMock.mock.calls[0]![0]).toBe('/api/me');
    expect(authHeader(0).Authorization).toBe('Bearer abc');
  });

  it('does not send the token to /auth endpoints (D30)', async () => {
    storage.setItem(TOKEN_KEY, 'old');
    fetchMock.mockResolvedValueOnce(json({ token: 'new', expiresIn: 3600 }));

    await apiFetch('/auth/login', { method: 'POST', body: { email: 'a@b.pl', password: 'x' } });
    expect(authHeader(0).Authorization).toBeUndefined();
    expect(authHeader(0)['Content-Type']).toBe('application/json');
  });

  it('turns Problem Details into ApiError with code and field errors', async () => {
    fetchMock.mockResolvedValueOnce(
      problem(400, 'VALIDATION_ERROR', { errors: [{ field: 'radiusKm', message: 'musi być równe lub mniejsze od 50' }] }),
    );

    const error = await apiFetch('/campaigns/nearby').catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [{ field: 'radiusKm', message: 'musi być równe lub mniejsze od 50' }],
    });
  });

  it('uses the status when the error body is not Problem Details', async () => {
    fetchMock.mockResolvedValueOnce(new Response('<html>Bad Gateway</html>', { status: 502 }));

    await expect(apiFetch('/campaigns/nearby')).rejects.toMatchObject({ status: 502, code: 'INTERNAL_ERROR' });
  });

  it('on INVALID_TOKEN removes the token and repeats the request as a guest', async () => {
    storage.setItem(TOKEN_KEY, 'expired');
    fetchMock.mockResolvedValueOnce(problem(401, 'INVALID_TOKEN')).mockResolvedValueOnce(json({ content: [] }));

    await expect(apiFetch('/campaigns/nearby')).resolves.toEqual({ content: [] });
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(authHeader(0).Authorization).toBe('Bearer expired');
    expect(authHeader(1).Authorization).toBeUndefined();
    expect(storage.getItem(TOKEN_KEY)).toBeNull();
    expect(authEvents).toBe(1);
  });

  it('marks the token as expired only when the API rejected a token it was sent', async () => {
    storage.setItem(TOKEN_KEY, 'expired');
    fetchMock.mockResolvedValueOnce(problem(401, 'INVALID_TOKEN')).mockResolvedValueOnce(json({}));

    await apiFetch('/me');
    expect(tokenExpired()).toBe(true);
  });

  it('does not mark a guest request as an expired session', async () => {
    clearToken();
    fetchMock.mockResolvedValueOnce(problem(401, 'UNAUTHORIZED'));

    await expect(apiFetch('/me')).rejects.toMatchObject({ code: 'UNAUTHORIZED' });
    expect(tokenExpired()).toBe(false);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('repeats the request only once', async () => {
    storage.setItem(TOKEN_KEY, 'expired');
    fetchMock.mockResolvedValueOnce(problem(401, 'INVALID_TOKEN')).mockResolvedValueOnce(problem(401, 'UNAUTHORIZED'));

    await expect(apiFetch('/me')).rejects.toMatchObject({ code: 'UNAUTHORIZED' });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('keeps the token on other 401 errors', async () => {
    storage.setItem(TOKEN_KEY, 'valid');
    fetchMock.mockResolvedValueOnce(problem(401, 'UNAUTHORIZED'));

    await expect(apiFetch('/me')).rejects.toMatchObject({ code: 'UNAUTHORIZED' });
    expect(storage.getItem(TOKEN_KEY)).toBe('valid');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('reports a network failure as NETWORK_ERROR', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'));

    await expect(apiFetch('/campaigns/nearby')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' });
  });

  it('returns undefined for 204', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await expect(apiFetch('/campaigns/1/participations/me', { method: 'DELETE' })).resolves.toBeUndefined();
  });
});
