import { type FormEvent, useState } from 'react';

import { login, register } from '@/lib/api';
import type { Session } from '@/lib/types';

import { toApiError } from '../hooks/useHints';
import { ErrorBox } from './ui';

interface Props {
  /** For example "Your session expired." */
  notice: string | null;
  onSignedIn: (session: Session) => void;
}

export function AuthScreen({ notice, onSignedIn }: Props) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const isLogin = mode === 'login';

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      onSignedIn(await (isLogin ? login(email, password) : register(email, password)));
    } catch (failure) {
      setError(toApiError(failure).message);
      setBusy(false);
    }
  }

  return (
    <main className="auth">
      <h1>HintCoach</h1>
      <p className="muted">Hints that help you think. Never the solution.</p>
      {notice && <p className="notice" role="status">{notice}</p>}
      <form onSubmit={submit}>
        <label>
          Email
          <input type="email" autoComplete="email" required maxLength={254}
            value={email} onChange={(event) => setEmail(event.target.value)} />
        </label>
        <label>
          Password
          <input type="password" autoComplete={isLogin ? 'current-password' : 'new-password'} required
            minLength={isLogin ? undefined : 8} maxLength={72}
            value={password} onChange={(event) => setPassword(event.target.value)} />
          {!isLogin && <small className="muted">At least 8 characters</small>}
        </label>
        {error && <ErrorBox message={error} />}
        <button className="button" disabled={busy}>
          {busy ? 'One moment…' : isLogin ? 'Sign in' : 'Create account'}
        </button>
      </form>
      <button className="button-link" onClick={() => { setMode(isLogin ? 'register' : 'login'); setError(null); }}>
        {isLogin ? 'New here? Create an account' : 'Have an account? Sign in'}
      </button>
    </main>
  );
}
