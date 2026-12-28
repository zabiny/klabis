import {type ReactElement} from 'react';
import {Link} from 'react-router-dom';
import {ArrowRight} from 'lucide-react';
import {getEnumLabel, labels} from '../../localization';
import {toRoutePath} from '../../api/apiPath';
import {Badge, ListItem} from '../UI';
import {KlabisTable, TableCell} from '../KlabisTable';

export interface FeeGroupSummary {
    id: string;
    name: string;
    memberCount: number;
    status: 'EDITABLE' | 'FROZEN';
    _links: {
        self: {href: string};
    };
}

interface FeeGroupsTableProps {
    groups: FeeGroupSummary[];
}

const NameLink = ({group}: {group: FeeGroupSummary}): ReactElement => (
    <Link to={toRoutePath(group._links.self.href)} className="font-medium text-link hover:underline">
        {group.name}
    </Link>
);

const StatusBadge = ({status}: {status: FeeGroupSummary['status']}): ReactElement => (
    <Badge variant={status === 'EDITABLE' ? 'success' : 'default'} size="sm">
        {getEnumLabel('feeGroupStatus', status)}
    </Badge>
);

const DetailLink = ({group}: {group: FeeGroupSummary}): ReactElement => (
    <Link
        to={toRoutePath(group._links.self.href)}
        className="ml-auto flex h-control-sm w-control-sm items-center justify-center rounded-md text-text-muted hover:bg-surface-hover hover:text-text"
        aria-label={labels.membershipFees.openGroupDetail}
    >
        <ArrowRight size={16}/>
    </Link>
);

export const FeeGroupsTable = ({groups}: FeeGroupsTableProps): ReactElement => {
    if (groups.length === 0) {
        return <p className="px-5 py-4 text-sm text-text-muted">{labels.membershipFees.noGroups}</p>;
    }

    return (
        <KlabisTable<FeeGroupSummary>
            data={groups}
            renderMobileItem={(group) => (
                <ListItem
                    title={<NameLink group={group}/>}
                    meta={<span className="num">{labels.fields.memberCount}: {group.memberCount}</span>}
                    trailing={<><StatusBadge status={group.status}/><DetailLink group={group}/></>}
                />
            )}
        >
            <TableCell<FeeGroupSummary> column="name" dataRender={({item}) => <NameLink group={item}/>}>
                {labels.fields.name}
            </TableCell>
            <TableCell<FeeGroupSummary> column="memberCount" dataRender={({item}) => <span className="num">{item.memberCount}</span>}>
                {labels.fields.memberCount}
            </TableCell>
            <TableCell<FeeGroupSummary> column="status" dataRender={({item}) => <StatusBadge status={item.status}/>}>
                {labels.tables.state}
            </TableCell>
            <TableCell<FeeGroupSummary> column="_actions" dataRender={({item}) => <DetailLink group={item}/>}>
                {''}
            </TableCell>
        </KlabisTable>
    );
};
