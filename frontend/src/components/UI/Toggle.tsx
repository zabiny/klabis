export const Toggle = ({checked, onChange, disabled, label}: { checked: boolean; onChange: () => void; disabled: boolean; label: string }) => (
    <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-label={label}
        onClick={onChange}
        disabled={disabled}
        className={`relative inline-flex h-6 w-10 flex-shrink-0 rounded-full border-[3px] border-transparent transition-colors duration-200 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus-ring disabled:opacity-50 disabled:cursor-not-allowed ${
            checked ? 'bg-primary hover:bg-primary-hover' : 'bg-border-strong hover:bg-text-muted'
        }`}
    >
        <span
            className={`pointer-events-none inline-block h-[18px] w-[18px] transform rounded-full bg-on-primary shadow-sm ring-0 transition duration-200 ease-in-out ${
                checked ? 'translate-x-4' : 'translate-x-0'
            }`}
        />
    </button>
);
