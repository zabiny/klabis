---
name: listener-retry-advisor-order
description: "@Retryable on @ApplicationModuleListener: advisor order, publication state and how to test it"
metadata:
  type: project
---

`@Retryable` (Spring 7, `@EnableResilientMethods`) on an `@ApplicationModuleListener` yields `@Async` -> retry -> Modulith completion advisor -> transaction -> handler.

**Why:** each attempt gets a new transaction, and the completion advisor runs per attempt (FAILED + INFO line, then COMPLETED on success).

**How to apply:** nothing to configure. With the SyncTaskExecutor of `TestApplicationConfiguration` the order is still testable (void `@Async` swallows exceptions, so a retry outside it would never fire); final failure is logged by the async uncaught handler. See `TrainingGroupPlacementConcurrencyIntegrationTest`.

Modulith 2.1 logs a failed listener attempt at INFO only while its logger is not DEBUG; the `debug` profile (runLocalEnvironment.sh) logs DEBUG + stack trace "Leaving event publication uncompleted" instead. To inspect `event_publication` of a running app: form login as admin, then the H2 console (`/h2-console`, `jdbc:h2:mem:klabis`, user `sa`) with curl.
