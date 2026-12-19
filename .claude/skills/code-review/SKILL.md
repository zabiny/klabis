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

Rules: ADR-017 and `backend-patterns` (`rest-controller.md`, `domain-events.md`, `jdbc-adapter.md`). Flag:
- business logic in `..infrastructure..` (access rules, business defaults, selection, loops, saves) or time (`Clock`, `ApplicationClock`, `now()`);
- a listener or scheduled job doing more than one primary-port call;
- a new infrastructure class without a hexagonal stereotype, or an `@Application` class there.

# Additional criteria for HATEOAS API

- A response containing the ID of another domain object must also contain a `_links` entry for that object.
  - Example: Event detail contains `coordinatorId` (a Member reference) → it must define the link via `klabisLinkTo` (rendering `_links.coordinator.href` in HAL+JSON).

# Additional criteria for Frontend code

- Linked data and actions come from the HAL response: follow `_links` hrefs (`useHalCollection`, `HalSubresourceProvider`, `useAuthorizedQuery`) and resolve actions through `HalFormButton` / `halResource()`. API URLs are never built by hand.
- The generic HAL+FORMS framework (`components/HalNavigator2/`) stays resource-agnostic: field behaviour (constraints, visibility, encoding) comes from the template or from the feature component that renders the field, never from resource field names written into the framework. Imports from feature code are already blocked by ESLint; this criterion covers field-name literals.
