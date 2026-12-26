# Design

## Context

The application uses `BrowserRouter`. Pages navigate in many ways (`Link`, `navigate`, `navigateToResource`, table rows, redirects after a form), so the origin cannot depend on every caller passing it. Pages have no common title mechanism: each renders its own `<h1>`, some none.

## Goals / Non-Goals

**Goals:**
- One place that knows the origin; existing navigation calls stay as they are.
- One `BackLink` component for all pages.

**Non-Goals:**
- Back links on pages without one today (calendar item, registration management, legal guardian, member account).
- Remembering the origin across a page reload.
- Restoring the scroll position.
- Changing where the user lands after deleting a record.

## Decisions

### D1: Origin is derived from location changes

`NavigationOriginProvider` in `Layout` watches the location and the navigation type and keeps one entry per history position (`location.key`): `path` (with query), `title`, `origin` (another entry or none).

| Navigation | Entry of the new position |
|---|---|
| New path | origin = entry being left |
| Same path, different query (filter, tab, month) | same origin and title, new path |
| Replace | takes over the origin of the replaced entry |
| Browser back or forward | the entry stored for that position |
| Back link | the origin entry itself, with its own origin |
| Main menu, user name in the page header | no origin |

The transition is a pure function, applied as a state adjustment during render, so no page is shown with a stale link and StrictMode is safe. The back link and the main menu mark their navigation in the location state, which distinguishes them from an ordinary link to the same page. The mark of the main menu wins over the rule for the same path.

*Alternatives:* passing the origin in the location state of every link: over 20 places, easy to forget. `navigate(-1)`: unknown name, and it can leave the application.

### D2: Pages announce their title

Pages call `usePageTitle(title)`, which stores the title in the current entry. A page without a title (error page, redirect, page still loading) is never an origin; the next page takes over its origin.

*Alternative:* reading the text of `<h1>`: depends on markup, and the calendar heading is a month, not "Kalendář".

### D3: `BackLink` with a parent

`<BackLink parent={{path, title}}/>` renders the origin, or the parent when there is none. Texts come from existing labels (`labels.sections`, `labels.nav`). The parent of a fee group is its `sourceType` link, named "Typ členského příspěvku", because the resource does not carry the name of the type; without the link the parent is the membership fees page. The labels `backToList` and `backToMember` are removed.

### D4: The origin is kept in memory only

After a reload the page falls back to its parent. Keeping entries in `sessionStorage` would preserve names of records in the browser and bring stale data for little benefit.

### UI wireframes

None: the link keeps its place and look, only its text and target change.

## Glossary

- **Origin**: the page from which the user opened the current one.
- **Parent page**: the fixed page the back link leads to when there is no origin.

## Risks / Trade-offs

- [A new page forgets `usePageTitle`] → it is skipped as an origin, the link still leads to a valid earlier page. The rule is added to the frontend patterns.
- [The origin was deleted or is no longer accessible] → the usual error page is shown; the main menu remains available.
- [Long record names on mobile] → the link is shortened to one line.
- [Two texts for one place, by origin] → intended; the arrow and position stay the same.
