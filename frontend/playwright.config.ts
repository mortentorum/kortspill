import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './tester',
  workers: 1,
  timeout: 90_000,
  use: { baseURL: 'http://localhost:8092', actionTimeout: 5000 },
  webServer: {
    // Alle nettleserne i hele testsuiten bruker samme lokale adresse.
    env: { KORTSPILL_ADGANGSGRENSE: '500' },
    command: 'java -Dquarkus.http.host=127.0.0.1 -Dquarkus.http.port=8092 -jar ../target/quarkus-app/quarkus-run.jar',
    url: 'http://localhost:8092',
    timeout: 20_000,
  },
});
