---
name: wireframe-artifact
description: How the Klabis wireframe artifact is structured and how to add a page to it
metadata:
  type: reference
---

Wireframe artifact: https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx (claude-artifacts tools; made from the Migrated Design type, read its SKILL.md first).

- One app page = one `project/<Name> Page Wireframes.dc.html` + an entry in `project/compat.json` `pages` (`name` sets the menu label). Keep `report` unchanged.
- Page link: artifact URL + `#page-<file name without .dc.html, non-alphanumerics as ->`.
- Visual style to copy (Kalam font, `.dv-*` / `.wf-*` classes): the `<helmet>` block of `User list page Wireframe.dc.html`.
