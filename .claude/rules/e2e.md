---
paths:
  - "frontend/e2e/**"
---

# E2E tests (Playwright + playwright-bdd)

- Delegate E2E work to the `e2e-tester` agent.
- `.feature` files follow the `gherkin-bdd` skill.
- Commands, rules and the step vocabulary: `frontend/e2e/README.md`.
- One scenario per user journey. A spec scenario covered at a lower level is listed in the feature file's "Not automated" header with the test that covers it.
- Scenarios need a running instance with the `example-data` users (`./runLocalEnvironment.sh`; check ports 8443/3000 first).
