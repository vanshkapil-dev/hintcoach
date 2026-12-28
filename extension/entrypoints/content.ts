import { type GetProblemMessage, loadProblem } from '@/lib/leetcode';

/**
 * Runs inside LeetCode pages and waits. It reads a problem only when the side panel asks for it.
 * It matches all of leetcode.com because LeetCode changes pages without a reload: a user can start on
 * the problem list and reach a problem without a new page load.
 */
export default defineContentScript({
  matches: ['https://leetcode.com/*'],
  main() {
    browser.runtime.onMessage.addListener((message: GetProblemMessage, _sender, sendResponse) => {
      if (message?.type !== 'GET_PROBLEM') return;
      loadProblem(message.slug).then(sendResponse);
      return true; // keeps the channel open until the answer is ready
    });
  },
});
