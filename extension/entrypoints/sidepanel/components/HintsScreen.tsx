import { useEffect, useState } from 'react';

import type { Quota } from '@/lib/types';

import type { Hints } from '../hooks/useHints';
import { ErrorBox, Loading, QuotaLine } from './ui';

export const LEVELS = [
  { level: 1, name: 'Gentle nudge', about: 'A small clue about what to notice.' },
  { level: 2, name: 'Approach', about: 'How to think about it, in plain English.' },
  { level: 3, name: 'Pattern and steps', about: 'The name of the pattern and the steps in words.' },
];

interface HintActions {
  hints: Hints;
  quota: Quota | null;
  onGetHint: () => void;
}

export function GetHintButton({ hints, quota, onGetHint }: HintActions) {
  return (
    <button
      className="button"
      disabled={hints.requesting || quota?.hintsRemaining === 0}
      // detail counts quick clicks. A cached hint can arrive between the two clicks of a double click,
      // and then the second click would open the next hint and cost quota.
      onClick={(event) => {
        if (event.detail < 2) onGetHint();
      }}
    >
      {hints.requesting ? 'Thinking of a hint…' : `Get hint ${hints.nextLevel}`}
    </button>
  );
}

export function HintsScreen({ hints, quota, onGetHint }: HintActions) {
  const opened = hints.hints.length;
  const [selected, setSelected] = useState(1);

  // Jump to a hint as soon as it is unlocked. On the first visit, start with level 1.
  useEffect(() => setSelected(Math.max(1, opened)), [opened]);

  if (hints.opening) return <Loading text="Loading your hints…" />;

  const info = LEVELS[selected - 1];
  const hint = hints.hints.find(({ level }) => level === selected);

  return (
    <section>
      <div className="levels" role="group" aria-label="Hint levels">
        {LEVELS.map(({ level }) => (
          <button key={level} aria-pressed={level === selected} onClick={() => setSelected(level)}>
            Hint {level}
            {level > opened && <span className="muted"> locked</span>}
          </button>
        ))}
      </div>

      <h2>{info?.name}</h2>
      {hint ? (
        <div className="hint" aria-live="polite">
          {selected === 3 && hints.pattern && <p className="pattern">Pattern: <strong>{hints.pattern}</strong></p>}
          <p className="hint-text">{hint.content}</p>
        </div>
      ) : (
        <p className="muted">{info?.about}{selected > hints.nextLevel && ` Open hint ${hints.nextLevel} first.`}</p>
      )}

      {hints.requesting && <Loading text="Thinking of a hint. This can take a few seconds…" />}
      {hints.error && <ErrorBox message={hints.error.message} />}
      {selected === hints.nextLevel && !hints.requesting && (
        <GetHintButton hints={hints} quota={quota} onGetHint={onGetHint} />
      )}
      {hint && selected === opened && opened < 3 && (
        <p className="muted">Try the problem again before you open hint {opened + 1}.</p>
      )}
      <QuotaLine quota={quota} kind="hints" />
    </section>
  );
}
