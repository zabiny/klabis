import {type ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {TableCell} from '../../components/KlabisTable';
import type {components} from '../../api/klabisApi';
import {ListItem, PageHeader} from '../../components/UI';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {formatPersonName, hasPersonName} from '../../components/members/formatPersonName.ts';

type LegalGuardianGroupSummaryItem = components['schemas']['EntityModelLegalGuardianGroupSummaryResponse'];

const formatGuardianNames = ({value}: {value: unknown}): string =>
    ((value as LegalGuardianGroupSummaryItem['guardians']) ?? [])
        .filter(hasPersonName)
        .map(guardian => formatPersonName(guardian))
        .join(', ');

const LegalGuardianGroupsPageContent = (): ReactElement => {
    usePageTitle(labels.sections.legalGuardianGroups);
    const {navigateToResource} = useHalPageData();

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={labels.sections.legalGuardianGroups}/>

            <HalEmbeddedTable<LegalGuardianGroupSummaryItem>
                tableId="groups.legalGuardian"
                defaultOrderBy="name"
                onRowClick={navigateToResource}
                emptyMessage={labels.ui.noLegalGuardianGroups}
                renderMobileItem={(group) => (
                    <ListItem
                        title={group.name}
                        meta={<>
                            <div>{formatGuardianNames({value: group.guardians})}</div>
                            <div>{labels.fields.minorCount}: {group.minorCount}</div>
                        </>}
                        chevron
                    />
                )}
            >
                <TableCell sortable column="name">{labels.fields.name}</TableCell>
                <TableCell column="guardians" dataRender={formatGuardianNames}>{labels.fields.guardians}</TableCell>
                <TableCell sortable column="minorCount">{labels.fields.minorCount}</TableCell>
            </HalEmbeddedTable>
        </div>
    );
};

export const LegalGuardianGroupsPage = (): ReactElement => (
    <HalPageGate>
        {() => <LegalGuardianGroupsPageContent/>}
    </HalPageGate>
);
