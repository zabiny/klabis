---
name: self-contained-registration-dialog
description: EventRegistrationDialog bere jen Link|null; mode/šablonu odvozuje z affordancí reprezentace přes useRegistrationDialogData; nový label noRegistrationAffordance
metadata:
  type: project
---

Frontend slice openspec změny `self-contained-registration-dialog` (implementováno 2026-09-02): `EventRegistrationDialog` přijímá jediný datový vstup `registration: Link | null` (null = zavřeno). Hook `useRegistrationDialogData` zřetězuje GET registrace → `_links.event` → GET eventu; mode = `_templates.registerForEvent` ⇒ 'new', jinak `editRegistration` ⇒ 'edit', jinak error Alert bez submitu.

**Why:** Volající (detail, seznam, dashboard) nesmí vědět nic o registračním formuláři; režim řídí hypermediální affordance, ne prop volajícího. Vyžaduje backend prefill s `registerForEvent` (již hotové).

**How to apply:**
- Chybějící affordance → `labels.events.registrationModal.noRegistrationAffordance`; `prefillLoadError` jen pro fetch chyby.
- Od simplify-frontend-components (2026-12-23): dialog se mountuje jen když je otevřený (`{target && <... key={target.href}/>}`), prop `registration: Link`, žádné reset efekty. Obsah je rozdělen na RegistrationForm / ReadOnlyRegistration / UnregisterConfirmation / ExcuseForm.
- Zavření během requestu: `HalFormDisplay reportSuccessAfterClose` (přes `useAuthorizedMutation({onResponse})`), protože callbacky `mutate` po unmountu zmizí; `mutateAsync` by rozbil testy, které mockují jen `mutate`.
- Testovací idiom: `vi.mock('<rel>/api/authorizedFetch')` + dispatch na URL pro GETy a na `options?.method` pro zápisy.
