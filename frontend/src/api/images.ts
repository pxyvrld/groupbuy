import { API_BASE, ApiError, apiErrorFrom } from './client';
import { clearToken, getToken } from './token';
import type { CampaignImage } from './types';

export interface UploadOptions {
  /** Part of the file sent so far, 0–1; only when the browser knows the total. */
  onProgress?: (fraction: number) => void;
  signal?: AbortSignal;
}

/** The part of `XMLHttpRequest` used here; tests pass a fake. */
export type UploadRequest = Pick<
  XMLHttpRequest,
  'open' | 'setRequestHeader' | 'send' | 'abort' | 'status' | 'statusText' | 'responseText' | 'upload'
> & {
  onload: ((this: unknown) => void) | null;
  onerror: ((this: unknown) => void) | null;
  onabort: ((this: unknown) => void) | null;
};

/**
 * Sends a photo to `POST /api/images` (D39) and resolves with its id and the paths of both
 * versions. Uses `XMLHttpRequest`, because `fetch` reports no upload progress. Errors are
 * `ApiError`s as from `apiFetch`; an expired token is removed (D30), and the caller's route guard
 * then asks for a new login. Cancelling through `signal` rejects with an `AbortError`.
 */
export function uploadImage(
  file: Blob,
  { onProgress, signal }: UploadOptions = {},
  createRequest: () => UploadRequest = () => new XMLHttpRequest() as unknown as UploadRequest,
): Promise<CampaignImage> {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) {
      reject(new DOMException('Upload cancelled', 'AbortError'));
      return;
    }
    const request = createRequest();
    const token = getToken();
    request.open('POST', `${API_BASE}/images`);
    request.setRequestHeader('Accept', 'application/json, application/problem+json');
    if (token) {
      request.setRequestHeader('Authorization', `Bearer ${token}`);
    }
    request.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) {
        onProgress?.(Math.min(1, event.loaded / event.total));
      }
    };
    request.onload = () => {
      const body = parseJson(request.responseText);
      if (request.status >= 200 && request.status < 300 && body) {
        resolve(body as CampaignImage);
        return;
      }
      const error = apiErrorFrom(request.status, request.statusText, body);
      if (token && error.code === 'INVALID_TOKEN') {
        clearToken('expired');
      }
      reject(error);
    };
    request.onerror = () => reject(new ApiError({ status: 0, code: 'NETWORK_ERROR' }));
    request.onabort = () => reject(new DOMException('Upload cancelled', 'AbortError'));
    signal?.addEventListener('abort', () => request.abort(), { once: true });

    const form = new FormData();
    form.append('file', file);
    request.send(form);
  });
}

function parseJson(text: string): unknown {
  try {
    return text ? (JSON.parse(text) as unknown) : null;
  } catch {
    return null;
  }
}
