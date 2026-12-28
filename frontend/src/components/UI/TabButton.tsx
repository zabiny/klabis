import type {ReactElement, ReactNode} from 'react';

interface TabButtonProps {
    active: boolean;
    label: string;
    onClick: () => void;
    icon?: ReactNode;
    id?: string;
    controls?: string;
}

export const TabButton = ({active, label, onClick, icon, id, controls}: TabButtonProps): ReactElement => (
    <button
        role="tab"
        id={id}
        aria-controls={controls}
        aria-selected={active}
        onClick={onClick}
        className={`relative inline-flex h-11 items-center gap-2 whitespace-nowrap rounded-t-md px-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-focus-ring ${
            active
                ? "text-text after:absolute after:inset-x-3 after:-bottom-px after:h-0.5 after:rounded-full after:bg-primary after:content-['']"
                : 'text-text-muted hover:text-text'
        }`}
    >
        {icon}
        {label}
    </button>
);
