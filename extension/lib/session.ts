// Keeps the login token in chrome.storage.local. background.ts blocks content scripts from reading it.
import { storage } from 'wxt/utils/storage';

import type { Session } from './types';

const sessionItem = storage.defineItem<Session | null>('local:session', { fallback: null });

export async function loadSession(): Promise<Session | null> {
  const session = await sessionItem.getValue();
  if (session && new Date(session.expiresAt).getTime() <= Date.now()) {
    await clearSession();
    return null;
  }
  return session;
}

export const saveSession = (session: Session) => sessionItem.setValue(session);

export const clearSession = () => sessionItem.removeValue();
