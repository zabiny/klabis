# HalNavigator2 - Komponenty pro customizované stránky

Tento dokument popisuje komponenty z `HalNavigator2` adresáře, které jsou určeny pro frontend vývojáře, kteří
implementují **customizované stránky bez GenericHalPage**.

## Obsah

1. [Architektura](#architektura)
2. [Úvod](#úvod)
3. [useHalPageData hook](#usehalpageddata-hook)
4. [Komponenty pro formuláře](#komponenty-pro-formuláře)
    - [HalFormButton](#1-halformbutton)
    - [useTemplateDialog](#2-usetemplatedialog)
    - [useInlineEditing](#3-useinlineediting)
    - [useInlineCreate](#4-useinlinecreate)
    - [HalFormsSection](#5-halformssection)
    - [HalFormDisplay](#6-halformdisplay)
    - [HalFormTemplateButton](#7-halformtemplatebutton)
5. [Komponenty pro navigaci](#komponenty-pro-navigaci)
6. [Komponenty pro tabulky](#komponenty-pro-tabulky)
7. [Praktické příklady](#praktické-příklady)
8. [Best practices](#best-practices)

---

## Architektura

Formulář HAL-FORMS šablony se zobrazuje buď v **modálním okně**, nebo **na místě obsahu stránky**. Neexistuje žádný
globální kontext ani wrapper kolem routes - každá stránka si formulář vyrenderuje sama.

| Kde se formulář zobrazí                                        | Mechanismus                                                |
|----------------------------------------------------------------|------------------------------------------------------------|
| Modal, šablona aktuálního resource                             | `<HalFormButton name="…"/>`                                |
| Modal, šablona jiného resource (řádek tabulky, embedded item)  | `useTemplateDialog()` + `halResource(item).template(name)` |
| Na místě read view detailu (úprava záznamu)                    | `useInlineEditing(resource, templateName, options?)`       |
| Na místě obsahu seznamu (vytvoření záznamu)                    | `useInlineCreate(resource, templateName, {layout, …})`     |

```mermaid
graph TB
    Resource["HAL resource"] --> HalResource["halResource(resource).template(name)\n→ HalTemplateAction | undefined"]
    HalResource --> Button["HalFormButton"]
    HalResource --> Dialog["useTemplateDialog"]
    HalResource --> Edit["useInlineEditing"]
    HalResource --> Create["useInlineCreate"]
    Button --> Dialog
    Dialog --> Modal["Modal + HalFormDisplay"]
    Edit --> Inline["InlineForm (hooks/inlineForm.tsx)\n→ HalFormDisplay"]
    Create --> Inline
```

**Pravidlo:** každé čtení šablony a každé odeslání formuláře jde přes `halResource()`, včetně kontrol existence.
`halResource(x).template(name)` vrací `undefined`, když server akci nenabízí (tlačítko se nevykreslí), a `href`,
kam se odesílá (`template.target`, jinak self link resource). `halResource(x).templates()` vrací všechny šablony.
Kód mimo `src/api/` nikdy nečte `_templates` (ani `!!resource._templates?.x`) a nikdy neodesílá přímo na
`template.target`. Hlídá to ESLint pravidlo `no-restricted-syntax` (mimo `src/api/`, testy a `__mocks__`).

---

## Úvod

HalNavigator2 poskytuje **nízkoúrovňové komponenty** pro práci s HAL (Hypertext Application Language) formuláři a linky
na **customizovaných stránkách**.

Na rozdíl od `GenericHalPage`, která automaticky generuje stránku z HAL metadat, customizované stránky mají svůj vlastní
layout a potřebují vybraným komponentám říci, která data zobrazit.

### Klíčová architektura

```
HalRouteProvider (v App.tsx)
  ↓
useHalPageData() - poskytuje resourceData, stav načítání a navigaci
  ↓
HalFormButton, HalFormsSection, HalLinksSection - komponenty
```

---

## useHalPageData hook

Tenký hook nad `useHalRoute`: vrací jen aktuální HAL resource, stav načítání a navigační pomocníky. Admin stav získej
přes `useIsAdmin()`, odkazy čti z typovaného `resourceData._links` (nebo přes `halResource().link(rel)`), šablony jen
přes `halResource()`.

### Signatura

```typescript
function useHalPageData<T = HalResponse>(): UseHalPageDataReturn<T>
```

Jako `T` předej vygenerovaný `*Resource` typ z `@/api` (např. `GetMemberResource`, `ListEventsResource`).

### UseHalPageDataReturn interface

```typescript
interface UseHalPageDataReturn<T = HalResponse> {
    resourceData: T | null;
    isLoading: boolean;
    error: Error | null;
    navigateToResource: (resource: HalEnvelope | Link, options?: { state?: unknown }) => void;
    getResourceLink: (linkName?: string) => Link | null;
    refetch: () => Promise<void>;
}
```

### Použití

```typescript
import {useHalPageData} from '../hooks/useHalPageData';
import type {GetEventResource} from '../api';

export const MyPage = () => {
    const {resourceData, isLoading, error} = useHalPageData<GetEventResource>();

    if (isLoading) return <Spinner/>;
    if (error) return <Alert severity="error">{error.message}</Alert>;

    return <h1>{resourceData?.name}</h1>;
};
```

### `refetch()`

Po odeslání formuláře přes `HalFormDisplay` se data obnovují automaticky (invalidace dotazů v mutaci). `refetch()` je
potřeba jen mimo mutace, např. v callbacku dokončení synchronizace nebo v `onChanged` komponenty, která mutaci
neprovádí přes `useAuthorizedMutation`.

---

## Komponenty pro formuláře

### 1. HalFormButton

Tlačítko pro šablonu **aktuálního** resource, které otevře formulář v modálním okně (přes `useTemplateDialog`).
Pokud `halResource(resourceData).template(name)` vrátí `undefined`, komponenta nevykreslí nic. Inline režim nemá -
props `modal`, `children` a `submitButtonLabel` neexistují; pro formulář na stránce použij `useInlineEditing` nebo
`useInlineCreate`.

#### Props

```typescript
interface HalFormButtonProps {
    name: string;                       // název šablony
    label?: string;                     // přepíše template.title / lokalizovaný label
    dialogTitle?: string;               // titulek dialogu
    fieldsFactory?: HalFormFieldFactory;
    navigateOnSuccess?: boolean;        // false = po POST + Location nenaviguje
    variant?: ButtonVariant;            // default 'primary'
    icon?: ReactNode;
    hideLabel?: boolean;                // jen ikona
    className?: string;
}
```

#### Příklad

```tsx
<HalFormButton name="createGroup" fieldsFactory={groupFormFieldsFactory}/>
```

Podrobnosti v [HalFormButton.md](./HalFormButton.md).

---

### 2. useTemplateDialog

Hook pro otevření libovolné akce (`HalTemplateAction`) v modálním okně - akce řádků tabulky, embedded položky,
výběr členů. Akci získáš přes `halResource(resource).template(name)`.

```tsx
const actionDialog = useTemplateDialog({size: 'md'});

const editAction = halResource(item).template('updateDiscipline');
{editAction && <RowActionButton icon={Pencil} label={editAction.label} onClick={() => actionDialog.open(editAction)}/>}

{actionDialog.dialog}   // vykresli jednou kdekoli na stránce
```

`open(action, overrides?)` s `undefined` akcí nic neudělá. `overrides` (`title`, `note`, `onSubmitSuccess`,
`successMessage`, `navigateOnSuccess`, `initialData`, `fieldsFactory`) platí jen pro jedno otevření.

---

### 3. useInlineEditing

`hooks/useInlineEditing.tsx` - úprava záznamu **na místě** na jeho detailní stránce. Hook vyřeší akci přes
`halResource()`, drží stav editace, nastaví tlačítko "Uložit změny", toast po uložení, ořízne payload na editovatelná
pole šablony a po uložení nikdy nenaviguje.

```typescript
const edit = useInlineEditing(resource, templateName, {
    formData,            // z čeho se formulář předvyplní (default resource; ponech `_links`)
    postprocessPayload,  // běží po oříznutí payloadu na editovatelná pole
    fieldsFactory,
    submitIcon,
    initialEditing,      // otevřít rovnou v editaci (např. "Upravit" z řádku seznamu)
    onClose,             // nahradí "zpět na read view" po zrušení i po uložení
});
// edit: {action, isEditing, start, cancel, isEditable(name), hasField(name), form(layout?)}
```

- `action === undefined` → server úpravu nenabízí, tlačítko "Upravit" nevykresluj.
- `form()` vrací formulář jen během editace, jinak `null`.
- `form(layout)` přijme vlastní rozložení (`InlineFormLayout`); šablona se pak obohatí o ostatní skalární pole
  resource jako read-only, takže layout může zobrazit i pole, která uživatel vidí, ale nemění. `hasField` pak
  odpovídá i pro ně.
- `isEditable(name)` - pole je v šabloně serveru a není `readOnly`.

```tsx
const edit = useInlineEditing(resourceData, 'editFeeType', {submitIcon: <Save className="w-4 h-4"/>});

{edit.action && !edit.isEditing && <Button onClick={edit.start}>{labels.buttons.edit}</Button>}
<SectionCard title={labels.sections.basicInfo}>
    {edit.isEditing ? edit.form() : <ReadView/>}
</SectionCard>
```

Vzor: `pages/membership-fees/MembershipFeeTypeDetailPage.tsx`; s vlastním layoutem `pages/events/EventDetailPage.tsx`
(`EventDetailEditForm.tsx`) a `pages/members/MemberDetailPage.tsx`.

---

### 4. useInlineCreate

`hooks/useInlineCreate.tsx` - vytvoření záznamu **na místě** obsahu stránky seznamu. Nad formulářem vykreslí
`PageHeader` s titulkem dialogu akce; po úspěchu se naviguje na nový resource jako obvykle.

```typescript
const create = useInlineCreate(resource, templateName, {layout, fieldsFactory?, submitButtonLabel?});
// create: {action, isOpen, open(request?), close, form()}
```

- `open({layout, onCancel})` - `layout` nahradí výchozí rozložení pro toto otevření, `onCancel` se zavolá jen po
  zrušení uživatelem, ne po úspěšném odeslání (převzetí registrace zákonným zástupcem,
  `pages/members/useTakeOverRegistration.ts`).
- Bez akce je `open()` no-op.

```tsx
const create = useInlineCreate(resourceData, 'createEvent', {
    layout: renderEventForm,
    fieldsFactory: eventFormFieldsFactory,
    submitButtonLabel: labels.eventForm.createSubmit,
});

if (create.isOpen) {
    return <div className="space-y-6">{create.form()}</div>;
}
// …v zobrazení seznamu:
{create.action && <Button onClick={() => create.open()}>{create.action.label}</Button>}
```

Vzor: `pages/events/EventsPage.tsx`, `pages/members/MembersPage.tsx`.

#### InlineFormLayout

Oba hooky stojí na privátním jádru `hooks/inlineForm.tsx`. Stránky z něj používají jen typ
`InlineFormLayout = (helpers: InlineFormHelpers) => ReactElement`; helpers obsahují `renderField`, `renderInput`,
`renderLabel` a navíc `hasField(name)` / `hasType(typeName)` nad šablonou, kterou formulář vykresluje. Speciální
názvy polí `'submit'` a `'cancel'` vykreslí tlačítka.

```tsx
const renderForm: InlineFormLayout = ({renderField, hasField}) => (
    <div className="space-y-4">
        {renderField('name')}
        {hasField('categoryId') && renderField('categoryId')}
        <div className="flex gap-2">{renderField('submit')}{renderField('cancel')}</div>
    </div>
);
```

---

### 5. HalFormsSection

Zobrazí **všechny dostupné šablony** resource jako tlačítka (`HalFormButton`), každé otevře formulář v modálním
okně. Šablony čte přes `halResource(resource).templates()`. Vrátí `null`, pokud resource žádnou šablonu nemá.
Prop `modal` ani `templates` nemá. Používá ji hlavně `GenericHalPage`.

```typescript
interface HalFormsSectionProps {
    /** HAL resource, jehož šablony se nabídnou. Default: resource aktuální stránky */
    resource?: object;
}
```

```tsx
<HalFormsSection/>                  // šablony aktuálního resource stránky
<HalFormsSection resource={item}/>  // šablony konkrétního resource
```

---

### 6. HalFormDisplay

Komponenta, která **skutečně vykresluje HAL Forms formulář**: načte předvyplněná data, odešle formulář a zobrazí
chyby. Modal kolem ní není.

Povinné props: `template`, `templateName`, `resourceData`, `onClose`. Volitelné: `href`, `resourceUrl`,
`onSubmitSuccess`, `onSubmitError`, `customLayout`, `fieldsFactory`, `postprocessPayload`, `successMessage`,
`submitButtonLabel`, `submitIcon`, `navigateOnSuccess`, `refineValidationSchema`, `reportSuccessAfterClose`.

Přímo ji **nepoužívej** - modální formuláře jdou přes `HalFormButton` / `useTemplateDialog`, formuláře na stránce
přes `useInlineEditing` / `useInlineCreate`. Výjimkou jsou dialogy s vlastním obsahem (registrační dialog).

---

### 7. HalFormTemplateButton

Čistě prezentační komponenta - **tlačítko pro šablonu** (label z `template.title` / lokalizace). Používají ji
`HalFormButton`, `HalFormsSection` a stránky, které otevírají akci vlastním handlerem:

```tsx
{create.action && (
    <HalFormTemplateButton
        template={create.action.template}
        templateName={create.action.name}
        onClick={() => create.open()}
    />
)}
```

---

## Komponenty pro navigaci

### 1. HalLinksSection

Komponenta, která zobrazuje **dostupné HAL linky** (akce, přechody).
Automaticky čte z `resourceData._links` když se `links` neposkytnou.
Automaticky naviguje přes React Router když se `onNavigate` neposkytne.

#### Props

```typescript
interface HalLinksSectionProps {
    /** Objekt linků z HAL resource data. Pokud se neposkytne, použije se resourceData._links */
    links?: Record<string, any>;

    /** Callback při kliknutí na link. Pokud se neposkytne, použije se useNavigate() */
    onNavigate?: (href: string) => void;
}
```

#### Chování

- Filtruje `self` linky (nezobrazuje je)
- Pro každý link vytvoří tlačítko
- Pokud je link pole, vytvoří tlačítko pro každý prvek
- Automaticky používá `resourceData._links` pokud se `links` neposkytnou
- Automaticky naviguje přes React Router pokud se `onNavigate` neposkytne
- Manuálně volá `onNavigate` s `href` když se poskytne a uživatel klikne

#### Příklady

**Příklad 1: Automatické - bez props (doporučeno)**

```typescript
import {HalLinksSection} from '../components/HalNavigator2/HalLinksSection';

export const MemberDetailsPage = () => {
    return (
        <div>
            <h1>Detail
    člena < /h1>
    {/* Automaticky čte z resourceData._links a naviguje přes React Router */
    }
    <HalLinksSection / >
    </div>
)
    ;
};
```

**Příklad 2: Manuální - s custom linky a handlerem**

```typescript
import {HalLinksSection} from '../components/HalNavigator2/HalLinksSection';
import {toRoutePath} from '../api/apiPath';
import {useNavigate} from 'react-router-dom';

export const CustomPage = () => {
    const navigate = useNavigate();

    const customLinks = {
        edit: {href: '/edit', title: 'Upravit'},
        delete: {href: '/delete'},
    };

    const handleNavigate = (href: string) => {
        const path = toRoutePath(href);
        navigate(path);
    };

    return (
        <div>
            <h1>Custom
    stránka < /h1>
    < HalLinksSection
    links = {customLinks}
    onNavigate = {handleNavigate}
    />
    < /div>
)
    ;
};
```

#### Co se zobrazí?

Pokud má resource tyto linky:

```json
{
  "_links": {
    "edit": {
      "href": "/members/123/edit",
      "title": "Edit Member"
    },
    "delete": {
      "href": "/members/123/delete"
    },
    "self": {
      "href": "/members/123"
    }
  }
}
```

`HalLinksSection` vytvoří dvě tlačítka:

- "Edit Member" (z `title`)
- "delete" (název linku)

---

## Komponenty pro tabulky

### 1. HalEmbeddedTable

Komponenta pro zobrazení HAL `_embedded` kolekce v tabulkovém formátu s automatickou paginací a řazením.

#### Props

```typescript
interface HalEmbeddedTableProps<T = any> {
    /** Callback když uživatel klikne na řádek */
    onRowClick?: (item: T) => void;

    /** Sloupec pro default řazení */
    defaultOrderBy?: string;

    /** Směr řazení (asc/desc) */
    defaultOrderDirection?: SortDirection;

    /** Zpráva když nejsou data */
    emptyMessage?: string;

    /** Definice sloupců (TableCell komponenty) */
    children: React.ReactNode;
}
```

#### Chování

- Automaticky načítá data z self linku aktuálního HAL resource
- Používá `useAuthorizedQuery` pro data fetching s React Query caching
- Zobrazuje páginaci s automatickými query parametry (`page`, `size`)
- Podporuje řazení sloupců (prostřednictvím `sort` query parametru)
- Volá `onRowClick` callback když uživatel klikne na řádek
- Zobrazuje custom zprávu když nejsou data
- Kolekci v `_embedded` odvozuje z jediného klíče obálky

#### Architektura

`HalEmbeddedTable` používá `KlabisTableWithQuery` (data loading wrapper) a `KlabisTable` (pure UI component):

```
HalEmbeddedTable
├─ Extrahuje self link z resourceData
└─ Renderuje KlabisTableWithQuery
   ├─ Fetch data z API (useAuthorizedQuery)
   ├─ Manages pagination/sort state
   └─ Renderuje KlabisTable (pure UI)
      ├─ Displays table rows
      ├─ Handles user interactions
      └─ Shows loading/error states
```

#### Příklad

```typescript
import {HalEmbeddedTable} from '../components/HalNavigator2/HalEmbeddedTable';
import {TableCell} from '../components/KlabisTable';
import {useNavigate} from 'react-router-dom';

interface Member {
    id: number;
    firstName: string;
    lastName: string;
    registrationNumber: string;
}

export const MembersPage = () => {
    const navigate = useNavigate();

    const handleRowClick = (member: Member) => {
        navigate(`/members/${member.id}`);
    };

    return (
        <div>
            <h1>Adresář
    členů < /h1>

    < HalEmbeddedTable<Member>
    defaultOrderBy = "lastName"
    defaultOrderDirection = "asc"
    onRowClick = {handleRowClick}
    >
    <TableCell column = "firstName"
    sortable > Jméno < /TableCell>
    < TableCell
    column = "lastName"
    sortable > Příjmení < /TableCell>
    < TableCell
    column = "registrationNumber" > Reg.číslo < /TableCell>
        < /HalEmbeddedTable>
        < /div>
)
    ;
};
```

#### Jak funguje

1. Hook `useHalRoute()` si vezme aktuální `resourceData`
2. `HalEmbeddedTable` extrahuje `self` link z `resourceData._links`
3. Předá link do `KlabisTableWithQuery`
4. `KlabisTableWithQuery` si vezme starosti o:
    - Data fetching z API (useAuthorizedQuery)
    - Pagination state management
    - Sort state management
    - Query parameter building (`page`, `size`, `sort`)
5. `KlabisTable` (pure UI) renderuje tabulku s daty

#### Kdy ji používat

- Potřebuješ zobrazit libovolnou `_embedded` kolekci
- Chceš páginaci a řazení
- Máš custom layout (ne `GenericHalPage`)

Příklady:

- `membersApiResponseList` → seznam členů
- `calendarItems` → seznam kalendářních položek
- `eventList` → seznam akcí
- `anyOtherCollection` → jakákoli jiná kolekce

#### Poznámka: Pure UI Component

Pokud potřebuješ tabulku bez automatického data fetchingu, můžeš použít `KlabisTable` přímo:

```typescript
import {KlabisTable} from '../components/KlabisTable';

// Spravuješ data a state sám
<KlabisTable
    data = {myData}
page = {pageInfo}
error = {error}
onSortChange = {(col, dir)
=>
handleSort(col, dir)
}
onPageChange = {(newPage)
=>
handlePageChange(newPage)
}
/>
```

---

## Praktické příklady

### Příklad 1: Detail s úpravou na místě a modálními akcemi

```tsx
const FeeTypeDetailContent = ({resourceData}: {resourceData: FeeTypeDetail}) => {
    const edit = useInlineEditing(resourceData, 'editFeeType');
    const deleteDialog = useTemplateDialog();
    const deleteAction = halResource(resourceData).template('deleteFeeType');

    return (
        <>
            <PageHeader
                title={resourceData.name}
                actions={!edit.isEditing && (
                    <>
                        {edit.action && <Button onClick={edit.start}>{labels.buttons.edit}</Button>}
                        {deleteAction && <Button onClick={() => deleteDialog.open(deleteAction)}>{deleteAction.label}</Button>}
                    </>
                )}
            />
            <SectionCard title={labels.sections.basicInfo}>
                {edit.isEditing ? edit.form() : <ReadView fee={resourceData}/>}
            </SectionCard>
            {deleteDialog.dialog}
        </>
    );
};

export const FeeTypeDetailPage = () => (
    <HalPageGate<FeeTypeDetail>>
        {(resourceData) => <FeeTypeDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
```

---

### Příklad 2: Vytvoření na místě na stránce seznamu

```tsx
const EventsPageContent = ({resourceData}: {resourceData: ListEventsResource}) => {
    const create = useInlineCreate(resourceData, 'createEvent', {layout: renderEventForm});

    if (create.isOpen) {
        return <div className="space-y-6">{create.form()}</div>;
    }

    return (
        <>
            {create.action && <Button onClick={() => create.open()}>{create.action.label}</Button>}
            <HalEmbeddedTable tableId="events" onRowClick={navigateToResource}>…</HalEmbeddedTable>
        </>
    );
};
```

Co se stane:

1. Uživatel vidí seznam a tlačítko (jen pokud server šablonu `createEvent` poslal)
2. Klikne → místo seznamu se zobrazí nadpis a formulář
3. Zrušení → zpět na seznam; úspěch → navigace na nově vytvořený resource

---

## Best practices

### ✅ DO - Dělej takhle

1. **Obal obsah stránky do `HalPageGate`** - řeší loading a error za tebe
2. **Akce zjišťuj přes `halResource()`** - `halResource(x).template(name)` / `.link(rel)`; `undefined` = akce není
   dostupná, tlačítko nevykresluj
3. **Modal:** `HalFormButton` (aktuální resource) nebo `useTemplateDialog` (jiný resource)
4. **Na místě:** `useInlineEditing` pro úpravu, `useInlineCreate` pro vytvoření
5. **`refetch()` volej jen mimo formuláře a mutace** (po formuláři se data obnoví sama)
6. **Používej `navigateToResource` nebo `useNavigate` + `toRoutePath` pro HAL linky**

---

### ❌ DON'T - Nedělej takhle

1. **Nečti `_templates` mimo `src/api/`** - ani pro kontrolu existence; ESLint to odmítne
2. **Neodesílej přímo na `template.target`** - použij `action.href` (má fallback na self link)
3. **Neskládej si `useState` + `HalFormDisplay` pro formulář na stránce** ani `Modal` + `HalFormDisplay` pro modal
4. **Neodvozuj z dat resource, zda akce smí být** - rozhoduje přítomnost šablony/linku
5. **Nepoužívej hardcoded HAL linky** - vždy jdi přes `_links`

---

## Shrnutí komponent

| Komponenta / hook       | Účel                                              | Použití                         |
|-------------------------|---------------------------------------------------|---------------------------------|
| `useHalPageData`        | Aktuální HAL resource, navigace, refetch          | Vždy v komponentách stránky     |
| `halResource`           | Akce (šablony, linky) libovolného resource        | Kontrola dostupnosti, odeslání  |
| `HalFormButton`         | Tlačítko + modal pro šablonu aktuálního resource  | Modal                           |
| `useTemplateDialog`     | Modal pro akci libovolného resource               | Akce řádků, embedded položky    |
| `useInlineEditing`      | Úprava záznamu na místě                           | Detailní stránky                |
| `useInlineCreate`       | Vytvoření záznamu na místě                        | Stránky seznamů                 |
| `HalFormsSection`       | Všechny dostupné šablony jako tlačítka            | Modal (`GenericHalPage`)        |
| `HalFormDisplay`        | Renderování formuláře                             | Interně; dialogy s vlastním obsahem |
| `HalLinksSection`       | Zobrazení dostupných akcí (HAL linky)             | Navigační akce                  |
| `HalEmbeddedTable`      | Tabulka z `_embedded` kolekce                     | Páginace + řazení               |

---

## Viz také

**Projekty:**

- `/frontend/src/contexts/HalRouteContext.tsx` - HalRoute context pro HAL data
- `/frontend/src/api/halResource.ts` - `halResource()`
- `/frontend/src/hooks/useInlineEditing.tsx`, `/frontend/src/hooks/useInlineCreate.tsx` - formuláře na stránce
- `/frontend/src/components/HalNavigator2/` - Všechny komponenty
- `.claude/skills/hal-navigator-patterns/` - vzory a kanonické stránky

**Specifikace:**

- [HAL specification](https://tools.ietf.org/html/draft-kelly-json-hal)
- [HAL Forms specification](http://mamund.com/hal-forms/)
