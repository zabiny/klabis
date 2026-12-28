import type {ReactElement} from 'react';
import {ListItem, RowActionButton} from '../UI';
import {KlabisTable, TableCell} from '../KlabisTable';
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
    const rows = members.map(member => ({...member, id: member.memberId}));

    const renderName = (member: GroupMemberRow): ReactElement => (
        <span className="flex flex-wrap items-center gap-2">
            <MemberDisplay
                member={member.member}
                link={member.memberLink}
                variant={nameVariant ?? (member.member ? 'fullName' : 'fullNameWithRegNumber')}
                linkToDetail={linkMembers}
            />
            {member.badge}
        </span>
    );

    const renderActions = (member: GroupMemberRow): ReactElement => (
        <span className="flex justify-end gap-1">
            {member.onMove && (
                <RowActionButton icon={ArrowRightLeft} label={member.moveAriaLabel ?? ''} onClick={member.onMove}/>
            )}
            {member.onRemove && (
                <RowActionButton
                    icon={UserMinus}
                    label={member.removeAriaLabel ?? ''}
                    className="text-danger hover:text-danger"
                    onClick={member.onRemove}
                />
            )}
        </span>
    );

    return (
        <KlabisTable<GroupMemberRow>
            data={rows}
            emptyMessage={emptyMessage}
            renderMobileItem={(member) => (
                <ListItem
                    title={renderName(member)}
                    meta={<span className="num">{labels.tables.joinedAt}: {formatDate(member.joinedAt)}</span>}
                    trailing={(member.onMove || member.onRemove) && renderActions(member)}
                />
            )}
        >
            <TableCell<GroupMemberRow> column="memberId" dataRender={({item}) => renderName(item)}>
                {labels.fields.memberId}
            </TableCell>
            <TableCell<GroupMemberRow>
                column="joinedAt"
                dataRender={({item}) => <span className="num">{formatDate(item.joinedAt)}</span>}
            >
                {labels.tables.joinedAt}
            </TableCell>
            <TableCell<GroupMemberRow> column="_actions" dataRender={({item}) => renderActions(item)}>
                {''}
            </TableCell>
        </KlabisTable>
    );
};
