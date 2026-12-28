// Small pieces that several screens share.
import type { ReactNode } from 'react';

import type { Quota } from '@/lib/types';

export function Loading({ text }: { text: string }) {
  return (
    <p className="loading" role="status">
      <span className="spinner" aria-hidden="true" />
      {text}
    </p>
  );
}

export function ErrorBox({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="error" role="alert">
      <p>{message}</p>
      {onRetry && <button className="button-quiet" onClick={onRetry}>Try again</button>}
    </div>
  );
}

export function Empty({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="empty">
      <h2>{title}</h2>
      <p>{children}</p>
    </div>
  );
}

export function QuotaLine({ quota, kind }: { quota: Quota | null; kind: 'hints' | 'codeChecks' }) {
  if (!quota) return null;
  const [remaining, limit, name] = kind === 'hints'
    ? [quota.hintsRemaining, quota.hintsLimit, 'hints']
    : [quota.codeChecksRemaining, quota.codeChecksLimit, 'code checks'];
  const resetTime = new Date(quota.resetsAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  return (
    <p className="quota">
      <strong>{remaining}</strong> of {limit} {name} left today
      {remaining === 0 && <> · resets at {resetTime}</>}
    </p>
  );
}
