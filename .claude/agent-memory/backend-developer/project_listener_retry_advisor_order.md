---
name: listener-retry-advisor-order
description: "@Retryable on @ApplicationModuleListener: advisor order, publication state and how to test it"
metadata:
  type: project
---

`@Retryable` (Spring 7, `@EnableResilientMethods`) on an `@ApplicationModuleListener` yields `@Async` -> retry -> Modulith completion advisor -> transaction -> handler.

**Why:** each attempt gets a new transaction, and the completion advisor runs per attempt (FAILED + INFO line, then COMPLETED on success).

**How to apply:** nothing to configure. With the SyncTaskExecutor of `TestApplicationConfiguration` the order is still testable (void `@Async` swallows exceptions, so a retry outside it would never fire); final failure is logged by the async uncaught handler. See `TrainingGroupPlacementConcurrencyIntegrationTest`.
