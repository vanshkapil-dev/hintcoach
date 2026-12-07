import { defineConfig } from 'wxt';

// WXT builds manifest.json from this object + the files in entrypoints/.
export default defineConfig({
  modules: ['@wxt-dev/module-react'],
  manifest: {
    name: 'HintCoach',
    description: 'Step-by-step LeetCode hints that teach, not solve.',
    permissions: ['sidePanel', 'storage', 'scripting', 'activeTab'],
    // Backend URL gets added here in Week 2.
    host_permissions: ['https://leetcode.com/*'],
    // An empty action = a toolbar icon with no popup. Clicking it opens the side panel.
    action: {},
  },
});
