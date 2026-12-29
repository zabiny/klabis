/**
 * Design Tokens for HalNavigator2 and UI Components
 * Centralized Tailwind CSS class definitions for consistent styling
 */

/**
 * Container and Section Styles
 */
export const containerStyles = {
    /** Default section container with border and background */
    section: 'mt-4 p-4 border rounded bg-surface',

    /** Inline form wrapper with border */
    inlineFormWrapper: 'border rounded-lg p-6',

    /** Loading state container */
    loadingContainer: 'flex items-center gap-2 p-4 bg-surface rounded',

    /** Main spacing container for form display */
    formContainer: 'space-y-4',

    /** Large spacing container for page layout */
    pageContainer: 'space-y-6',
}


/**
 * Layout and Spacing Styles
 */
export const layoutStyles = {
    /** Flex container for button groups */
    buttonGroup: 'flex flex-wrap gap-2',

    /** Flex container with spacing for form controls */
    formControls: 'flex gap-2 pt-1',

    /** Header row with space between items */
    headerRow: 'flex items-center justify-between mb-4',

    /** Content area with vertical spacing */
    verticalStack: 'space-y-2',
}


/**
 * Link Section Styles (HalLinksSection)
 */
export const linkSectionStyles = {
    /** Links section container */
    container: 'mt-4 p-4 border border-border rounded-lg bg-surface',

    /** Links heading */
    heading: 'text-base lg:text-base font-semibold mb-2',

    /** Button container */
    buttonContainer: 'flex flex-wrap gap-2',
}

/**
 * Forms Section Styles (HalFormsSection)
 */
export const formsSectionStyles = {
    /** Forms section container */
    container: 'mt-4 p-4 border border-border rounded-lg bg-surface',

    /** Forms heading */
    heading: 'text-base lg:text-base font-semibold mb-2',

    /** Button container */
    buttonContainer: 'flex flex-wrap gap-2',
}

/**
 * Error Display Styles
 */
export const errorStyles = {
    /** Error list item */
    listItem: 'ml-5 list-disc list-inside text-sm',

    /** Error validation message */
    validationMessage: 'text-sm',
}
