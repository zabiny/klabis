import type {ReactElement} from 'react';
import {Button, Card} from '../UI';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import type {PersonName, PersonNameVariant} from '../members/formatPersonName.ts';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {ArrowRightLeft, UserMinus} from 'lucide-react';
import type {HalResourceLinks} from '../../api';

export interface GroupMemberRow {
    memberId: string;
    joinedAt: string;
    memberLink: HalResourceLinks | undefined;
    /** Already known data; skips loading the member resource for the row. */
    member?: PersonName;
    badge?: ReactElement;
    removeAriaLabel?: string;
    onRemove?: () => void;
    moveAriaLabel?: string;
    onMove?: () => void;
}

interface GroupMembersTableProps {
    members: GroupMemberRow[];
    emptyMessage: string;
    linkMembers?: boolean;
    /** Defaults to the full name for known data and to the name with registration number for loaded members. */
    nameVariant?: PersonNameVariant;
}

export const GroupMembersTable = ({members, emptyMessage, linkMembers = false, nameVariant}: GroupMembersTableProps): ReactElement => {
    if (members.length === 0) {
        return <p className="text-sm text-text-tertiary">{emptyMessage}</p>;
    }

    return (
        <Card className="p-0 overflow-hidden">
            <table className="w-full text-sm">
                <thead>
                <tr className="border-b border-border bg-slate-50 dark:bg-zinc-800">
                    <th className="text-left px-4 py-3 font-medium text-text-secondary">
                        {labels.fields.memberId}
                    </th>
                    <th className="text-left px-4 py-3 font-medium text-text-secondary">
                        {labels.tables.joinedAt}
                    </th>
                    <th className="px-4 py-3"/>
                </tr>
                </thead>
                <tbody>
                {members.map((member) => (
                    <tr key={member.memberId}
                        className="border-b border-border last:border-0 hover:bg-slate-50 dark:hover:bg-zinc-800/50">
                        <td className="px-4 py-3">
                            <div className="flex items-center gap-2">
                                <MemberDisplay
                                    member={member.member}
                                    link={member.memberLink}
                                    variant={nameVariant ?? (member.member ? 'fullName' : 'fullNameWithRegNumber')}
                                    linkToDetail={linkMembers}
                                />
                                {member.badge}
                            </div>
                        </td>
                        <td className="px-4 py-3 text-text-secondary">{formatDate(member.joinedAt)}</td>
                        <td className="px-4 py-3 text-right">
                            {member.onMove && (
                                <Button
                                    variant="ghost"
                                    size="sm"
                                    aria-label={member.moveAriaLabel}
                                    onClick={member.onMove}
                                >
                                    <ArrowRightLeft className="w-4 h-4"/>
                                </Button>
                            )}
                            {member.onRemove && (
                                <Button
                                    variant="ghost"
                                    size="sm"
                                    className="text-red-600"
                                    aria-label={member.removeAriaLabel}
                                    onClick={member.onRemove}
                                >
                                    <UserMinus className="w-4 h-4"/>
                                </Button>
                            )}
                        </td>
                    </tr>
                ))}
                </tbody>
            </table>
        </Card>
    );
};
