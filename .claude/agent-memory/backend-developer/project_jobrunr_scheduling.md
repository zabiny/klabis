---
name: jobrunr-scheduling
description: JobRunr/@ScheduledJob pitfalls - public request handler, nested @Configuration in contract test, server off in all tests
metadata:
  type: project
---

`common.scheduling` (ADR-021, how to add a job: backend-patterns `domain-events.md`).

- A JobRunr `JobRequestHandler` must be a public class, otherwise every run fails with IllegalAccessException and, with retries 0, tests only see "nothing ran".
- `@SpringBootTest(classes = X.class)` with a `@TestConfiguration` X still boots `KlabisApplication`; use `@Configuration(proxyBeanMethods = false)` to get a small context.
- `src/test/resources/application.properties` disables the background job server for all tests (some activate only `oris`, not `test`).

Spring scheduling stays enabled even without our `@EnableScheduling`: `spring-modulith-moments` (pulled in by `spring-modulith-starter-core`) has its own on `MomentsAutoConfiguration`. A stray `@Scheduled` would therefore still run; only the ArchUnit rule in `LayerArchitectureTest` keeps it out.

JobRunr copies the MDC of the enqueuing thread into the job, so `ScheduledJobRequestHandler` clears it (not a leak from [[mdc-user-id-leak]]). On Java 21 the worker count only holds with `thread-type: PlatformThreads`.
