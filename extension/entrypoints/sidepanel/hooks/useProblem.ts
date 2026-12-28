import { useCallback, useEffect, useState } from 'react';
import { browser } from 'wxt/browser';

import { getProblemSlug, type ProblemFailure } from '@/lib/leetcode';
import { getActiveTabId, readProblem } from '@/lib/tab';
import type { Problem } from '@/lib/types';

export type ProblemState =
  | { status: 'none' }
  | { status: 'loading' }
  | { status: 'error'; reason: ProblemFailure }
  | { status: 'ready'; problem: Problem };

/** Follows the LeetCode tab next to the panel and always returns the problem that is on screen. */
export function useProblem() {
  const [tabId, setTabId] = useState<number>();
  const [slug, setSlug] = useState<string | null>(null);
  const [state, setState] = useState<ProblemState>({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);

  // Which tab are we next to? Chrome gives every tab its own panel, so this never changes.
  useEffect(() => {
    getActiveTabId().then(async (id) => {
      setTabId(id);
      const tab = id === undefined ? undefined : await browser.tabs.get(id);
      const found = getProblemSlug(tab?.url);
      setSlug(found);
      if (!found) setState({ status: 'none' });
    });
  }, []);

  // LeetCode switches problems without a page reload, but Chrome still reports the new URL.
  useEffect(() => {
    const onUpdated = (updatedId: number, change: { url?: string }) => {
      if (updatedId !== tabId || !change.url) return;
      const next = getProblemSlug(change.url);
      setSlug(next);
      if (!next) setState({ status: 'none' });
    };
    browser.tabs.onUpdated.addListener(onUpdated);
    return () => browser.tabs.onUpdated.removeListener(onUpdated);
  }, [tabId]);

  useEffect(() => {
    if (tabId === undefined || !slug) return;
    let outdated = false; // true when the user moved to another problem before we finished
    setState({ status: 'loading' });
    readProblem(tabId, slug)
      .then((result): ProblemState =>
        result.ok ? { status: 'ready', problem: result.problem } : { status: 'error', reason: result.reason })
      .catch((error): ProblemState => {
        console.error('[HintCoach] Could not read the page:', error);
        return { status: 'error', reason: 'unreadable' };
      })
      .then((next) => {
        if (!outdated) setState(next);
      });
    return () => {
      outdated = true;
    };
  }, [tabId, slug, attempt]);

  const retry = useCallback(() => setAttempt((count) => count + 1), []);
  return { state, tabId, retry };
}
