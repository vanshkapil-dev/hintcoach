// Runs inside LeetCode problem pages. Week 1: read slug, title, difficulty, tags.
export default defineContentScript({
  matches: ['https://leetcode.com/problems/*'],
  main() {
    const slug = location.pathname.split('/')[2];
    console.log('[HintCoach] content script loaded on:', slug);
  },
});
