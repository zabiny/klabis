# HalFormButton Component

Komponenta pro zobrazení tlačítka HAL Forms šablony **aktuálního resource**, které otevře formulář v modálním okně.
Inline režim nemá: úpravu záznamu na místě řeší `useInlineEditing`, vytvoření záznamu na místě `useInlineCreate`
(viz [COMPONENTS.md](./COMPONENTS.md)).

## Použití

```tsx
import {HalFormButton} from './components/HalNavigator2/HalFormButton';

function MyComponent() {
  return (
    <div>
      <h1>Akce</h1>
      {/* Každé tlačítko se zobrazí jen tehdy, když resource šablonu má, a otevře formulář v modalu */}
      <HalFormButton name="create" />
      <HalFormButton name="edit" icon={<Pencil className="w-4 h-4"/>} variant="secondary" />
    </div>
  );
}
```

## Props

| Prop                | Type                  | Popis                                                                 |
|---------------------|-----------------------|-----------------------------------------------------------------------|
| `name`              | `string`              | Název HAL Forms šablony aktuálního resource                           |
| `label`             | `string`              | Přepíše label z `template.title` / lokalizace                         |
| `dialogTitle`       | `string`              | Titulek dialogu (přepíše `template.title`)                            |
| `fieldsFactory`     | `HalFormFieldFactory` | Vlastní vykreslení jednotlivých polí                                  |
| `navigateOnSuccess` | `boolean`             | `false` potlačí navigaci po POST + `Location`                         |
| `variant`           | `ButtonVariant`       | Varianta tlačítka, default `primary`                                  |
| `icon`              | `ReactNode`           | Ikona před labelem                                                    |
| `hideLabel`         | `boolean`             | Jen ikona bez textu                                                   |
| `className`         | `string`              | Další CSS třídy tlačítka                                              |

Props `modal`, `children` ani `submitButtonLabel` neexistují.

## Funkce

- **Kontrola existence šablony**: akci vyřeší přes `halResource(resourceData).template(name)`. Pokud vrátí
  `undefined` (server akci nenabízí), komponenta nic nevyrenderuje.
- **Konzistentní styling**: používá sdílenou komponentu `HalFormTemplateButton`.
- **Modal**: dialog otevírá lokálně přes `useTemplateDialog`, sám si ho vykresluje, takže dialog vidí resource
  nejbližšího `HalRouteProvider`.
- **Target data fetching a submit**: formulář (`HalFormDisplay`) načte předvyplněná data z `href` akce a odešle na
  něj metodou z `template.method`. `href` je `template.target`, jinak self link resource.
- **Po úspěchu**: invaliduje cache dotazů, obnoví data stránky a zavře modal.
- **Error handling**: chyby načtení i odeslání (včetně validačních chyb polí) se zobrazí v modalu, modal zůstane
  otevřený.

## Kontext závislosti

Komponenta musí být použita uvnitř:

- `HalRouteProvider` - poskytuje aktuální resource data
- `QueryClientProvider` - pro React Query cache
- `BrowserRouter` nebo jiný router provider - pro navigaci po vytvoření resource

## Příklad v existující aplikaci

```tsx
function GroupsPage() {
  return (
    <div>
      <h1>Skupiny</h1>
      <HalFormButton name="createGroup" fieldsFactory={groupFormFieldsFactory} />
    </div>
  );
}
```

Šablonu jiného resource (řádek tabulky, embedded položka) otevři přes `useTemplateDialog` +
`halResource(item).template(name)`.

### Příklad HAL Forms template ze serveru

```json
{
  "_templates": {
    "edit": {
      "title": "Upravit člena",
      "method": "PATCH",
      "target": "/api/members/123",
      "properties": [
        { "name": "firstName", "prompt": "Jméno", "required": true },
        { "name": "lastName", "prompt": "Příjmení", "required": true }
      ]
    }
  }
}
```

Když uživatel klikne na `<HalFormButton name="edit" />`:

1. Otevře se modal s formulářem
2. Uživatel vyplní jméno a příjmení
3. Po kliknutí na "Odeslat" se data pošlou jako PATCH na `/api/members/123`
4. Po úspěchu se zavře modal a data člena se aktualizují

## Související komponenty

- `useTemplateDialog` - modal pro akci libovolného resource
- `useInlineEditing` / `useInlineCreate` - formulář na místě obsahu stránky
- `HalFormsSection` - zobrazí všechny dostupné šablony jako `HalFormButton`
- `HalFormTemplateButton` - sdílený prezentační komponent pro tlačítka šablon
- `HalFormsForm` - samotný formulář pro HAL Forms
