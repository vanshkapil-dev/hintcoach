import { act, cleanup, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { browser } from 'wxt/browser';
import { fakeBrowser } from 'wxt/testing/fake-browser';

import App from '@/entrypoints/sidepanel/App';
import { saveConsent } from '@/lib/consent';
import type { ProblemResult } from '@/lib/leetcode';
import { loadSession, saveSession } from '@/lib/session';
import * as tab from '@/lib/tab';
import type { Quota } from '@/lib/types';

import { PROBLEM, QUOTA } from './helpers';

// The panel runs for real. Only the network and the LeetCode tab are replaced.
vi.mock('@/lib/tab');

const URL_OF = (slug: string) => `https://leetcode.com/problems/${slug}/`;
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });

let quota: Quota;
let openedHints: { level: number; content: string }[];
let replies: Record<string, () => Response | Promise<Response>>;
const callsTo = (path: string) => vi.mocked(fetch).mock.calls.filter(([url]) => String(url).endsWith(path));

function show(url: string, result: ProblemResult = { ok: true, problem: PROBLEM }) {
  vi.mocked(tab.getActiveTabId).mockResolvedValue(7);
  vi.mocked(tab.readProblem).mockResolvedValue(result);
  vi.spyOn(browser.tabs, 'get').mockResolvedValue({ id: 7, url } as any);
}

async function signedIn() {
  await saveSession({ token: 'token', email: 'me@example.com', expiresAt: '2030-01-01T00:00:00Z' });
  render(<App />);
}

beforeEach(async () => {
  fakeBrowser.reset();
  await saveConsent();
  quota = { ...QUOTA };
  openedHints = [];
  replies = {
    '/api/usage': () => json(quota),
    '/api/problems': () => json({ ...PROBLEM, pattern: null, hints: openedHints }),
    '/api/hints': () => {
      const level = JSON.parse(callsTo('/api/hints').at(-1)![1]!.body as string).level;
      quota = { ...quota, hintsRemaining: quota.hintsRemaining - 1 };
      return json({ level, content: `Hint text ${level}`, pattern: level === 3 ? 'Hashing' : null, quota });
    },
  };
  vi.stubGlobal('fetch', vi.fn(async (url: string) => replies[new URL(url).pathname]!()));
  show(URL_OF('two-sum'));
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it('reads and sends nothing before the user agrees', async () => {
  fakeBrowser.reset();
  await signedIn();
  const agree = await screen.findByRole('button', { name: 'I agree' });
  expect(agree).toHaveProperty('disabled', true);
  expect(fetch).not.toHaveBeenCalled();
  expect(tab.readProblem).not.toHaveBeenCalled();

  await userEvent.click(screen.getByLabelText('I am 18 or older'));
  await userEvent.click(agree);
  expect(await screen.findByRole('heading', { name: 'Two Sum' })).toBeDefined();

  // The answer is remembered.
  cleanup();
  render(<App />);
  expect(await screen.findByRole('heading', { name: 'Two Sum' })).toBeDefined();
});

it('deletes the account only after a second click, then shows the login', async () => {
  replies['/api/progress'] = () => json({
    problemsAttempted: 0, hintsRequested: 0, codeChecks: 0, hintsByLevel: [], patterns: [], dailyActivity: [],
  });
  replies['/api/auth/me'] = () => json({ error: 'INTERNAL_ERROR', message: 'Something went wrong.' }, 500);
  await signedIn();
  const user = userEvent.setup();
  await user.click(await screen.findByRole('button', { name: 'Progress' }));
  await user.click(await screen.findByRole('button', { name: 'Delete account' }));
  expect(callsTo('/api/auth/me')).toHaveLength(0);

  await user.click(screen.getByRole('button', { name: 'Yes, delete it' }));
  expect((await screen.findByRole('alert')).textContent).toContain('Something went wrong.');

  replies['/api/auth/me'] = () => new Response(null, { status: 204 });
  await user.click(screen.getByRole('button', { name: 'Yes, delete it' }));
  expect(await screen.findByText('Your account and its data are deleted.')).toBeDefined();
  expect(callsTo('/api/auth/me').at(-1)![1]).toMatchObject({ method: 'DELETE' });
  expect(await loadSession()).toBeNull();
});

it('asks for a login first and shows the problem after it', async () => {
  replies['/api/auth/login'] = () =>
    json({ token: 'token', email: 'me@example.com', expiresAt: '2030-01-01T00:00:00Z' });
  render(<App />);
  await userEvent.type(await screen.findByLabelText('Email'), 'me@example.com');
  await userEvent.type(screen.getByLabelText('Password'), 'long-password');
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

  expect(await screen.findByRole('heading', { name: 'Two Sum' })).toBeDefined();
});

it('shows a wrong password as an error', async () => {
  replies['/api/auth/login'] = () => json({ error: 'INVALID_CREDENTIALS', message: 'Wrong email or password.' }, 401);
  render(<App />);
  await userEvent.type(await screen.findByLabelText('Email'), 'me@example.com');
  await userEvent.type(screen.getByLabelText('Password'), 'nope');
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

  expect((await screen.findByRole('alert')).textContent).toContain('Wrong email or password.');
});

it('opens the three hints one by one and counts the quota down', async () => {
  await signedIn();
  const user = userEvent.setup();

  await user.click(await screen.findByRole('button', { name: 'Get hint 1' }));
  expect(await screen.findByText('Hint text 1')).toBeDefined();
  expect(screen.queryByText('Hint text 2')).toBeNull();

  await user.click(screen.getByRole('button', { name: /^Hint 3/ }));
  expect(screen.getByText(/Open hint 2 first/)).toBeDefined();

  await user.click(screen.getByRole('button', { name: /^Hint 2/ }));
  await user.click(screen.getByRole('button', { name: 'Get hint 2' }));
  expect(await screen.findByText('Hint text 2')).toBeDefined();

  await user.click(screen.getByRole('button', { name: /^Hint 3/ }));
  await user.click(screen.getByRole('button', { name: 'Get hint 3' }));
  expect(await screen.findByText('Hashing')).toBeDefined();

  expect(screen.queryByRole('button', { name: /^Get hint/ })).toBeNull();
  const line = screen.getAllByText(/hints left today/).find((element) => !element.closest('[hidden]'));
  expect(line?.textContent).toContain('7 of 10');
});

// With 100 ms between the clicks, the answer to the first click is already there at the second one.
it.each([0, 100])('sends one request for a double click with %i ms in between', async (delay) => {
  await signedIn();
  await userEvent.setup({ delay }).dblClick(await screen.findByRole('button', { name: 'Get hint 1' }));
  await screen.findByText('Hint text 1');
  expect(callsTo('/api/hints')).toHaveLength(1);
});

it('shows hints that were opened earlier without asking for them again', async () => {
  openedHints = [{ level: 1, content: 'Old hint' }];
  await signedIn();
  await userEvent.click(await screen.findByRole('button', { name: 'Read my hints' }));
  expect(screen.getByText('Old hint')).toBeDefined();
  expect(callsTo('/api/hints')).toHaveLength(0);
});

it('blocks the button when the daily quota is used up', async () => {
  quota.hintsRemaining = 0;
  await signedIn();
  const button = await screen.findByRole('button', { name: 'Get hint 1' });
  await waitFor(() => expect(button).toHaveProperty('disabled', true));
  expect(screen.getAllByText(/resets at/).length).toBeGreaterThan(0);
});

it('shows an AI failure and allows another try', async () => {
  const works = replies['/api/hints']!;
  replies['/api/hints'] = () => json({ error: 'AI_UNAVAILABLE', message: 'The AI service is not available.' }, 503);
  await signedIn();
  await userEvent.click(await screen.findByRole('button', { name: 'Get hint 1' }));
  expect((await screen.findAllByText('The AI service is not available.')).length).toBeGreaterThan(0);

  replies['/api/hints'] = works;
  await userEvent.click(screen.getByRole('button', { name: 'Get hint 1' }));
  expect(await screen.findByText('Hint text 1')).toBeDefined();
});

it('goes back to the login when the session expired', async () => {
  replies['/api/problems'] = () => json({ error: 'UNAUTHORIZED', message: 'Please sign in.' }, 401);
  await signedIn();
  expect(await screen.findByText(/Your session expired/)).toBeDefined();
});

it('follows LeetCode to another problem without a reload', async () => {
  await signedIn();
  await screen.findByRole('heading', { name: 'Two Sum' });

  vi.mocked(tab.readProblem).mockResolvedValue({ ok: true, problem: { ...PROBLEM, slug: '3sum', title: '3Sum' } });
  await act(() => fakeBrowser.tabs.onUpdated.trigger(7, { url: URL_OF('3sum') } as any, {} as any));
  expect(await screen.findByRole('heading', { name: '3Sum' })).toBeDefined();

  await act(() =>
    fakeBrowser.tabs.onUpdated.trigger(7, { url: 'https://leetcode.com/problemset/' } as any, {} as any));
  expect(await screen.findByText('Open a LeetCode problem to start')).toBeDefined();
});

it('ignores a hint that arrives after the user moved to another problem', async () => {
  let finish!: (response: Response) => void;
  replies['/api/hints'] = () => new Promise((resolve) => (finish = resolve));
  await signedIn();
  await userEvent.click(await screen.findByRole('button', { name: 'Get hint 1' }));

  vi.mocked(tab.readProblem).mockResolvedValue({ ok: true, problem: { ...PROBLEM, slug: '3sum', title: '3Sum' } });
  await act(() => fakeBrowser.tabs.onUpdated.trigger(7, { url: URL_OF('3sum') } as any, {} as any));
  await screen.findByRole('heading', { name: '3Sum' });
  await act(async () => finish(json({ level: 1, content: 'Late hint', pattern: null, quota })));

  expect(screen.queryByText('Late hint')).toBeNull();
});

it('explains why a problem cannot be read', async () => {
  show(URL_OF('paid'), { ok: false, reason: 'premium' });
  await signedIn();
  expect(await screen.findByText(/premium problem/)).toBeDefined();
});

it('loads code from the editor and shows the analysis', async () => {
  vi.mocked(tab.readEditorCode).mockResolvedValue({ code: 'x = 1', language: 'PYTHON' });
  replies['/api/code-checks'] = () => json({
    timeComplexity: 'O(n)', spaceComplexity: 'O(1)', bugs: ['The loop stops too early.'], edgeCases: [],
    suggestions: [], quota: { ...quota, codeChecksRemaining: 2 },
  });
  await signedIn();
  await screen.findByRole('heading', { name: 'Two Sum' });
  const user = userEvent.setup();
  await user.click(screen.getByRole('button', { name: 'Code check' }));
  expect(screen.getByRole('button', { name: 'Analyze my code' })).toHaveProperty('disabled', true);

  await user.click(screen.getByRole('button', { name: 'Load from LeetCode' }));
  await user.click(screen.getByRole('button', { name: 'Analyze my code' }));

  expect(await screen.findByText('The loop stops too early.')).toBeDefined();
  expect(JSON.parse(callsTo('/api/code-checks')[0]![1]!.body as string))
    .toMatchObject({ language: 'PYTHON', code: 'x = 1' });
  expect(screen.getByText(/code checks left today/).textContent).toContain('2 of 3');
});

it('shows progress, or an empty state for a new user', async () => {
  const progress = {
    problemsAttempted: 0, hintsRequested: 0, codeChecks: 0, hintsByLevel: [], patterns: [], dailyActivity: [],
  };
  replies['/api/progress'] = () => json(progress);
  await signedIn();
  const user = userEvent.setup();
  await user.click(await screen.findByRole('button', { name: 'Progress' }));
  expect(await screen.findByText('Nothing here yet')).toBeDefined();

  replies['/api/progress'] = () => json({
    ...progress, problemsAttempted: 2, hintsRequested: 4, codeChecks: 1,
    hintsByLevel: [{ level: 1, count: 2 }, { level: 2, count: 1 }, { level: 3, count: 1 }],
    patterns: [{ pattern: 'Hashing', hints: 3, problems: 1 }],
    dailyActivity: [{ date: '2026-01-01', hints: 4, codeChecks: 1 }],
  });
  await user.click(screen.getByRole('button', { name: 'Home' }));
  await user.click(screen.getByRole('button', { name: 'Progress' }));
  const row = (await screen.findByText('Hashing')).closest('li')!;
  expect(within(row).getByText('3')).toBeDefined();
});
