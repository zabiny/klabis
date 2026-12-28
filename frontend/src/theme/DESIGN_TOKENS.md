# Design Tokens

Design tokens are centralized, reusable Tailwind CSS class definitions that ensure consistent styling across the
application.

## Overview

Instead of hardcoding Tailwind classes in components, import and use design tokens from `designTokens.ts`. This
provides:

- **Consistency**: Same styling patterns across all components
- **Maintainability**: Change styling in one place, affects all components
- **Scalability**: Easy to theme the application
- **DRY Principle**: Eliminates duplicate class definitions

## Colour, type and size tokens

The values are CSS variables of Klabis Design System 2.0: neutrals and status colours in `src/index.css` (light `:root`,
dark `.dark`), club colours in `src/theme/brand.css`. `tailwind.config.ts` exposes them under the same names.

| Use | Tokens |
|---|---|
| Backgrounds | `bg`, `surface`, `surface-sunken`, `surface-hover`, `overlay` |
| Text | `text`, `text-muted`, `link` |
| Borders and focus | `border`, `border-strong` (form controls), `focus-ring` |
| Club | `brand` (decoration only), `primary`, `primary-hover`, `primary-subtle`, `primary-subtle-text`, `on-primary` |
| Status | `success`, `warning`, `danger`, `info`, each with `-subtle`; `on-danger` |

Other utilities: radius `rounded-sm|md|lg|xl|full`, `shadow-sm|md|lg`, `h-control-sm|md|lg` (also `min-h-`), and `num`
(tabular numerals for amounts, dates and registration numbers). Spacing is Tailwind's default 4 px scale.

The old names (`bg-base`, `text-primary`, `accent`, `error`, …) are temporary aliases in `tailwind.config.ts`; do not
use them in new code. `colorContrast.test.ts` checks the token pairs in both modes.

## Available Tokens

### Container Styles (`containerStyles`)

```typescript
import {containerStyles} from '../../theme/designTokens'

// Default section container with border and background
<div className = {containerStyles.section} >
...
</div>

// Inline form wrapper with border
< div
className = {containerStyles.inlineFormWrapper} >
...
</div>

// Loading state container
< div
className = {containerStyles.loadingContainer} >
...
</div>

// Main spacing container for form display
< div
className = {containerStyles.formContainer} >
...
</div>

// Large spacing container for page layout
< div
className = {containerStyles.pageContainer} >
...
</div>
```

### Layout Styles (`layoutStyles`)

```typescript
import {layoutStyles} from '../../theme/designTokens'

// Flex container for button groups
<div className = {layoutStyles.buttonGroup} >
...
</div>

// Flex container with spacing for form controls
< div
className = {layoutStyles.formControls} >
...
</div>

// Header row with space between items
< div
className = {layoutStyles.headerRow} >
...
</div>

// Content area with vertical spacing
< div
className = {layoutStyles.verticalStack} >
...
</div>
```

### Link Section Styles (`linkSectionStyles`)

Used by `HalLinksSection` component:

```typescript
// Links section container
<div className = {linkSectionStyles.container} >
...
</div>

// Links heading
< h3
className = {linkSectionStyles.heading} > Available
Actions < /h3>

// Button container
< div
className = {linkSectionStyles.buttonContainer} >
...
</div>

// Individual link buttons have no token, they are the shared Button component
<Button variant="primary" size="sm">Next</Button>
```

### Forms Section Styles (`formsSectionStyles`)

Used by `HalFormsSection` component:

```typescript
// Forms section container
<div className = {formsSectionStyles.container} >
...
</div>

// Forms heading
< h3
className = {formsSectionStyles.heading} > Available
Forms < /h3>

// Button container
< div
className = {formsSectionStyles.buttonContainer} >
...
</div>
```

### Error Display Styles (`errorStyles`)

Used by `ErrorDisplay` component:

```typescript
// Error list item
<ul className = {errorStyles.listItem} >
...
</ul>

// Error validation message
< p
className = {errorStyles.validationMessage} >
...
</p>
```

## Adding New Tokens

To add new design tokens:

1. Open `src/theme/designTokens.ts`
2. Create a new object for the category or add to an existing one
3. Document the token with JSDoc comments
4. Export the new token group if needed

Example:

```typescript
export const newStyles = {
    /** Description of this style */
    styleName: 'tailwind-classes here',
}
```

## Updating Existing Tokens

1. Edit the token definition in `designTokens.ts`
2. The change automatically applies to all components using that token
3. No component changes needed (unless the token grouping changes)

Example modification:

```typescript
// Before
heading: 'font-semibold mb-2'

// After
heading: 'font-semibold text-lg mb-2'
```

## Best Practices

1. **Use tokens consistently**: Prefer tokens over hardcoded classes
2. **Group related styles**: Keep similar styles in the same object
3. **Document tokens**: Add comments explaining when to use each token
4. **Keep tokens simple**: Don't create a token for everything, only reused patterns
5. **Naming**: Use clear, descriptive names (e.g., `validationMessage`, not `msg1`)

## Migration Guide

If you have hardcoded Tailwind classes that should be tokens:

**Before:**

```typescript
<div className = "mt-4 p-4 border rounded bg-blue-50 dark:bg-blue-900" >
<h3 className = "font-semibold mb-2" > Actions < /h3>
    < /div>
```

**After:**

```typescript
import {linkSectionStyles} from '../../theme/designTokens'

<div className = {linkSectionStyles.container} >
<h3 className = {linkSectionStyles.heading} > Actions < /h3>
    < /div>
```

## Component Usage Examples

### HalLinksSection

```typescript
import {linkSectionStyles} from '../../theme/designTokens'

export function HalLinksSection() {
    return (
        <div className = {linkSectionStyles.container} >
        <h3 className = {linkSectionStyles.heading} > Available
    Links < /h3>
    < div
    className = {linkSectionStyles.buttonContainer} >
    <Button variant="primary" size="sm">Link</Button>
        < /div>
        < /div>
)
}
```

### ErrorDisplay

```typescript
import {layoutStyles, errorStyles} from '../../theme/designTokens'

export function ErrorDisplay({error, onRetry, onCancel}) {
    return (
        <div className = {layoutStyles.verticalStack} >
            <p>{error.message} < /p>
    {
        error.validationErrors && (
            <ul className = {errorStyles.listItem} >
                {/* validation errors */}
                < /ul>
        )
    }
        < /div>
)
}
```
