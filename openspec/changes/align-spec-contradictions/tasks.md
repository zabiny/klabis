## 1. Activation link request

- [ ] 1.1 Write failing tests: requesting a link for an unknown login name and for an already active account returns the same neutral outcome as a non-matching e-mail and sends nothing
- [ ] 1.2 Change `PasswordSetupServiceImpl.requestNewToken` to return the neutral outcome in both cases
- [ ] 1.3 Remove the "already active" message from the activation request page and its tests; update E2E scenarios that expect it

## 2. ORIS club key replace

- [ ] 2.1 Write a failing controller test: while a key is held the state resource offers both `setClubKey` and `clearClubKey`
- [ ] 2.2 Offer `setClubKey` in both states; update the template descriptions in `docs/openapi/spec/oris.yaml`
- [ ] 2.3 Show the template as "Nahradit klíč" in the "Klíč klubu ORIS" section while a key is held; frontend test for both states

## 3. Specs and coordination

- [ ] 3.1 Confirm the restyle change lists items 1, 5, 6, 8 and 9 as its frontend tasks
- [ ] 3.2 Run `openspec validate align-spec-contradictions` and the backend and frontend test suites
