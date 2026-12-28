/** Look shared by every text-like form control. */
export const controlClasses = 'w-full rounded-md border border-border-strong bg-surface font-normal text-text ' +
    'placeholder:text-text-muted hover:border-text-muted transition-colors duration-fast ' +
    'focus:outline-none focus:border-focus-ring focus:ring-2 focus:ring-focus-ring ' +
    'disabled:cursor-not-allowed disabled:bg-surface-sunken disabled:text-text-muted'

export const controlSizeClasses = {
    default: 'min-h-control-md px-3 py-2 text-base',
    compact: 'min-h-control-sm px-2.5 py-1 text-sm',
}

export const invalidControlClasses = 'border-danger hover:border-danger'

export const checkboxClasses = 'h-5 w-5 flex-shrink-0 cursor-pointer border-[1.5px] border-border-strong bg-surface text-primary ' +
    'focus:ring-2 focus:ring-focus-ring focus:ring-offset-2 focus:ring-offset-surface ' +
    'disabled:cursor-not-allowed disabled:opacity-50'
