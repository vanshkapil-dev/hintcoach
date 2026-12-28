import { useCallback, useEffect, useRef, useState } from 'react';

import { type Api, ApiError } from '@/lib/api';
import type { Hint, Problem, Quota } from '@/lib/types';

export interface HintsState {
  /** True while we ask the server which hints this user already opened. */
  opening: boolean;
  hints: Hint[];
  pattern: string | null;
  /** True while a new hint is on its way. */
  requesting: boolean;
  error: ApiError | null;
}

const EMPTY: HintsState = { opening: true, hints: [], pattern: null, requesting: false, error: null };

export const toApiError = (error: unknown) =>
  error instanceof ApiError ? error : new ApiError('UNKNOWN', 'Something went wrong. Please try again.');

/** The hints of one problem. The server decides what is unlocked; this hook only mirrors it. */
export function useHints(api: Api, problem: Problem | null, onQuota: (quota: Quota) => void) {
  const [state, setState] = useState<HintsState>(EMPTY);
  const [attempt, setAttempt] = useState(0);
  const current = useRef<Problem | null>(null);
  const busy = useRef(false);

  useEffect(() => {
    current.current = problem;
    busy.current = false;
    setState(EMPTY);
    if (!problem) return;
    api.openProblem(problem)
      .then((opened) => ({ ...EMPTY, opening: false, hints: opened.hints, pattern: opened.pattern }))
      .catch((error) => ({ ...EMPTY, opening: false, error: toApiError(error) }))
      .then((next) => {
        if (current.current === problem) setState(next);
      });
  }, [api, problem, attempt]);

  const nextLevel = state.hints.length + 1;

  /** Returns true when the hint was unlocked. */
  const requestNext = useCallback(async (): Promise<boolean> => {
    // The ref blocks a fast double click, before React has disabled the button.
    if (!problem || busy.current || nextLevel > 3) return false;
    busy.current = true;
    setState((old) => ({ ...old, requesting: true, error: null }));
    try {
      const { level, content, pattern, quota } = await api.requestHint(problem, nextLevel);
      onQuota(quota);
      if (current.current !== problem) return false;
      setState((old) => ({ ...old, requesting: false, pattern, hints: [...old.hints, { level, content }] }));
      return true;
    } catch (error) {
      if (current.current === problem) {
        setState((old) => ({ ...old, requesting: false, error: toApiError(error) }));
      }
      return false;
    } finally {
      if (current.current === problem) busy.current = false;
    }
  }, [api, problem, nextLevel, onQuota]);

  const reload = useCallback(() => setAttempt((count) => count + 1), []);
  return { ...state, nextLevel, requestNext, reload };
}

export type Hints = ReturnType<typeof useHints>;
