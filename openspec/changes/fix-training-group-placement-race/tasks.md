## 1. Placement survives a concurrent change of the group

- [x] 1.1 Write a failing test: several members of the same age group are created at once; all of them end up in the group and no event publication stays incomplete. Publish the events from several threads, each in its own transaction; the synchronous test executor can then stay. Force the collision in the first round only (e.g. a barrier after the group is loaded), otherwise the repeated attempts would wait on it
- [x] 1.2 Write a failing test for the initial placement: a group is created while another transaction changes it; all matching members without a group are placed
- [x] 1.3 Enable the Spring Framework 7 retry (`@EnableResilientMethods`)
- [x] 1.4 Put `@Retryable` (`org.springframework.resilience.annotation`) on the handler method of both listeners: retry only `OptimisticLockingFailureException`, `maxRetries = 10`, `delay = 20`, `jitter = 100` (ms). With 8 competing threads (default executor pool) the last one needs up to 7 retries, and the queue can add more competitors. The retry must run inside the asynchronous call and outside the transaction of `@ApplicationModuleListener`, so that each attempt gets a new transaction; verify the order by a test
- [x] 1.5 Verify that a placement that needed a retry publishes `MemberPlacedInTrainingGroupEvent`, which notifies the trainers, exactly once
- [x] 1.6 Verify that other exceptions are not retried and that after the last attempt the failure is logged and the event publication stays incomplete

## 2. A member is never placed into a second training group

- [x] 2.1 Write a failing test: the event of a new member is delivered after the member was placed by hand into another training group; the member stays only there
- [x] 2.2 Make `TrainingGroupPlacementService.placeNewMember` skip a member who already is a trainee of any training group; use the groups it already loads. Correct the Javadoc of `TrainingGroupPlacementPort`, which says the member is placed into every matching group

## 3. Documentation and verification

- [x] 3.1 Correct the delivery of failed events in `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md` and `docs/developerManual/08-modules.html`: remove the 5-minute threshold and the cleanup after 7 days, which are not configured, and state that with the in-memory database a restart loses incomplete events. Describe the retry for listeners that change a shared aggregate, including the INFO line Spring Modulith logs for every failed attempt
- [x] 3.2 Run the whole backend test suite; existing tests pass without changed assertions
- [x] 3.3 Start the application with `example-data`: the log contains no ERROR from a placement listener, no placement event stays incomplete, and every example member matching a training group is in one, unless they are its trainer. INFO lines (DEBUG with the `debug` profile) about failed attempts that were repeated are expected
