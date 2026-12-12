import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ApiError } from './client';
import { uploadImage, type UploadRequest } from './images';
import { tokenExpired } from './token';

/** A scripted XMLHttpRequest: the test decides when it ends and with what. */
class FakeRequest {
  method = '';
  url = '';
  headers: Record<string, string> = {};
  body: unknown = null;
  status = 0;
  statusText = '';
  responseText = '';
  aborted = false;
  upload: { onprogress: ((event: { lengthComputable: boolean; loaded: number; total: number }) => void) | null } = {
    onprogress: null,
  };
  onload: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onabort: (() => void) | null = null;

  open(method: string, url: string) {
    this.method = method;
    this.url = url;
  }
  setRequestHeader(name: string, value: string) {
    this.headers[name] = value;
  }
  send(body: unknown) {
    this.body = body;
  }
  abort() {
    this.aborted = true;
    this.onabort?.();
  }
  respond(status: number, body: unknown) {
    this.status = status;
    this.responseText = typeof body === 'string' ? body : JSON.stringify(body);
    this.onload?.();
  }
}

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

let request: FakeRequest;
let storage: MemoryStorage;
const create = () => request as unknown as UploadRequest;
const photo = () => new File([new Uint8Array([0xff, 0xd8, 0xff, 0xe0])], 'miod.jpg', { type: 'image/jpeg' });
const IMAGE = { imageId: 'abc', url: '/api/images/abc', thumbnailUrl: '/api/images/abc/thumb' };

beforeEach(() => {
  request = new FakeRequest();
  storage = new MemoryStorage();
  vi.stubGlobal('localStorage', storage);
  vi.stubGlobal('window', new EventTarget());
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('uploadImage', () => {
  it('sends the file as multipart with the token and resolves with the photo', async () => {
    storage.setItem('groupbuy.token', 'jwt');
    const result = uploadImage(photo(), {}, create);

    expect(request.method).toBe('POST');
    expect(request.url).toBe('/api/images');
    expect(request.headers.Authorization).toBe('Bearer jwt');
    expect(request.body).toBeInstanceOf(FormData);
    expect((request.body as FormData).get('file')).toBeInstanceOf(File);
    request.respond(201, IMAGE);

    await expect(result).resolves.toEqual(IMAGE);
  });

  it('reports the progress of sending', async () => {
    const progress: number[] = [];
    const result = uploadImage(photo(), { onProgress: (p) => progress.push(p) }, create);

    request.upload.onprogress?.({ lengthComputable: true, loaded: 25, total: 100 });
    request.upload.onprogress?.({ lengthComputable: false, loaded: 50, total: 0 });
    request.upload.onprogress?.({ lengthComputable: true, loaded: 100, total: 100 });
    request.respond(201, IMAGE);
    await result;

    expect(progress).toEqual([0.25, 1]);
  });

  it('rejects with the code of a Problem Details answer', async () => {
    const result = uploadImage(photo(), {}, create);
    request.respond(415, { status: 415, code: 'IMAGE_TYPE_NOT_SUPPORTED', detail: 'Plik nie jest zdjęciem.' });

    await expect(result).rejects.toMatchObject({ status: 415, code: 'IMAGE_TYPE_NOT_SUPPORTED' });
  });

  it('understands a proxy page for a too large body', async () => {
    const result = uploadImage(photo(), {}, create);
    request.respond(413, '<html>413 Request Entity Too Large</html>');

    await expect(result).rejects.toMatchObject({ status: 413, code: 'IMAGE_TOO_LARGE' });
  });

  it('removes an expired token', async () => {
    storage.setItem('groupbuy.token', 'old');
    const result = uploadImage(photo(), {}, create);
    request.respond(401, { status: 401, code: 'INVALID_TOKEN' });

    await expect(result).rejects.toBeInstanceOf(ApiError);
    expect(storage.getItem('groupbuy.token')).toBeNull();
    expect(tokenExpired()).toBe(true);
  });

  it('turns a failed connection into NETWORK_ERROR', async () => {
    const result = uploadImage(photo(), {}, create);
    request.onerror?.();

    await expect(result).rejects.toMatchObject({ code: 'NETWORK_ERROR' });
  });

  it('cancels through the signal', async () => {
    const controller = new AbortController();
    const result = uploadImage(photo(), { signal: controller.signal }, create);

    controller.abort();

    await expect(result).rejects.toMatchObject({ name: 'AbortError' });
    expect(request.aborted).toBe(true);
  });
});
