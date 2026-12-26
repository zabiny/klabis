import type {KeyboardEvent, MouseEvent} from 'react'

const OWN_CONTROLS = 'a[href], button, input, select, textarea, label'

/**
 * Opens a row on click or Enter/Space, but leaves events of the controls inside the row to those controls.
 */
export const rowActivationProps = <T>(item: T, onRowClick?: (item: T) => void) => ({
    onClick: (e: MouseEvent<HTMLElement>) => {
        if ((e.target as Element).closest(OWN_CONTROLS)) return
        onRowClick?.(item)
    },
    onKeyDown: (e: KeyboardEvent<HTMLElement>) => {
        if (e.target !== e.currentTarget) return
        if ((e.key === 'Enter' || e.key === ' ') && onRowClick) {
            e.preventDefault()
            onRowClick(item)
        }
    },
    tabIndex: onRowClick ? 0 : -1,
})
