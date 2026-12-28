// Service worker: runs in the background, no UI. It decides on which tabs the side panel is available.
export default defineBackground(() => {
  // The login token is in storage. Content scripts run inside web pages, so keep them out of it.
  browser.storage.local.setAccessLevel({ accessLevel: 'TRUSTED_CONTEXTS' });

  // Off everywhere by default, then switched on per LeetCode tab.
  browser.sidePanel.setOptions({ enabled: false });
  browser.action.disable();
  // Clicking the toolbar icon opens our side panel.
  browser.sidePanel.setPanelBehavior({ openPanelOnActionClick: true });

  browser.tabs.onUpdated.addListener((tabId, _change, tab) => updateTab(tabId, tab.url));

  // Tabs that were already open when the extension was installed or restarted.
  browser.tabs.query({ url: 'https://leetcode.com/*' }).then((tabs) => {
    for (const tab of tabs) {
      if (tab.id !== undefined) updateTab(tab.id, tab.url);
    }
  });
});

/**
 * Enabled on all of leetcode.com and not only on problem pages. Otherwise the panel would close every
 * time the user goes back to the problem list. `url` is undefined for sites we have no permission for.
 */
async function updateTab(tabId: number, url: string | undefined) {
  const enabled = url?.startsWith('https://leetcode.com/') ?? false;
  if (enabled) await browser.action.enable(tabId);
  else await browser.action.disable(tabId);

  // Setting the same options again could reload an open panel, so only change what is different.
  const current = await browser.sidePanel.getOptions({ tabId });
  if (current.enabled !== enabled) {
    await browser.sidePanel.setOptions({ tabId, path: 'sidepanel.html', enabled });
  }
}
