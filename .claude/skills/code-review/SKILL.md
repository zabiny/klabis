---
name: code-review
description: This skill should be used whenever code in the Klabis project is reviewed — e.g. "review this", "code review before commit", "review the branch", "check the implementation of the OpenSpec change", or when an agent is asked to review changes. Lists the Klabis-specific review criteria (OpenSpec design alignment, test coverage, HATEOAS link rules, frontend HAL usage).
user-invocable: false
---

# Code review areas

## If reviewed code implements an OpenSpec change
- Alignment with the design decisions of the implemented change. Report any deviations or gaps.

## Every source code review
- Project best practices — load the `backend-patterns` skill for backend code and `hal-navigator-patterns` for frontend code
- Testing best practices
- Test coverage of new features; review tests of changed or removed parts for needed changes or tests that became unnecessary
- Dead or unused code
- KISS

# Additional criteria for infrastructure code

- No business logic in `..infrastructure..`: access rules, defaults, selection, loops over ports/repositories and transaction scripts belong in an application service or the domain.
- No time (`Clock`, `ApplicationClock`, `now()`) and no `@Application` class in infrastructure; category C real time is read in an application class.
- One port call per trigger (request, scheduled run, event); the port takes the viewer and returns a view. Access rules and defaults are resolved in the application.
- A new infrastructure class or package carries a hexagonal stereotype (`@PrimaryAdapter` / `@SecondaryAdapter`). Implementations of another module's port and data bootstraps live in `application`.
- Code listed in the frozen ArchUnit store is not a pattern to copy.

# Additional criteria for HATEOAS API

- A response containing the ID of another domain object must also contain a `_links` entry for that object.
  - Example: Event detail contains `coordinatorId` (a Member reference) → it must define the link via `klabisLinkTo` (rendering `_links.coordinator.href` in HAL+JSON).

# Additional criteria for Frontend code

- Linked data and actions come from the HAL response: follow `_links` hrefs (`useHalCollection`, `HalSubresourceProvider`, `useAuthorizedQuery`) and resolve actions through `HalFormButton` / `halResource()`. API URLs are never built by hand.
