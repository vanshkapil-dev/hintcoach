import { useState } from 'react';

import type { Api } from '@/lib/api';
import { PRIVACY_URL } from '@/lib/config';

import { toApiError } from '../hooks/useHints';
import { ErrorBox } from './ui';

interface Props {
  api: Api;
  email: string;
  onDeleted: () => void;
}

export function AccountSection({ api, email, onDeleted }: Props) {
  const [step, setStep] = useState<'closed' | 'confirm' | 'deleting'>('closed');
  const [error, setError] = useState<string | null>(null);

  async function deleteAccount() {
    setStep('deleting');
    setError(null);
    try {
      await api.deleteAccount();
      onDeleted();
    } catch (failure) {
      setError(toApiError(failure).message);
      setStep('confirm');
    }
  }

  return (
    <section className="account" aria-label="Account">
      <h3>Account</h3>
      <p className="muted small">
        {email} · <a href={PRIVACY_URL} target="_blank" rel="noreferrer">Privacy policy</a>
      </p>
      {step === 'closed' && (
        <button className="button-link danger" onClick={() => setStep('confirm')}>Delete account</button>
      )}
      {step !== 'closed' && (
        <div className="error" role="group" aria-label="Confirm">
          <p>Delete your account and all of your progress? This cannot be undone.</p>
          <div className="row">
            <button className="button-quiet danger" disabled={step === 'deleting'} onClick={deleteAccount}>
              {step === 'deleting' ? 'Deleting…' : 'Yes, delete it'}
            </button>
            <button className="button-quiet" disabled={step === 'deleting'}
              onClick={() => { setStep('closed'); setError(null); }}>
              Cancel
            </button>
          </div>
        </div>
      )}
      {error && <ErrorBox message={error} />}
    </section>
  );
}
