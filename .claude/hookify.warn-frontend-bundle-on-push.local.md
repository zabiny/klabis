---
name: warn-frontend-bundle-on-push
enabled: true
event: bash
pattern: git\s+(-\S+\s+\S+\s+)*push\b
action: warn
---

**Push: zkontroluj frontend bundle**

Pokud commity určené k pushi mění zdrojáky `frontend/` (např. `frontend/src`), musí být jejich součástí i aktualizovaný bundle v `backend/src/main/resources/static`.

1. Ověř: `git diff --stat @{u}..HEAD -- frontend/src backend/src/main/resources/static`
2. Pokud se mění `frontend/src` a `static/` ne: `cd frontend && npm run publish-frontend-resources`, ověř `git status` (včetně `index.html`) a bundle zacommituj před pushem.

Pokud push frontend zdrojáky nemění, pokračuj bez úprav.
