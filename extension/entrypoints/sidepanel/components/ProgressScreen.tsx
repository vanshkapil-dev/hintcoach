import { useCallback, useEffect, useState } from 'react';

import type { Api } from '@/lib/api';
import type { Progress } from '@/lib/types';

import { toApiError } from '../hooks/useHints';
import { LEVELS } from './HintsScreen';
import { Empty, ErrorBox, Loading } from './ui';

export function ProgressScreen({ api }: { api: Api }) {
  const [progress, setProgress] = useState<Progress | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    setError(null);
    api.getProgress().then(setProgress, (failure) => setError(toApiError(failure).message));
  }, [api]);
  useEffect(load, [load]);

  if (error) return <ErrorBox message={error} onRetry={load} />;
  if (!progress) return <Loading text="Loading your progress…" />;
  if (progress.problemsAttempted === 0) {
    return <Empty title="Nothing here yet">Open a hint or check your code, and your progress shows up here.</Empty>;
  }

  return (
    <section>
      <dl className="stats">
        <div><dt>Problems</dt><dd>{progress.problemsAttempted}</dd></div>
        <div><dt>Hints</dt><dd>{progress.hintsRequested}</dd></div>
        <div><dt>Code checks</dt><dd>{progress.codeChecks}</dd></div>
      </dl>

      <h3>Patterns where you needed most help</h3>
      {progress.patterns.length > 0 && (
        <Bars rows={progress.patterns.map(({ pattern, hints, problems }) => ({
          label: pattern,
          value: hints,
          detail: `${hints} hints on ${problems} ${problems === 1 ? 'problem' : 'problems'}`,
        }))} />
      )}
      <p className="muted small">
        No spoilers: today's problems appear here after you open their hint 3, or tomorrow.
      </p>

      <h3>Hints by level</h3>
      <Bars rows={progress.hintsByLevel.map(({ level, count }) => ({
        label: `${level}. ${LEVELS[level - 1]?.name}`,
        value: count,
        detail: `${count} hints at level ${level}`,
      }))} />

      <h3>Last 14 days</h3>
      <Activity days={progress.dailyActivity} />
    </section>
  );
}

function Bars({ rows }: { rows: { label: string; value: number; detail: string }[] }) {
  const max = Math.max(1, ...rows.map((row) => row.value));
  return (
    <ul className="bars">
      {rows.map(({ label, value, detail }) => (
        <li key={label} title={detail}>
          <span className="bar-label">{label}</span>
          <span className="bar-track"><span className="bar" style={{ width: `${(value / max) * 100}%` }} /></span>
          <span className="bar-value">{value}</span>
        </li>
      ))}
    </ul>
  );
}

function Activity({ days }: { days: Progress['dailyActivity'] }) {
  const max = Math.max(1, ...days.map((day) => day.hints + day.codeChecks));
  // The server counts in UTC days, so format the date in UTC as well.
  const format = (date: string) =>
    new Date(date).toLocaleDateString([], { day: 'numeric', month: 'short', timeZone: 'UTC' });
  const height = (count: number) => `${(count / max) * 100}%`;

  return (
    <>
      <p className="legend">
        <span><i className="key key-hints" />Hints</span>
        <span><i className="key key-checks" />Code checks</span>
      </p>
      <ol className="activity">
        {days.map(({ date, hints, codeChecks }) => {
          const text = `${format(date)}: ${hints} hints, ${codeChecks} code checks`;
          return (
            <li key={date} title={text}>
              <span className="sr-only">{text}</span>
              {codeChecks > 0 && <span className="column column-checks" style={{ height: height(codeChecks) }} />}
              {hints > 0 && <span className="column column-hints" style={{ height: height(hints) }} />}
            </li>
          );
        })}
      </ol>
      <p className="activity-axis muted" aria-hidden="true">
        <span>{days[0] && format(days[0].date)}</span>
        <span>Most in a day: {max}</span>
        <span>Today (UTC)</span>
      </p>
    </>
  );
}
