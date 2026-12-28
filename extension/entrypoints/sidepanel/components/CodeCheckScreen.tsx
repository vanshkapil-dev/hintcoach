import { useRef, useState } from 'react';

import type { Api } from '@/lib/api';
import { readEditorCode } from '@/lib/tab';
import type { CodeCheckResult, Language, Problem, Quota } from '@/lib/types';

import { toApiError } from '../hooks/useHints';
import { ErrorBox, Loading, QuotaLine } from './ui';

const LANGUAGES: { value: Language; label: string }[] = [
  { value: 'JAVA', label: 'Java' },
  { value: 'CPP', label: 'C++' },
  { value: 'PYTHON', label: 'Python' },
  { value: 'JAVASCRIPT', label: 'JavaScript' },
];
const MAX_CODE = 10_000; // same limit as CodeCheckRequest.java

interface Props {
  api: Api;
  problem: Problem;
  tabId: number | undefined;
  quota: Quota | null;
  onQuota: (quota: Quota) => void;
}

export function CodeCheckScreen({ api, problem, tabId, quota, onQuota }: Props) {
  const [language, setLanguage] = useState<Language>('JAVA');
  const [code, setCode] = useState('');
  const [result, setResult] = useState<CodeCheckResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);

  async function loadFromEditor() {
    setError(null);
    try {
      const found = tabId === undefined ? null : await readEditorCode(tabId);
      if (found) {
        setCode(found.code);
        setLanguage(found.language);
        return;
      }
    } catch (failure) {
      console.error('[HintCoach] Could not read the editor:', failure);
    }
    setError('No Java, C++, Python or JavaScript code found in the LeetCode editor. You can paste it below.');
  }

  async function analyze() {
    if (busyRef.current) return; // a fast double click must not use two code checks
    busyRef.current = true;
    setBusy(true);
    setError(null);
    setResult(null);
    try {
      const next = await api.checkCode(problem, language, code);
      setResult(next);
      onQuota(next.quota);
    } catch (failure) {
      setError(toApiError(failure).message);
    } finally {
      busyRef.current = false;
      setBusy(false);
    }
  }

  return (
    <section>
      <div className="code-toolbar">
        <label>
          Language
          <select value={language} onChange={(event) => setLanguage(event.target.value as Language)}>
            {LANGUAGES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
          </select>
        </label>
        <button className="button-quiet" onClick={loadFromEditor}>Load from LeetCode</button>
      </div>
      <label>
        Your code
        <textarea className="code" rows={12} spellCheck={false} maxLength={MAX_CODE}
          placeholder="Load your code from LeetCode, or paste it here."
          value={code} onChange={(event) => setCode(event.target.value)} />
      </label>
      <button className="button" onClick={analyze}
        disabled={busy || !code.trim() || quota?.codeChecksRemaining === 0}>
        Analyze my code
      </button>
      <QuotaLine quota={quota} kind="codeChecks" />
      <p className="muted small">
        Your code goes to our server and to Google Gemini for this check. HintCoach does not save it.
      </p>

      {busy && <Loading text="Reading your code. This can take a few seconds…" />}
      {error && <ErrorBox message={error} />}
      {result && (
        <div aria-live="polite">
          <dl className="complexity">
            <div><dt>Time</dt><dd>{result.timeComplexity}</dd></div>
            <div><dt>Space</dt><dd>{result.spaceComplexity}</dd></div>
          </dl>
          <Findings title="Possible bugs" items={result.bugs} empty="No clear bugs found." />
          <Findings title="Edge cases to test" items={result.edgeCases} empty="No risky edge cases found." />
          <Findings title="Think about" items={result.suggestions} empty="Nothing to add." />
        </div>
      )}
    </section>
  );
}

function Findings({ title, items, empty }: { title: string; items: string[]; empty: string }) {
  return (
    <>
      <h3>{title}</h3>
      {items.length === 0
        ? <p className="muted">{empty}</p>
        : <ul className="findings">{items.map((item) => <li key={item}>{item}</li>)}</ul>}
    </>
  );
}
