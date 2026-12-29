## 1. Activation link request

- [x] 1.1 Write failing tests: requesting a link for an unknown login name and for an already active account returns the same neutral outcome as a non-matching e-mail and sends nothing
- [x] 1.2 Change `PasswordSetupServiceImpl.requestNewToken` to return the neutral outcome in both cases; remove the catch block in `PasswordSetupController` that hides the exception today
- [x] 1.3 Verify that the activation request page, its tests and the E2E scenarios contain no "already active" message
- [x] 1.4 Delete the unused `WELCOME` e-mail template, which states a 72-hour link validity

## 2. ORIS club key replace

- [x] 2.1 Write a failing controller test: while a key is held the state resource offers both `setClubKey` and `clearClubKey`
- [x] 2.2 Offer `setClubKey` in both states; update the template descriptions in `docs/openapi/spec/oris.yaml`
- [x] 2.3 Show the template as "Nahradit klíč" in the "Klíč klubu ORIS" section while a key is held; frontend test for both states

## 3. Specs and coordination

- [x] 3.1 Confirm the restyle change lists items 1, 5, 6, 8 and 9 as its frontend tasks
- [ ] 3.2 Run `openspec validate align-spec-contradictions` and the backend and frontend test suites
