// How the side panel talks to the LeetCode tab next to it.
import { browser } from 'wxt/browser';

import type { GetProblemMessage, ProblemResult } from './leetcode';
import type { Language } from './types';

export async function getActiveTabId(): Promise<number | undefined> {
  const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
  return tab?.id;
}

export async function readProblem(tabId: number, slug: string): Promise<ProblemResult> {
  const message: GetProblemMessage = { type: 'GET_PROBLEM', slug };
  try {
    return await browser.tabs.sendMessage(tabId, message);
  } catch {
    // No content script answers: this tab was open before the extension was installed or updated.
    await browser.scripting.executeScript({ target: { tabId }, files: ['/content-scripts/content.js'] });
    return await browser.tabs.sendMessage(tabId, message);
  }
}

const LANGUAGES: Record<string, Language> = {
  java: 'JAVA',
  cpp: 'CPP',
  python: 'PYTHON',
  python3: 'PYTHON',
  javascript: 'JAVASCRIPT',
};

/** Reads the user's code from LeetCode's editor. Called only when the user clicks the button. */
export async function readEditorCode(tabId: number): Promise<{ code: string; language: Language } | null> {
  const [injection] = await browser.scripting.executeScript({
    target: { tabId },
    // MAIN = the page's own JavaScript world. Content scripts cannot see window.monaco.
    world: 'MAIN',
    func: readMonaco,
    args: [Object.keys(LANGUAGES)],
  });
  const found = injection?.result;
  const language = found && LANGUAGES[found.languageId];
  return language ? { code: found.code, language } : null;
}

/** Chrome copies this function into the page, so it must not use anything from outside. */
function readMonaco(supported: string[]): { code: string; languageId: string } | null {
  const editorApi = (window as any).monaco?.editor;
  if (!editorApi) return null;
  const visible = (editorApi.getEditors?.() ?? []).map((editor: any) => editor.getModel());
  const model = [...visible, ...editorApi.getModels()].find(
    (candidate: any) => candidate && supported.includes(candidate.getLanguageId()),
  );
  return model ? { code: model.getValue(), languageId: model.getLanguageId() } : null;
}
