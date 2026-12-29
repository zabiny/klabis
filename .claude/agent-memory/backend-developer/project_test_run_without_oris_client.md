---
name: test-run-without-oris-client
description: Running backend tests when private oris-client 401s or Maven Central 429s, and why tests show as SKIPPED
metadata:
  type: project
---

Seen 2026-12-28 in a cloud container: `GITLAB_ZBM_TOKEN` got 401 for `com.dpolach.api:oris-client`, Maven Central answered 429, Gradle wrapper download blocked.

**Why:** the full compile is impossible without oris-client, so only tests of code not touching ORIS can run.

**How to apply:** check whether the token works first. If not, use a throwaway init script (`/opt/gradle/bin/gradle -I`, never committed): Maven Central mirror `maven-central.storage-download.googleapis.com`, exclude group `com.dpolach.api`, restrict `compileJava` to needed packages (exclude `**/orissync/**`, `OrisRankingOptionsAdapter`) with `sourcepath`, restrict `compileTestJava` to the test classes plus `*Extension.java`. Tell the caller the run was partial.

Spring Modulith may mark unaffected tests SKIPPED while the build succeeds; set test system property `spring.modulith.test.skip-optimizations=true` and check the XML counts.
