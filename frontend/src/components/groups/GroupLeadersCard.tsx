import type {ReactElement, ReactNode} from 'react';
import {Button, SectionCard} from '../UI';

interface GroupLeadersCardProps {
    title: string;
    addLabel: string;
    addIcon: ReactNode;
    /** Absent when the server does not offer adding. */
    onAdd?: () => void;
    children: ReactNode;
}

export const GroupLeadersCard = ({title, addLabel, addIcon, onAdd, children}: GroupLeadersCardProps): ReactElement => (
    <SectionCard
        caption
        title={title}
        actions={onAdd && (
            <Button variant="secondary" size="sm" onClick={onAdd} startIcon={addIcon}>
                {addLabel}
            </Button>
        )}
    >
        <ul className="divide-y divide-border">
            {children}
        </ul>
    </SectionCard>
);
