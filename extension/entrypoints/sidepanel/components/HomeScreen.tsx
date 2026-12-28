import type { Problem, Quota } from '@/lib/types';

import type { Hints } from '../hooks/useHints';
import { GetHintButton, LEVELS } from './HintsScreen';
import { ErrorBox, Loading, QuotaLine } from './ui';

interface Props {
  problem: Problem;
  hints: Hints;
  quota: Quota | null;
  onGetHint: () => void;
  onShowHints: () => void;
}

export function HomeScreen({ problem, hints, quota, onGetHint, onShowHints }: Props) {
  const opened = hints.hints.length;
  return (
    <section>
      <p className="detected"><span aria-hidden="true">●</span> Problem detected</p>
      <h2 className="problem-title">{problem.title}</h2>
      <p className={`difficulty difficulty-${problem.difficulty.toLowerCase()}`}>
        {problem.difficulty[0] + problem.difficulty.slice(1).toLowerCase()}
      </p>

      {hints.opening && <Loading text="Loading your hints…" />}
      {!hints.opening && (
        <>
          <ol className="steps" aria-label="Hint progress">
            {LEVELS.map(({ level, name }) => (
              <li key={level} className={level <= opened ? 'step-open' : undefined}>
                Hint {level}: {name}
                <span className="muted">{level <= opened ? 'Open' : 'Locked'}</span>
              </li>
            ))}
          </ol>
          {hints.error && <ErrorBox message={hints.error.message} onRetry={opened ? undefined : hints.reload} />}
          {opened < 3 && (
            <GetHintButton hints={hints} quota={quota} onGetHint={onGetHint} />
          )}
          {opened > 0 && <button className="button-quiet" onClick={onShowHints}>Read my hints</button>}
          <QuotaLine quota={quota} kind="hints" />
        </>
      )}
    </section>
  );
}
