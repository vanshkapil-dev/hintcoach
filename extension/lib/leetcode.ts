// Everything that depends on how LeetCode works lives in this file. If LeetCode changes, fix it here.
import type { Difficulty, Problem } from './types';

export type ProblemFailure = 'not-found' | 'premium' | 'unreadable';
export type ProblemResult = { ok: true; problem: Problem } | { ok: false; reason: ProblemFailure };

/** The message the side panel sends to the content script. */
export interface GetProblemMessage {
  type: 'GET_PROBLEM';
  slug: string;
}

// Same limits as ProblemRequest.java. A very long text is cut instead of refused.
const MAX_DESCRIPTION = 20_000;
const MAX_CONSTRAINTS = 5_000;
const MAX_EXAMPLES = 10_000;

const QUERY = `query problem($titleSlug: String!) {
  question(titleSlug: $titleSlug) { title difficulty content }
}`;

/**
 * "https://leetcode.com/problems/two-sum/description/" -> "two-sum".
 * Contest pages (/contest/...) return null on purpose: hints during a contest would be cheating.
 */
export function getProblemSlug(url: string | undefined): string | null {
  const match = url?.match(/^https:\/\/leetcode\.com\/problems\/([a-z0-9-]+)(?:[/?#]|$)/);
  return match?.[1] ?? null;
}

/** Runs in the content script. Asks LeetCode's own API first, then falls back to the visible page. */
export async function loadProblem(slug: string): Promise<ProblemResult> {
  try {
    return await fetchProblem(slug);
  } catch (error) {
    console.warn('[HintCoach] LeetCode API failed, reading the page instead:', error);
    const problem = readProblemFromPage(document, slug);
    return problem ? { ok: true, problem } : { ok: false, reason: 'unreadable' };
  }
}

async function fetchProblem(slug: string): Promise<ProblemResult> {
  const response = await fetch('https://leetcode.com/graphql', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query: QUERY, variables: { titleSlug: slug } }),
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) throw new Error(`LeetCode answered with status ${response.status}`);

  const body = await response.json();
  if (body.errors || !body.data) throw new Error('LeetCode returned an error');

  const question = body.data.question;
  if (!question) return { ok: false, reason: 'not-found' };
  // LeetCode sends no content for premium problems the user cannot open.
  if (!question.content) return { ok: false, reason: 'premium' };

  const difficulty = toDifficulty(question.difficulty);
  if (!difficulty) throw new Error('LeetCode returned an unknown difficulty');
  return { ok: true, problem: buildProblem(slug, question.title, difficulty, htmlToText(question.content)) };
}

export function readProblemFromPage(page: Document, slug: string): Problem | null {
  // The link proves that the page already shows this problem and not the previous one.
  const title = page.querySelector(`.text-title-large a[href^="/problems/${slug}/"]`)?.textContent;
  const content = page.querySelector('[data-track-load="description_content"]');
  const difficulty = toDifficulty(page.querySelector('[class*="text-difficulty-"]')?.textContent);
  if (!title || !content || !difficulty) return null;

  const text = htmlToText(content.innerHTML);
  return text ? buildProblem(slug, title.replace(/^\d+\.\s*/, ''), difficulty, text) : null;
}

function buildProblem(slug: string, title: string, difficulty: Difficulty, text: string): Problem {
  const { description, examples, constraints } = splitStatement(text);
  return {
    slug,
    title: title.trim(),
    difficulty,
    description: description.slice(0, MAX_DESCRIPTION),
    examples: examples.slice(0, MAX_EXAMPLES),
    constraints: constraints.slice(0, MAX_CONSTRAINTS),
  };
}

function toDifficulty(text: string | null | undefined): Difficulty | null {
  const value = text?.trim().toUpperCase();
  return value === 'EASY' || value === 'MEDIUM' || value === 'HARD' ? value : null;
}

/** Cuts the text at the lines "Example 1:" and "Constraints:". */
export function splitStatement(text: string) {
  const lines = text.split('\n');
  const end = lines.length;
  const constraintsAt = indexOrEnd(lines, /^Constraints\s*:/i, end);
  const examplesAt = Math.min(indexOrEnd(lines, /^Example\s*\d*\s*:/i, end), constraintsAt);

  const description = lines.slice(0, examplesAt).join('\n').trim();
  return {
    // A few problems start directly with an example. The backend needs a description, so use it all.
    description: description || text,
    examples: lines.slice(examplesAt, constraintsAt).join('\n').trim(),
    constraints: lines.slice(constraintsAt + 1).join('\n').trim(),
  };
}

function indexOrEnd(lines: string[], pattern: RegExp, end: number): number {
  const index = lines.findIndex((line) => pattern.test(line));
  return index === -1 ? end : index;
}

const BLOCK_TAGS = new Set(['P', 'DIV', 'UL', 'OL', 'LI', 'PRE', 'TABLE', 'TR', 'H1', 'H2', 'H3', 'H4']);

/** Turns problem HTML into plain text. DOMParser never runs scripts, so this is safe. */
export function htmlToText(html: string): string {
  const body = new DOMParser().parseFromString(html, 'text/html').body;
  return nodeToText(body, false)
    .replace(/[ \t]+/g, ' ')
    .replace(/ ?\n ?/g, '\n')
    .replace(/\n{2,}/g, '\n')
    .trim();
}

function nodeToText(node: Node, insidePre: boolean): string {
  if (node.nodeType === Node.TEXT_NODE) {
    const text = (node.textContent ?? '').replace(/\u00a0/g, ' ');
    return insidePre ? text : text.replace(/\s+/g, ' ');
  }
  if (!(node instanceof Element)) return '';

  const tag = node.tagName;
  if (tag === 'SCRIPT' || tag === 'STYLE') return '';
  if (tag === 'BR') return '\n';

  const inner = [...node.childNodes].map((child) => nodeToText(child, insidePre || tag === 'PRE')).join('');
  if (tag === 'SUP') return `^${inner}`; // 10<sup>4</sup> means 10^4, not 104
  if (tag === 'LI') return `\n- ${inner}\n`;
  return BLOCK_TAGS.has(tag) ? `\n${inner}\n` : inner;
}
