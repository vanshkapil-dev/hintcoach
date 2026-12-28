import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getProblemSlug, htmlToText, loadProblem, readProblemFromPage, splitStatement } from '@/lib/leetcode';

// Shortened copy of what LeetCode really returns for "Two Sum".
const TWO_SUM_HTML = `<p>Given an array <code>nums</code>&nbsp;and a <code>target</code>, return <em>indices</em>.</p>

<p>&nbsp;</p>
<p><strong class="example">Example 1:</strong></p>

<pre>
<strong>Input:</strong> nums = [2,7], target = 9
<strong>Output:</strong> [0,1]
</pre>

<p><strong>Constraints:</strong></p>

<ul>
	<li><code>2 &lt;= nums.length &lt;= 10<sup>4</sup></code></li>
	<li>Only one valid answer exists.</li>
</ul>`;

const PAGE = `
  <div class="text-title-large"><a href="/problems/two-sum/">1. Two Sum</a></div>
  <div class="text-difficulty-easy">Easy</div>
  <div data-track-load="description_content">${TWO_SUM_HTML}</div>`;

function answerWith(body: unknown, status = 200) {
  vi.mocked(fetch).mockResolvedValue(new Response(JSON.stringify(body), { status }));
}

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn());
  vi.spyOn(console, 'warn').mockImplementation(() => {});
  document.body.innerHTML = '';
});
afterEach(() => vi.unstubAllGlobals());

describe('getProblemSlug', () => {
  it.each([
    ['https://leetcode.com/problems/two-sum/', 'two-sum'],
    ['https://leetcode.com/problems/two-sum', 'two-sum'],
    ['https://leetcode.com/problems/two-sum/description/?envType=daily', 'two-sum'],
    ['https://leetcode.com/problems/3sum/submissions/123/', '3sum'],
  ])('reads the slug from %s', (url, slug) => expect(getProblemSlug(url)).toBe(slug));

  it.each([
    undefined,
    'https://leetcode.com/problemset/',
    'https://leetcode.com/problems/',
    'https://leetcode.com/contest/weekly-contest-1/problems/two-sum/',
    'https://evil.example/https://leetcode.com/problems/two-sum/',
    'https://leetcode.com.evil.example/problems/two-sum/',
  ])('refuses %s', (url) => expect(getProblemSlug(url)).toBeNull());
});

describe('htmlToText and splitStatement', () => {
  it('keeps powers and splits the three parts', () => {
    expect(splitStatement(htmlToText(TWO_SUM_HTML))).toEqual({
      description: 'Given an array nums and a target, return indices.',
      examples: 'Example 1:\nInput: nums = [2,7], target = 9\nOutput: [0,1]',
      constraints: '- 2 <= nums.length <= 10^4\n- Only one valid answer exists.',
    });
  });

  it('works without examples or constraints', () => {
    expect(splitStatement('Just a text.')).toEqual({ description: 'Just a text.', examples: '', constraints: '' });
  });

  it('ignores scripts', () => {
    expect(htmlToText('<p>Hi</p><script>alert(1)</script>')).toBe('Hi');
  });
});

describe('loadProblem', () => {
  it('uses the LeetCode API', async () => {
    answerWith({ data: { question: { title: 'Two Sum', difficulty: 'Easy', content: TWO_SUM_HTML } } });
    const result = await loadProblem('two-sum');
    expect(result).toMatchObject({ ok: true, problem: { slug: 'two-sum', title: 'Two Sum', difficulty: 'EASY' } });
  });

  it('reports unknown and premium problems', async () => {
    answerWith({ data: { question: null } });
    expect(await loadProblem('nope')).toEqual({ ok: false, reason: 'not-found' });
    answerWith({ data: { question: { title: 'X', difficulty: 'Easy', content: null } } });
    expect(await loadProblem('paid')).toEqual({ ok: false, reason: 'premium' });
  });

  it('falls back to the page when the API fails', async () => {
    answerWith({}, 403);
    document.body.innerHTML = PAGE;
    expect(await loadProblem('two-sum')).toMatchObject({ ok: true, problem: { title: 'Two Sum', difficulty: 'EASY' } });
  });

  it('reports a failure when nothing can be read', async () => {
    vi.mocked(fetch).mockRejectedValue(new TypeError('offline'));
    expect(await loadProblem('two-sum')).toEqual({ ok: false, reason: 'unreadable' });
  });

  it('does not use a page that still shows the previous problem', () => {
    document.body.innerHTML = PAGE;
    expect(readProblemFromPage(document, 'three-sum')).toBeNull();
  });
});
