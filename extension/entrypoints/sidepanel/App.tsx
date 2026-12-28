import { useCallback, useEffect, useState } from 'react';

import { clearSession, loadSession, saveSession } from '@/lib/session';
import type { Session } from '@/lib/types';

import { AuthScreen } from './components/AuthScreen';
import { Loading } from './components/ui';
import { Workspace } from './components/Workspace';

/** Decides between "loading", "signed out" and "signed in". */
function App() {
  const [session, setSession] = useState<Session | null | undefined>(undefined);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    loadSession().then(setSession);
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

  if (session === undefined) return <Loading text="Starting…" />;
  if (session === null) return <AuthScreen notice={notice} onSignedIn={onSignedIn} />;
  return <Workspace session={session} onSignOut={() => signOut(null)} onSessionExpired={onSessionExpired} />;
}

export default App;
