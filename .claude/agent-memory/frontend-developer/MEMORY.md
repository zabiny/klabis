# Frontend-developer memory

## Project

- [Self-contained registration dialog](project_self_contained_registration_dialog.md) — dialog input je jen Link|null, mode z affordancí přes useRegistrationDialogData, label noRegistrationAffordance, state-reset efekt na pole ne objekt
- [event-category-identity frontend iteration 2](project_event_category_identity_frontend.md) — no separate "Moje přihláška" component, orphaned category display pattern, hideEmptyColumns gotcha, openapi regen against live 8443 backend without touching docs/
- [sync status UI I1+I4](project_sync_status_ui.md) — generic HAL sub-resource indicator (I1) + manager overlay (I4); SYNC:MANAGE gating via _templates; shared SYNC_STATUS_MAP for icon/variant

## Feedback

- [TableCell column key collision](feedback_tablecell_key_collision.md) — two `<TableCell column="_links">` siblings trigger React duplicate-key warning; use unique column id like `_links-sync` since column is just a React key + sort field, dataRender does its own extraction
- [Modal close button scope](feedback_modal_close_button_scope.md) — Modal renders close button OUTSIDE children wrapper; use screen.getByTestId not within(overlay)
- [HalRouteProvider + useRootNavigation test setup](feedback_test_setup_hal_route_provider.md) — wrappers needed (Query/MemoryRouter/HalRoute; the HalForm provider and page layout no longer exist) + useRootNavigation mock for overlay-with-HalFormButton components
- [Mocking useAuthorizedQuery must apply select](feedback_mocking_useauthorizedquery_select.md) — honour select, but skip it for null data (TanStack never selects undefined; useHalCollection select reads .page)
- [Test runner filter and worktree setup](project_test_runner_and_worktree_setup.md) — one filter per test run; npm ci in tools/openapi-bundle first
- [Underscore columns hidden on mobile](feedback_underscore_columns_hidden_on_mobile.md) — CardView drops `_actions`; name the column differently if the action must work on mobile
- [Opacity classes on CSS-var colors](project_css_var_opacity_classes.md) — bg-success/20 emits nothing; use bg-*-bg / bg-*-subtle
- [DOM baseline for refactors](feedback_refactor_dom_baseline.md) — diff main innerHTML per role; vite child survives killing frontendPid
- [E2E ZBM9501 collision](project_e2e_registration_number_collision.md) — random birth year 1995 makes registerMember fail; rerun
- [Toast in page tests](feedback_toast_in_page_tests.md) — ToastProvider renders nothing; read useToast().toasts
- [App-level navigation tests](feedback_app_level_navigation_tests.md) — real App + mocked authorizedFetch + AuthContext value
- [UI barrel mocks](project_ui_barrel_mocks.md) — page tests mocking components/UI break on new barrel imports; import from the file
