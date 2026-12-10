import type {ReactElement, ReactNode} from 'react';
import {Button, DetailRow} from '../UI';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {MemberNameWithRegNumber} from '../members/MemberNameWithRegNumber.tsx';
import {UserMinus} from 'lucide-react';
import type {HalResourceLinks} from '../../api';

interface MemberRowWithRemoveProps {
    memberId: string;
    memberLink: HalResourceLinks | undefined;
    /** Display name already known to the caller; skips loading the member resource. */
    memberName?: string;
    removeAriaLabel?: string;
    removeIcon?: ReactNode;
    onRemove?: () => void;
}

export const MemberRowWithRemove = ({memberId, memberLink, memberName, removeAriaLabel, removeIcon, onRemove}: MemberRowWithRemoveProps): ReactElement => (
    <DetailRow key={memberId} label="">
        <div className="flex items-center justify-between w-full">
            {memberName !== undefined ? (
                <span className="text-text-primary">{memberName}</span>
            ) : memberLink ? (
                <HalRouteProvider routeLink={memberLink}>
                    <MemberNameWithRegNumber/>
                </HalRouteProvider>
            ) : (
                <span>{memberId}</span>
            )}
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
