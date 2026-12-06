## 1. Membership suspension module and member detail

- [x] 1.1 Red: `useMembershipSuspension.test.tsx` — `open` shows the suspension form with the guardian note; a 409 shows the warning and the whole-group confirmation names the member passed to `open`; a successful submit shows no warning (design D5)
- [x] 1.2 Green: `pages/members/useMembershipSuspension.tsx` with `{open(suspendAction, member), dialog}` owning the form dialog, the warning state and `SuspensionWarningDialog` (design D1, D2)
- [x] 1.3 Name passed at `open`: remove `startSuspension` and the `nextMemberName` ref from the warning-state logic; adapt its tests (design D3)
- [x] 1.4 `MemberDetailPage` switches to the module; its own `suspendDialog`, `SuspensionWarningDialog` and `SuspendFormNote` usage are removed; the guardian-note page test moves to the module test, one wiring test stays (design D5)
- [x] 1.5 Verify: frontend tests for `pages/members` green, `npm run build` passes

## 2. Member list

- [x] 2.1 `MembersPage` switches to the module; suspension leaves the shared `actionDialog` (resume and other row actions stay); `SuspendFormNote` stops being exported (design D2, D4)
- [x] 2.2 `MembersPage.test.tsx`: guardian-note test removed (covered by the module test), row-action tests adjusted, one wiring test that the suspend button opens the suspension form
- [x] 2.3 Verify: frontend tests for `pages/members` green, `npm run build` passes

## 3. Verification

- [ ] 3.1 Full frontend test suite green and `npm run build` passes
- [ ] 3.2 E2E: suspension scenarios in `members.feature` against the local instance
- [ ] 3.3 Code review (Klabis `code-review` skill) before the final commit
