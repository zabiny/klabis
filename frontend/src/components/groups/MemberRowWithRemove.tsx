import type {ReactElement, ReactNode} from 'react';
import {Button, DetailRow} from '../UI';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import type {PersonName} from '../members/formatPersonName.ts';
import {UserMinus} from 'lucide-react';
import type {HalResourceLinks} from '../../api';

interface MemberRowWithRemoveProps {
    memberLink: HalResourceLinks | undefined;
    /** Already known data; skips loading the member resource. */
    member?: PersonName;
    removeAriaLabel?: string;
    removeIcon?: ReactNode;
    onRemove?: () => void;
}

export const MemberRowWithRemove = ({memberLink, member, removeAriaLabel, removeIcon, onRemove}: MemberRowWithRemoveProps): ReactElement => (
    <DetailRow label="">
        <div className="flex items-center justify-between w-full">
            <MemberDisplay
                member={member}
                link={memberLink}
                variant={member ? 'fullName' : 'fullNameWithRegNumber'}
            />
            {onRemove && (
                <Button
                    variant="ghost"
                    size="sm"
                    className="text-red-600"
                    aria-label={removeAriaLabel}
                    onClick={onRemove}
                >
                    {removeIcon ?? <UserMinus className="w-4 h-4"/>}
                </Button>
            )}
        </div>
    </DetailRow>
);
