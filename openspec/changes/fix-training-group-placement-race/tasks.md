## 1. Placement survives a concurrent change of the group

- [ ] 1.1 Write a failing test: several members of the same age group are created at once with asynchronous listeners; all of them end up in the group and no event publication stays incomplete. Force the collision (e.g. with a barrier) so that the test fails reliably without the retry
- [ ] 1.2 Write a failing test for the initial placement: a group is created while another transaction changes it; all matching members without a group are placed
- [ ] 1.3 Enable the Spring Framework 7 retry (`@EnableResilientMethods`)
- [ ] 1.4 Put `@Retryable` (`org.springframework.resilience.annotation`) on the handler method of both listeners: retry only `OptimisticLockingFailureException`, limited `maxRetries`, short `delay` with `jitter`. Choose the number of retries for 8 competing threads (default executor pool). The retry must run inside the asynchronous call and outside the transaction of `@ApplicationModuleListener`, so that each attempt gets a new transaction; verify the aspect order by a test
- [ ] 1.5 Verify that a placement that needed a retry notifies the trainers exactly once
- [ ] 1.6 Verify that other exceptions are not retried and that after the last attempt the failure is logged and the event publication stays incomplete

## 2. A member is never placed into a second training group

- [ ] 2.1 Write a failing test: the event of a new member is delivered after the member was placed by hand into another training group; the member stays only there
- [ ] 2.2 Make the placement of a new member skip a member who already is a trainee of any training group

## 3. Documentation and verification

- [ ] 3.1 Correct the description of repeated event delivery in `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md`; describe the retry for listeners that change a shared aggregate
- [ ] 3.2 Run the whole backend test suite; existing tests pass without changed assertions
- [ ] 3.3 Start the application with `example-data`: the log contains no failed placement listener and every example member matching a training group is in one, unless they are its trainer
