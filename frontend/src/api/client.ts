import { clearToken, getToken } from './token';

/** Base path of the backend; Vite proxies it to :8080 in development, nginx in production. */
export const API_BASE = '/api';

export interface FieldError {
  field: string | null;
  message: string;
}

/** Error codes produced by the client itself, not by the API. */
export type ClientErrorCode = 'NETWORK_ERROR' | 'UNKNOWN_ERROR';

/** An API error in the Problem Details format (RFC 9457) with the `code` field of docs/api.md. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly title: string;
  readonly detail: string | null;
  readonly errors: FieldError[];

  constructor(init: { status: number; code: string; title?: string; detail?: string | null; errors?: FieldError[] }) {
    super(init.detail ?? init.title ?? init.code);
    this.name = 'ApiError';
    this.status = init.status;
    this.code = init.code;
    this.title = init.title ?? '';
    this.detail = init.detail ?? null;
    this.errors = init.errors ?? [];
  }
}

export type QueryValue = string | number | boolean | null | undefined;

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE';
  query?: Record<string, QueryValue>;
  body?: unknown;
  signal?: AbortSignal;
}

/** Code for a response that is not Problem Details (e.g. a proxy error page). */
function codeForStatus(status: number): string {
  if (status === 400) return 'VALIDATION_ERROR';
  if (status === 401) return 'UNAUTHORIZED';
  if (status === 403) return 'FORBIDDEN';
  if (status === 404) return 'NOT_FOUND';
  if (status === 405 || status === 406 || status === 415) return 'UNSUPPORTED_REQUEST';
  if (status === 409) return 'CONFLICT';
  // The only endpoint with a large body or a rate limit is the photo upload (D39); a proxy may
  // answer these with its own page instead of Problem Details.
  if (status === 413) return 'IMAGE_TOO_LARGE';
  if (status === 429) return 'IMAGE_UPLOAD_LIMIT';
  if (status >= 500) return 'INTERNAL_ERROR';
  return 'UNKNOWN_ERROR';
}

async function toApiError(response: Response): Promise<ApiError> {
  let body: unknown = null;
  try {
    body = await response.json();
  } catch {
    // Not JSON: fall back to the status code.
  }
  return apiErrorFrom(response.status, response.statusText, body);
}

/**
 * The error of a failed response from its status and parsed body (Problem Details, or anything
 * else); shared by `fetch` and the upload's `XMLHttpRequest`.
 */
export function apiErrorFrom(status: number, statusText: string, body: unknown): ApiError {
  const problem = body && typeof body === 'object' ? (body as Record<string, unknown>) : null;
  const errors = Array.isArray(problem?.errors)
    ? (problem.errors as unknown[]).flatMap((item) => {
        if (item && typeof item === 'object' && typeof (item as FieldError).message === 'string') {
          const field = (item as FieldError).field;
          return [{ field: typeof field === 'string' ? field : null, message: (item as FieldError).message }];
        }
        return [];
      })
    : [];
  return new ApiError({
    status,
    code: typeof problem?.code === 'string' ? problem.code : codeForStatus(status),
    title: typeof problem?.title === 'string' ? problem.title : statusText,
    detail: typeof problem?.detail === 'string' ? problem.detail : null,
    errors,
  });
}

export function buildUrl(path: string, query?: Record<string, QueryValue>): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== null && value !== undefined && value !== '') {
      params.append(key, String(value));
    }
  }
  const search = params.toString();
  return `${API_BASE}${path}${search ? `?${search}` : ''}`;
}

/**
 * Calls the API and returns the parsed JSON (or `undefined` for 204).
 *
 * Sends the stored JWT, except to `/auth/**`, which ignores it (D30). A 401 with `INVALID_TOKEN`
 * (expired or broken token, also on public endpoints, D25) removes the token and repeats the
 * request once as a guest: a public page keeps working, and a protected one then gets
 * `UNAUTHORIZED`; its route guard sends the user to the login page, which says the session expired.
 */
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const sendToken = !path.startsWith('/auth/');
  const token = sendToken ? getToken() : null;
  const response = await send(path, options, token);

  if (response.status === 401 && token) {
    const error = await toApiError(response);
    if (error.code === 'INVALID_TOKEN') {
      clearToken('expired');
      return parse<T>(await send(path, options, null));
    }
    throw error;
  }
  return parse<T>(response);
}

async function send(path: string, options: RequestOptions, token: string | null): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json, application/problem+json' };
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  try {
    return await fetch(buildUrl(path, options.query), {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal,
    });
  } catch (cause) {
    if (cause instanceof DOMException && cause.name === 'AbortError') {
      throw cause;
    }
    throw new ApiError({ status: 0, code: 'NETWORK_ERROR' });
  }
}

async function parse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
