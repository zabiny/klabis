import type {ReactElement, ReactNode} from 'react';
import {Button, Card} from '../UI';

interface GroupLeadersCardProps {
    title: string;
    addLabel: string;
    addIcon: ReactNode;
    /** Absent when the server does not offer adding. */
    onAdd?: () => void;
    children: ReactNode;
}

export const GroupLeadersCard = ({title, addLabel, addIcon, onAdd, children}: GroupLeadersCardProps): ReactElement => (
    <Card className="p-6">
        <div className="flex items-center justify-between mb-4">
            <h3 className="text-xs uppercase font-semibold text-text-secondary">
                {title}
            </h3>
            {onAdd && (
                <Button variant="secondary" size="sm" onClick={onAdd} startIcon={addIcon}>
                    {addLabel}
                </Button>
            )}
        </div>
        <dl>
            {children}
        </dl>
    </Card>
);
