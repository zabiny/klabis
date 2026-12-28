import type {ReactElement} from 'react';
import {RowActionButton} from '../UI';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import type {PersonName} from '../members/formatPersonName.ts';
import {type LucideIcon, UserMinus} from 'lucide-react';
import type {HalResourceLinks} from '../../api';

interface MemberRowWithRemoveProps {
    memberLink: HalResourceLinks | undefined;
    /** Already known data; skips loading the member resource. */
    member?: PersonName;
    removeAriaLabel?: string;
    removeIcon?: LucideIcon;
    onRemove?: () => void;
}

export const MemberRowWithRemove = ({memberLink, member, removeAriaLabel, removeIcon = UserMinus, onRemove}: MemberRowWithRemoveProps): ReactElement => (
    <li className="flex min-h-12 items-center justify-between gap-3 py-2 text-[15px] text-text [overflow-wrap:anywhere]">
        <MemberDisplay
            member={member}
            link={memberLink}
            variant={member ? 'fullName' : 'fullNameWithRegNumber'}
        />
        {onRemove && (
            <RowActionButton
                icon={removeIcon}
                label={removeAriaLabel ?? ''}
                className={removeIcon === UserMinus ? 'text-danger hover:text-danger' : undefined}
                onClick={onRemove}
            />
        )}
    </li>
);
