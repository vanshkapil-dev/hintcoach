// Remembers that the user agreed to how HintCoach uses data. Nothing is read or sent before that.
import { storage } from 'wxt/utils/storage';

/** Raise this number when the consent text changes in an important way. Then everybody is asked again. */
const CONSENT_VERSION = 1;

const consentItem = storage.defineItem<number>('local:consent', { fallback: 0 });

export const hasConsent = async () => (await consentItem.getValue()) >= CONSENT_VERSION;

export const saveConsent = () => consentItem.setValue(CONSENT_VERSION);
