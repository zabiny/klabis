import type {ReactElement, ReactNode} from 'react';
import {tabClassName} from './tabClassName';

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
        className={tabClassName(active)}
    >
        {icon}
        {label}
    </button>
);
