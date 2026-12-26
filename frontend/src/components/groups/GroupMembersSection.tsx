import {type ReactElement, type ReactNode, useState} from 'react';
import {FulltextSearchInput} from '../UI/FulltextSearchInput.tsx';
import {matchesNameSearch} from '../../utils/nameSearch.ts';
import {type GroupMemberRow, GroupMembersTable} from './GroupMembersTable.tsx';
import {labels} from '../../localization';

interface GroupMembersSectionProps<T> {
    title: string;
    actions: ReactNode;
    members: T[];
    toRow: (member: T) => GroupMemberRow;
    searchPlaceholder: string;
    searchAriaLabel: string;
}

export const GroupMembersSection = <T extends { firstName?: string; lastName?: string }>({
    title,
    actions,
    members,
    toRow,
    searchPlaceholder,
    searchAriaLabel,
}: GroupMembersSectionProps<T>): ReactElement => {
    const [search, setSearch] = useState('');
    const visibleMembers = members.filter(m => matchesNameSearch(search, m.firstName, m.lastName));

    return (
        <div className="flex flex-col gap-4">
            <div className="flex items-center justify-between">
                <h2 className="text-xl font-bold text-text-primary">{title}</h2>
                {actions}
            </div>

            {members.length > 0 && (
                <FulltextSearchInput
                    value={search}
                    onChange={setSearch}
                    placeholder={searchPlaceholder}
                    ariaLabel={searchAriaLabel}
                    minChars={1}
                />
            )}

            <GroupMembersTable emptyMessage={labels.ui.noGroupMembers} members={visibleMembers.map(toRow)}/>
        </div>
    );
};
