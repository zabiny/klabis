import {type ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {TableCell} from '../../components/KlabisTable';
import type {components} from '../../api/klabisApi';
import {ListItem, PageHeader, SectionCard} from '../../components/UI';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type TrainingGroupSummaryItem = components['schemas']['EntityModelTrainingGroupSummaryResponse'];

const TrainingGroupsPageContent = (): ReactElement => {
    usePageTitle(labels.sections.trainingGroupsList);
    const {navigateToResource} = useHalPageData();

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={labels.sections.trainingGroupsList}/>

            <SectionCard
                flush
                title={labels.sections.trainingGroupsList}
                actions={<HalFormButton name="createTrainingGroup" modal={true}/>}
            >
                <HalEmbeddedTable<TrainingGroupSummaryItem>
                    tableId="groups.training"
                    defaultOrderBy="name"
                    onRowClick={navigateToResource}
                    emptyMessage={labels.ui.noOwnTrainingGroups}
                    renderMobileItem={(group) => (
                        <ListItem
                            title={group.name}
                            meta={`${labels.fields.ageRange}: ${group.minAge}–${group.maxAge} · ${labels.fields.memberCount}: ${group.memberCount}`}
                            chevron
                        />
                    )}
                >
                    <TableCell sortable column="name">{labels.fields.name}</TableCell>
                    <TableCell sortable column="minAge">{labels.fields.minAge}</TableCell>
                    <TableCell sortable column="maxAge">{labels.fields.maxAge}</TableCell>
                    <TableCell sortable column="memberCount">{labels.fields.memberCount}</TableCell>
                </HalEmbeddedTable>
            </SectionCard>
        </div>
    );
};

export const TrainingGroupsPage = (): ReactElement => (
    <HalPageGate>
        {() => <TrainingGroupsPageContent/>}
    </HalPageGate>
);
