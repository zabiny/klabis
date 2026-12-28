import {type ReactElement, type ReactNode, useState} from 'react';
import {SectionCard} from '../UI';
import {FulltextSearchInput} from '../UI/FulltextSearchInput.tsx';
import {matchesNameSearch} from '../../utils/nameSearch.ts';
import {type GroupMemberRow, GroupMembersTable} from './GroupMembersTable.tsx';
import {labels} from '../../localization';

interface GroupMembersSectionProps<T> {
    title: string;
    actions: ReactNode;
    className?: string;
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
    className,
}: GroupMembersSectionProps<T>): ReactElement => {
    const [search, setSearch] = useState('');
    const visibleMembers = members.filter(m => matchesNameSearch(search, m.firstName, m.lastName));

    return (
        <SectionCard caption flush className={className} title={title} actions={actions}>
            {members.length > 0 && (
                <div className="px-5 py-3">
                    <FulltextSearchInput
                        value={search}
                        onChange={setSearch}
                        placeholder={searchPlaceholder}
                        ariaLabel={searchAriaLabel}
                        minChars={1}
                    />
                </div>
            )}

            <GroupMembersTable emptyMessage={labels.ui.noGroupMembers} members={visibleMembers.map(toRow)}/>
        </SectionCard>
    );
};
