import { defineConfig } from 'wxt';

// WXT builds manifest.json from this object + the files in entrypoints/.
export default defineConfig({
  modules: ['@wxt-dev/module-react'],
  // A function, because WXT loads .env files only after it has read this config.
  manifest: () => {
    const apiUrl = import.meta.env.WXT_API_URL || 'http://localhost:8080';
    return {
      name: 'HintCoach',
      description: 'Step-by-step LeetCode hints that teach, not solve.',
      permissions: ['sidePanel', 'storage', 'scripting'],
      // The only two sites the extension can talk to: LeetCode and our own backend.
      host_permissions: ['https://leetcode.com/*', `${new URL(apiUrl).origin}/*`],
      // An empty action = a toolbar icon with no popup. Clicking it opens the side panel.
      action: {},
    };
  },
});
