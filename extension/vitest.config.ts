import { defineConfig } from 'vitest/config';
import { WxtVitest } from 'wxt/testing/vitest-plugin';

// WxtVitest gives the tests a fake `browser` object and the same settings as the real build.
export default defineConfig({
  plugins: [WxtVitest()],
  test: { environment: 'jsdom' },
});
