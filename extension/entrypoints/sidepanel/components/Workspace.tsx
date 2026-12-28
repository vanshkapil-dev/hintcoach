import { useCallback, useEffect, useMemo, useState } from 'react';

import { createApi } from '@/lib/api';
import type { ProblemFailure } from '@/lib/leetcode';
import type { Quota, Session } from '@/lib/types';

import { useHints } from '../hooks/useHints';
import { useProblem } from '../hooks/useProblem';
import { AccountSection } from './AccountSection';
import { CodeCheckScreen } from './CodeCheckScreen';
import { HintsScreen } from './HintsScreen';
import { HomeScreen } from './HomeScreen';
import { ProgressScreen } from './ProgressScreen';
import { Empty, ErrorBox, Loading } from './ui';

const TABS = ['Home', 'Hints', 'Code check', 'Progress'] as const;
type Tab = (typeof TABS)[number];

const PROBLEM_ERRORS: Record<ProblemFailure, string> = {
  'not-found': 'LeetCode does not know this problem. Check the address of the page.',
  premium: 'This is a premium problem, so HintCoach cannot read its text.',
  unreadable: 'HintCoach could not read this problem. Reload the LeetCode page and try again.',
};

interface Props {
  session: Session;
  /** The reason is shown on the login screen. */
  onSignOut: (reason: string | null) => void;
  onSessionExpired: () => void;
}

/** Everything a signed-in user sees. It owns the state that several screens share. */
export function Workspace({ session, onSignOut, onSessionExpired }: Props) {
  const api = useMemo(() => createApi(session.token, onSessionExpired), [session.token, onSessionExpired]);
  const [tab, setTab] = useState<Tab>('Home');
  const [quota, setQuota] = useState<Quota | null>(null);
  const { state, tabId, retry } = useProblem();
  const problem = state.status === 'ready' ? state.problem : null;
  const hints = useHints(api, problem, setQuota);

  // Ask for the limits at the start, and again after an error, because they may be used up elsewhere.
  useEffect(() => {
    api.getUsage().then(setQuota, (error) => console.warn('[HintCoach] Could not load the limits:', error));
  }, [api, hints.error]);

  const getHint = useCallback(async () => {
    if (await hints.requestNext()) setTab('Hints');
  }, [hints.requestNext]);

  return (
    <>
      <header>
        <h1>HintCoach</h1>
        <button className="button-link" onClick={() => onSignOut(null)} title={session.email}>Sign out</button>
      </header>
      <nav aria-label="Screens">
        {TABS.map((name) => (
          <button key={name} aria-current={name === tab ? 'page' : undefined} onClick={() => setTab(name)}>
            {name}
          </button>
        ))}
      </nav>
      <main>
        {tab === 'Progress' && (
          <>
            <ProgressScreen api={api} />
            <AccountSection api={api} email={session.email}
              onDeleted={() => onSignOut('Your account and its data are deleted.')} />
          </>
        )}
        {tab !== 'Progress' && state.status === 'none' && (
          <Empty title="Open a LeetCode problem to start">
            HintCoach works on pages like leetcode.com/problems/two-sum.
          </Empty>
        )}
        {tab !== 'Progress' && state.status === 'loading' && <Loading text="Reading the problem…" />}
        {tab !== 'Progress' && state.status === 'error' && (
          <ErrorBox message={PROBLEM_ERRORS[state.reason]} onRetry={retry} />
        )}
        {/* These stay mounted while hidden, so typed code and results survive a tab change.
            The key resets them when the problem changes. */}
        {problem && (
          <div key={problem.slug}>
            <div hidden={tab !== 'Home'}>
              <HomeScreen problem={problem} hints={hints} quota={quota} onGetHint={getHint}
                onShowHints={() => setTab('Hints')} />
            </div>
            <div hidden={tab !== 'Hints'}>
              <HintsScreen hints={hints} quota={quota} onGetHint={getHint} />
            </div>
            <div hidden={tab !== 'Code check'}>
              <CodeCheckScreen api={api} problem={problem} tabId={tabId} quota={quota} onQuota={setQuota} />
            </div>
          </div>
        )}
      </main>
    </>
  );
}
