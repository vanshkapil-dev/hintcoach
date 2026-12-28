import { useCallback, useEffect, useState } from 'react';

import { hasConsent, saveConsent } from '@/lib/consent';
import { clearSession, loadSession, saveSession } from '@/lib/session';
import type { Session } from '@/lib/types';

import { AuthScreen } from './components/AuthScreen';
import { ConsentScreen } from './components/ConsentScreen';
import { Loading } from './components/ui';
import { Workspace } from './components/Workspace';

/** Decides between "loading", "no consent yet", "signed out" and "signed in". */
function App() {
  const [session, setSession] = useState<Session | null | undefined>(undefined);
  const [consent, setConsent] = useState<boolean | undefined>(undefined);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    loadSession().then(setSession);
    hasConsent().then(setConsent);
  }, []);

  const signOut = useCallback((reason: string | null) => {
    setNotice(reason);
    setSession(null);
    void clearSession();
  }, []);
  const onSessionExpired = useCallback(() => signOut('Your session expired. Please sign in again.'), [signOut]);

  function onSignedIn(next: Session) {
    setNotice(null);
    setSession(next);
    void saveSession(next);
  }

  function onAgree() {
    setConsent(true);
    void saveConsent();
  }

  if (session === undefined || consent === undefined) return <Loading text="Starting…" />;
  if (!consent) return <ConsentScreen onAgree={onAgree} />;
  if (session === null) return <AuthScreen notice={notice} onSignedIn={onSignedIn} />;
  return <Workspace session={session} onSignOut={signOut} onSessionExpired={onSessionExpired} />;
}

export default App;
