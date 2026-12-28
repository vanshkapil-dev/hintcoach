import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { createApi, login } from '@/lib/api';

import { PROBLEM, QUOTA } from './helpers';

const answer = (status: number, body: string) =>
  vi.mocked(fetch).mockResolvedValue(new Response(body, { status }));

beforeEach(() => vi.stubGlobal('fetch', vi.fn()));
afterEach(() => vi.unstubAllGlobals());

it('sends the token and the hint request in the shape the backend expects', async () => {
  answer(200, JSON.stringify({ level: 1, content: 'Look closer.', pattern: null, quota: QUOTA }));
  await createApi('my-token', vi.fn()).requestHint(PROBLEM, 1);

  const [url, init] = vi.mocked(fetch).mock.calls[0]!;
  expect(url).toBe('http://localhost:8080/api/hints');
  expect(init).toMatchObject({ method: 'POST', headers: { Authorization: 'Bearer my-token' } });
  expect(JSON.parse(init!.body as string)).toEqual({ problem: PROBLEM, level: 1 });
});

it('turns backend errors into ApiError', async () => {
  answer(429, JSON.stringify({ error: 'DAILY_LIMIT_REACHED', message: 'No hints left.' }));
  await expect(createApi('t', vi.fn()).requestHint(PROBLEM, 1))
    .rejects.toMatchObject({ code: 'DAILY_LIMIT_REACHED', message: 'No hints left.' });
});

it('ends the session when the token is refused', async () => {
  answer(401, JSON.stringify({ error: 'UNAUTHORIZED', message: 'Please sign in.' }));
  const onSessionExpired = vi.fn();
  await expect(createApi('old', onSessionExpired).getUsage()).rejects.toMatchObject({ code: 'UNAUTHORIZED' });
  expect(onSessionExpired).toHaveBeenCalledOnce();
});

it('deletes the account and accepts an answer without a body', async () => {
  vi.mocked(fetch).mockResolvedValue(new Response(null, { status: 204 }));
  await expect(createApi('my-token', vi.fn()).deleteAccount()).resolves.toBeUndefined();
  const [url, init] = vi.mocked(fetch).mock.calls[0]!;
  expect(url).toBe('http://localhost:8080/api/auth/me');
  expect(init).toMatchObject({ method: 'DELETE', headers: { Authorization: 'Bearer my-token' } });
});

it('explains a missing connection and an unreadable answer', async () => {
  vi.mocked(fetch).mockRejectedValue(new TypeError('Failed to fetch'));
  await expect(login('a@b.co', 'x')).rejects.toMatchObject({ code: 'NETWORK' });
  answer(502, '<html>Bad gateway</html>');
  await expect(login('a@b.co', 'x')).rejects.toMatchObject({ code: 'UNKNOWN' });
});
