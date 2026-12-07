// Service worker: runs in the background, no UI.
const PROBLEM_URL = /^https:\/\/leetcode\.com\/problems\/[^/]+/;

export default defineBackground(() => {
  // Clicking the toolbar icon opens our side panel.
  browser.sidePanel.setPanelBehavior({ openPanelOnActionClick: true });

  // Enable the side panel only on LeetCode problem tabs.
  browser.tabs.onUpdated.addListener((tabId, _info, tab) => {
    if (!tab.url) return;
    browser.sidePanel.setOptions({
      tabId,
      path: 'sidepanel.html',
      enabled: PROBLEM_URL.test(tab.url),
    });
  });
});
