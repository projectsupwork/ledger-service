// From vitest/config, not vite: it is the same defineConfig widened with the
// `test` block below.
import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  test: {
    // The only tests in /web are consumer contract tests: they run the API client
    // against a Pact mock server, so they need Node, not a DOM. Component and
    // journey testing lives in /e2e, in Playwright, against the real stack.
    environment: 'node',
    include: ['src/**/*.test.ts'],
    // Pact's mock server binary takes a moment to boot on a cold CI runner.
    testTimeout: 30_000,
  },
})
