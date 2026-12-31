# F04: frontend: hooks, contexts, api, utils

Line numbers are those of the reviewed version and may drift; the method name decides.

Paths below are under `frontend/src/`; prefix every path with `frontend/src/`. Ordered by value (slowest tests first).

## F04-C1

- **test:** frontend/src/contexts/HalRouteContext.test.tsx#"should show error message when subresource link not found" (709), "should display \"Subresource X wasn't found\" when link missing" (776), "should handle null parent resource gracefully" (802), "should handle undefined _links in parent resource" (823), "should handle empty string subresourceLinkName" (848)
- **asserts:** the subresource provider shows the not-found text when the parent has no such link.
- **problem:** cannot fail. HalSubresourceProvider renders `labels.errors.notFound` whenever `parentResource` is null, i.e. synchronously on first render while the parent is still loading, so `waitFor(getByText(notFound))` passes before the fetch resolves, also if the link existed. 776 has the same input as 709 (parent with only `self`, missing link).
- **target:** frontend/src/contexts/HalRouteContext.test.tsx
- **action:** rewrite (first await that the parent resource is loaded, e.g. probe outside the subresource provider, then assert; one it.each for missing link / no _links / empty name / null parent; drop 776)
- **why:** contexts/HalRouteContext.tsx `HalSubresourceProvider`: `parentResource?._links?.[name]` falsy -> `<div>{labels.errors.notFound}</div>`; `resourceData: data ?? null` before load. (The same code also shows "not found" to users during loading - worth a separate look.)

## F04-C2

- **test:** frontend/src/contexts/HalRouteContext.test.tsx#"should return context value when used within HalRouteProvider" (62), "should handle undefined data gracefully" (263), "should be null when no error" (290), "should handle refetch errors" (452, precondition only)
- **asserts:** data is defined / data is null / error is null after a fetch; refetch error surfaces.
- **problem:** the awaited condition is already true before the fetch: `resourceData` starts as null (so `toBeDefined()` and `toBeNull()` both pass immediately), `error` starts as null. 452 waits on `toBeDefined()` and so does not wait for the first load before queuing the refetch failure.
- **target:** frontend/src/contexts/HalRouteContext.test.tsx
- **action:** remove 62, 290 (duplicate of "should provide resourceData after successful fetch", 238); rewrite 263 (await queryState 'success'/'error' first); rewrite 452 (await `not.toBeNull()`)
- **why:** contexts/HalRouteContext.tsx context value: `resourceData: data ?? null`, `error: error instanceof Error ? error : null`.

## F04-C3

- **test:** frontend/src/contexts/HalRouteContext.test.tsx#"should provide refetch function" (415), "should provide context when initialized" (480), "should have all required properties" (539), "should have correct property types" (557), "should export HalSubresourceProvider as a component" (999), "should accept subresourceLinkName prop" (1004), "should accept children prop" (1035)
- **asserts:** context members and component props exist and have the declared types.
- **problem:** tests what the TypeScript compiler guarantees; 1004/1035 repeat "should render children when subresource link exists" (678) / "should fetch subresource data when link exists" (877).
- **target:** none
- **action:** remove (no replacement: compiler-checked shape; 1004/1035 duplicate of 877 in the same file)
- **why:** `HalRouteContextValue` and props are typed; behaviour of refetch is covered by "should refetch data when called" (428).

## F04-C4

- **test:** frontend/src/contexts/HalRouteContext.test.tsx#"should not fetch while authentication is still loading" (110), "should have isLoading true initially" (126) / "should have pending state while loading" (333), "should handle non-Error objects gracefully" (303), "should have error state when fetch fails" (401), "should have success state after loading" (388)
- **asserts:** same states as neighbouring tests with the same input.
- **problem:** duplicates inside one file. 110 = 345 (isAuthenticated false, isLoading true, no fetch). 126 = 333 (delayed response). 303 passes `new Error(...)`, not a non-Error, so it equals 277/401. 388 and 138 are the same successful load.
- **target:** frontend/src/contexts/HalRouteContext.test.tsx
- **action:** remove 110 (duplicate of 345), 303 (duplicate of 277 + 401), 126 (fold isLoading assert into 333), 401 (fold queryState into 277), 388 (fold queryState into 138)
- **why:** identical provider setup and fetch mock in each pair.

## F04-P1

- **test:** frontend/src/contexts/HalRouteContext.test.tsx#"returns the non-templated entry when self is an array with templated first" (575), "returns the single link object without regression (non-templated)" (611), "returns null when all entries in the array are templated" (626)
- **asserts:** getResourceLink picks the concrete link of a relation.
- **problem:** link selection is done by `halResource(data).link()`; already tested without provider and fetch. hook (provider) -> util.
- **target:** frontend/src/api/halResource.test.ts
- **action:** remove (duplicate of halResource.test.ts "returns the first non-templated link of an array relation" (138, templated first), "resolves a single link to its href" (127), "answers undefined when an array relation has no concrete link" (151)); keep 593 (non-templated first, not covered below) as the wiring test of getResourceLink
- **why:** contexts/HalRouteContext.tsx `getLink`: `halResource(data).link(linkName)` -> `{href}` or null.

## F04-C5

- **test:** frontend/src/hooks/useHalFormData.test.tsx#"should not fetch when target is undefined" (88), "should normalize target path and handle /api prefix differences" (113), "should return target data after successful OPTIONS probe + GET" (170), "should normalize target path before fetching" (186), "should handle full URL targets" (202), "should return currentResourceData when OPTIONS says GET is not allowed" (242), "should fire GET when OPTIONS Allow header includes GET" (258), "should NOT fire OPTIONS probe when shouldFetch is false" (295), "isLoadingTargetData should be true while OPTIONS is in flight" (307), "should set isLoadingTargetData to true during fetch" (324), "should set isLoadingTargetData to false after OPTIONS + GET complete" (338), "should set error when OPTIONS probe fails" (371), "should set isLoadingTargetData to false after OPTIONS probe error" (386), "should return currentResourceData as fallback when OPTIONS probe errors" (400), "should preserve OPTIONS error instance" (417), "should show error for HTTP 500 from OPTIONS probe" (470), "should pass correct query options to useAuthorizedQuery" (672), "should not enable query when shouldFetch is false" (701), "should handle template with empty properties array" (789)
- **asserts:** the same few flows (same resource -> no fetch; OPTIONS then GET; GET not allowed; probe in flight; probe error).
- **problem:** repeated tests of identical flows and inputs. 186/202 only assert `stringContaining('events/456')`, which the raw input already contains, so they cannot detect missing normalisation (covered by api/apiPath.test.ts).
- **target:** frontend/src/hooks/useHalFormData.test.tsx
- **action:** remove. Keepers: 88 -> 77 (add not-fetched assert); 113 -> 127; 295, 701, 789 -> 101; 170, 186, 202, 258, 338, 672 -> 143; 242 -> 223; 307, 324 -> 354; 371, 417 -> 808; 386, 400 -> 808 (fold isLoading and fallback asserts); 470 -> 276 (same ApiError(500))
- **why:** hooks/useHalFormData.ts has one `shouldFetch` branch, one probe and one gated GET; each keeper drives it with the same inputs (113/143 vs 127/186 differ only by `/api` prefix or origin, covered in apiPath.test.ts and utils/halFormsUtils.test.ts).

## F04-C6

- **test:** frontend/src/hooks/useHalFormData.test.tsx#"should provide refetchTargetData function" (488), "should return all required properties" (627), "should work correctly when template has properties field" (658)
- **asserts:** result has the declared members; formData is defined.
- **problem:** compiler-checked shape; `toBeDefined()` on formData also passes for null and any value.
- **target:** none
- **action:** remove (no replacement: compiler-checked; refetch behaviour is covered at 502)
- **why:** `UseHalFormDataReturn` types the result.

## F04-C7

- **test:** frontend/src/hooks/useAuthorizedFetch.test.ts#"should handle text responses when JSON parsing fails" (176), "should handle query errors" (199), "should pass custom headers to fetch" (221), "should allow custom staleTime" (243)
- **asserts:** error surfaces; headers are sent; fresh data is not refetched.
- **problem:** cannot fail for what they claim. 176: `expect(error).toBeDefined()` passes for the initial null. 199: only asserts that fetch was called. 221: never looks at the headers. 243: call count is checked synchronously, but authorizedFetch awaits getUser() before fetch, so a refetch could not be visible yet.
- **target:** frontend/src/hooks/useAuthorizedFetch.test.ts
- **action:** rewrite (assert ApiError instance; assert the header in the fetch call; await after the second mount); remove 199 (folded into the rewritten 176)
- **why:** hooks/useAuthorizedFetch.ts `useAuthorizedQuery`; api/authorizedFetch.ts `executeRequest`.

## F04-C8

- **test:** frontend/src/hooks/useAuthorizedFetch.test.ts#"should respect enabled flag" (234), "should transition from loading to loaded" (330), "should handle network errors during mutation" (479), "should call onSuccess callback after successful mutation" (525), "should transition from pending to idle" (605)
- **asserts:** same behaviour as another test with the same input.
- **problem:** in-file duplicates / react-query callback behaviour.
- **target:** frontend/src/hooks/useAuthorizedFetch.test.ts
- **action:** remove (234 = 131, same url and enabled:false; 330 = 142; 479 = 461, both a rejected Error on POST; 525 = 364 result + onSuccess arguments asserted at 626; 605 = 364)
- **why:** identical setup and assertions.

## F04-C9

- **test:** frontend/src/hooks/useHalFormOptions.test.ts#"should handle error when fetching link options" (268), "should handle non-ok response when fetching options" (287), "should handle response that is not JSON" (451)
- **asserts:** a failed options request yields an error and no options.
- **problem:** cannot fail: `expect(error).toBeDefined()` passes for the initial null and `options` is initially `[]`. 287 is not a non-ok response; it rejects with an Error exactly like 268.
- **target:** frontend/src/hooks/useHalFormOptions.test.ts
- **action:** rewrite 268 and 451 (`waitFor(error).not.toBeNull()`); remove 287 (duplicate of 268)
- **why:** hooks/useHalFormOptions.ts returns `error: linkOptions.error` (null until failure), `linkOptions.data ?? []`.

## F04-C10

- **test:** frontend/src/hooks/useHalFormOptions.test.ts#"should cache fetched options by URL" (306), "should transition from loading to loaded" (425), "should use React Query for request deduplication" (483)
- **asserts:** react-query caching/dedup; a link fetch goes loading -> options.
- **problem:** framework behaviour and a duplicate.
- **target:** frontend/src/hooks/useHalFormOptions.test.ts
- **action:** remove (425 duplicate of 235; 483 duplicate of useAuthorizedFetch.test.ts "should deduplicate simultaneous requests to same URL" (305); 306 framework cache, shared cache key covered by useAuthorizedFetch.test.ts 63)
- **why:** useHalFormOptions delegates fetching to useAuthorizedQuery.

## F04-C11

- **test:** frontend/src/hooks/useHalPageData.test.tsx#"should return false for isLoading when idle" (31), "should expose isLoading as boolean" (39), "should expose resourceData and error" (47), "should expose route members at top level" (54), "should expose queryState ..." (74), "should return null resourceData and null link when no resource is loaded" (85), "should accept a specific resource type" (96)
- **asserts:** the hook result has typed members; initial values are null.
- **problem:** compiler-checked shape; initial null passes at once; the real provider mounts with no AuthProvider and no fetch mock, so a real request to a relative URL is attempted.
- **target:** frontend/src/hooks/useHalPageData.test.tsx
- **action:** remove (no replacement: compiler-checked); keep "should return exactly the narrowed set of properties" (64); route data/loading behaviour is in contexts/HalRouteContext.test.tsx
- **why:** hooks/useHalPageData.ts only picks fields of useHalRoute().

## F04-P2

- **test:** frontend/src/hooks/useHalTableQuery.test.tsx#"yields empty items for a response with %s" (65-77, 3 rows)
- **asserts:** a response without _embedded (including old `content`/`data` shapes) gives no rows.
- **problem:** 'no _embedded' repeats the decoding test; the 'former content shape' / 'former data shape' rows assert removed formats stay ignored (forbidden by frontend-tests.md). table hook -> embeddedItems unit.
- **target:** frontend/src/hooks/useHalCollection.test.tsx
- **action:** remove (duplicate of useHalCollection.test.tsx "returns no items when the envelope has no _embedded block" (42); former-shape rows: no replacement, removed feature)
- **why:** hooks/useHalCollection.ts `embeddedItems`; useHalTableQuery passes its items through.

## F04-P3

- **test:** frontend/src/api/authorizedFetch.test.ts#"resolves %s to an origin-relative /api URL" rows 'raw absolute HAL href', 'templated HAL href', 'bare route path' (125-137)
- **asserts:** authorizedFetch maps HAL hrefs to /api URLs.
- **problem:** same inputs already tested on toApiHref. authorizedFetch -> util.
- **target:** frontend/src/api/apiPath.test.ts
- **action:** split (remove 3 rows, duplicates of apiPath.test.ts rows 'absolute URL with /api', 'template in query position', 'bare path'; keep the literal-query row and "prepends /api prefix" (116) as wiring)
- **why:** api/authorizedFetch.ts `resolveUrl`: `toApiHref(url)` for strings.

## F04-C12

- **test:** frontend/src/hooks/useRootNavigation.test.ts#"never turns the club key link into a menu item" (47), "assigns main section to account rel" (200); frontend/src/hooks/useDashboard.test.ts#"returns upcomingRegistrationsHref as undefined when link is absent" (89)
- **asserts:** same mapping as another test with the same input.
- **problem:** in-file duplicates.
- **target:** same files
- **action:** remove (47 duplicate of 79, root ['events','orisClubKey'] - move its rel list assert there; 200 duplicate of 349 which asserts section, label and href; 89 = 75, root with only self - merge the two asserts)
- **why:** pure mapping in useRootNavigation / useDashboard `toDashboardData`.

## F04-P4

- **test:** frontend/src/hooks/useIsAdmin.test.tsx#"does not turn the admin link into a menu item" (49)
- **asserts:** the admin rel is not a menu item.
- **problem:** tests useRootNavigation from the useIsAdmin file.
- **target:** frontend/src/hooks/useRootNavigation.test.ts ("non-menu rels", as one it.each with 57 and 67)
- **action:** move
- **why:** hooks/useRootNavigation.ts decides non-menu rels.

## F04-C13

- **test:** frontend/src/theme/ThemeContext.test.tsx#"should apply dark class to document.documentElement" (81), "should apply theme to document.documentElement" (129), "should persist theme changes to localStorage" (165)
- **asserts:** the theme class is applied; a change is saved.
- **problem:** 81/129 assert only that classList.add/remove was called, with any argument (pass for the wrong class). 165 is the same input and effect as "should save theme to localStorage" (117). Test 73 is also misnamed ("default to light" asserts dark).
- **target:** frontend/src/theme/ThemeContext.test.tsx
- **action:** rewrite 81/129 (`expect(document.documentElement).toHaveClass('dark')` / not); remove 165 (duplicate of 117)
- **why:** theme/ThemeContext.tsx `applyThemeToDOM`.

## F04-C14

- **test:** frontend/src/hooks/useRegistrationDialogData.test.tsx#(whole file, mock at 12-25)
- **asserts:** error propagation and dialog data derivation.
- **problem:** the module mock also replaces the data class ApiError with a hand-written class of an obsolete shape (responseStatus/responseBody/responseHeaders); `new ApiError(500)` is not what production throws.
- **target:** frontend/src/hooks/useRegistrationDialogData.test.tsx
- **action:** rewrite (mock only authorizedFetch, keep the real ApiError via importActual or import from api/apiError)
- **why:** api/apiError.ts `ApiError(status, details)`.

## F04-C15

- **test:** frontend/src/contexts/AuthContext2.test.tsx#"AuthProvider logout" (mock at 38-46)
- **asserts:** the registered endpoint is cleared before unsubscribe and signout.
- **problem:** mocks the app's own pwa/pushSubscriptionStore (a localStorage helper), not a boundary.
- **target:** frontend/src/contexts/AuthContext2.test.tsx
- **action:** rewrite (use the real store: setRegisteredEndpoint before logout, read getRegisteredEndpoint inside the unsubscribe stub and after logout)
- **why:** pwa/pushSubscriptionStore.ts is three localStorage calls; frontend-tests.md forbids mocking own utils.

## F04-C16

- **test:** frontend/src/hooks/useInlineCreate.test.tsx#"wraps the heading and the form in one spaced container" (105)
- **asserts:** heading and form sit in one container with class space-y-6.
- **problem:** queries DOM structure and a layout class (forbidden by frontend-tests.md); heading and form are covered by "shows the dialog title as heading and an empty form in the layout" (96).
- **target:** none
- **action:** remove (no replacement: visual spacing only)
- **why:** hooks/useInlineCreate.tsx `<div className="space-y-6">`.

## F04-P5

- **test:** frontend/src/hooks/usePasswordSetup.test.tsx#"describes %s in Czech" (70-78), rows token-already-used and invalid-token
- **asserts:** the exact Czech text of each token error type.
- **problem:** the hook calls describeError for any type without field errors; the texts are asserted per type at the util level. hook -> labels/describeError unit.
- **target:** frontend/src/localization/labels.test.ts
- **action:** split (keep the token-expired row as wiring; remove the other 2 rows, duplicates of labels.test.ts "has a fixed text for %s" (finance/users table) rows with the same types)
- **why:** hooks/usePasswordSetup.ts `setServerError(describeError(error))`.

## F04-C17

- **test:** frontend/src/localization/labels.test.ts#describe "labels" (13 tests, 5-115), "t()" (118), "getPermissionInfo()" (189-216, 6 tests)
- **asserts:** static dictionary entries equal the same literals.
- **problem:** re-states constants; no logic, fails only when a text is deliberately edited.
- **target:** none
- **action:** remove (no replacement: static data); keep getFieldLabel/getTemplateLabel/getEnumLabel, czechPlural and the errorTypes template tests
- **why:** localization/labels.ts `labels` object literal; `t()` and `getPermissionInfo` are one-line lookups.

## F04-C18

- **test:** frontend/src/utils/dateUtils.test.ts#"should handle day overflow (June 32 behavior)" (100), "should handle string input correctly" (215), "should always return a string" (221), "should use Czech locale format with dots as separators" (229), "should maintain consistent formatting across multiple calls" (235)
- **asserts:** formatDate returns a (the same) string.
- **problem:** 100 and 221 cannot fail (return type is string); 215/229 use input '2025-06-15' already asserted exactly at line 5; 235 compares a pure function with itself.
- **target:** frontend/src/utils/dateUtils.test.ts
- **action:** remove (duplicate of "should format ISO date string to Czech format" (5); 100/221 no replacement: tautology); fold the remaining formatDate cases into two it.each (valid -> text, invalid -> '-'), keeping every distinct input
- **why:** utils/dateUtils.ts `formatDate`.

## F04-C19

- **test:** frontend/src/api/hateoas.test.ts#"does not throw on a relative href (regression: \"Failed to construct URL\")" (22)
- **asserts:** parseHalHref accepts a relative href.
- **problem:** "resolves a relative HAL href against the current origin" (5) fails if it throws.
- **target:** frontend/src/api/hateoas.test.ts
- **action:** remove (duplicate of 5)
- **why:** api/hateoas.ts `new URL(href, window.location.origin)`.

## F04-C20

- **test:** frontend/src/utils/actionVariants.test.ts (5-27, 6 mapping tests); frontend/src/utils/halFormsUtils.test.ts (4-45, 11 tests); frontend/src/hooks/useTableSort.test.tsx (70-94, 4 invalid-storage tests); frontend/src/hooks/useHalFormGetAvailability.test.tsx (47-121 Allow header variants; 134-152 empty/undefined url); frontend/src/hooks/useHalFormOptions.test.ts (114-167 enum group per type)
- **asserts:** input -> output matrices.
- **problem:** matrices written as separate tests instead of one it.each.
- **target:** same files
- **action:** rewrite (it.each, all inputs kept)
- **why:** frontend-tests.md "Matrices are one it.each".
