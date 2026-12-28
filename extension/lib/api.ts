// The only file that calls the HintCoach backend.
import { API_URL } from './config';
import type {
  CodeCheckResult, HintResult, Language, OpenedProblem, Problem, Progress, Quota, Session,
} from './types';

/** Longer than the backend's worst case: one AI call, one retry, and a free server waking up. */
const TIMEOUT_MS = 90_000;

export class ApiError extends Error {
  /** `code` is an ErrorCode from the backend, or NETWORK when no answer arrived. */
  constructor(readonly code: string, message: string) {
    super(message);
  }
}

async function request<T>(path: string, options: { token?: string; body?: unknown; method?: 'DELETE' } = {}): Promise<T> {
  const headers: Record<string, string> = {};
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  if (options.token) headers.Authorization = `Bearer ${options.token}`;

  let response: Response;
  try {
    response = await fetch(API_URL + path, {
      method: options.method ?? (options.body === undefined ? 'GET' : 'POST'),
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
  } catch {
    throw new ApiError('NETWORK', 'Cannot reach the HintCoach server. Check your connection and try again.');
  }

  if (response.status === 204) return undefined as T; // success without a body

  // A proxy in front of the backend may answer with HTML, so do not trust the body to be JSON.
  const body = await response.json().catch(() => null);
  if (!response.ok || body === null) {
    throw new ApiError(body?.error ?? 'UNKNOWN', body?.message ?? 'The server had a problem. Please try again.');
  }
  return body as T;
}

// Login and register send no token: an old, expired token would make the server refuse the request.
export const register = (email: string, password: string) =>
  request<Session>('/api/auth/register', { body: { email, password } });

export const login = (email: string, password: string) =>
  request<Session>('/api/auth/login', { body: { email, password } });

export type Api = ReturnType<typeof createApi>;

/** All calls that need a signed-in user. `onSessionExpired` runs when the server refuses the token. */
export function createApi(token: string, onSessionExpired: () => void) {
  const send = async <T>(path: string, body?: unknown, method?: 'DELETE'): Promise<T> => {
    try {
      return await request<T>(path, { token, body, method });
    } catch (error) {
      if (error instanceof ApiError && error.code === 'UNAUTHORIZED') onSessionExpired();
      throw error;
    }
  };

  return {
    openProblem: (problem: Problem) => send<OpenedProblem>('/api/problems', problem),
    requestHint: (problem: Problem, level: number) => send<HintResult>('/api/hints', { problem, level }),
    checkCode: (problem: Problem, language: Language, code: string) =>
      send<CodeCheckResult>('/api/code-checks', { problem, language, code }),
    getProgress: () => send<Progress>('/api/progress'),
    getUsage: () => send<Quota>('/api/usage'),
    deleteAccount: () => send<void>('/api/auth/me', undefined, 'DELETE'),
  };
}
