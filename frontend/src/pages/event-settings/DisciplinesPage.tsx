import type {ReactElement} from 'react';
import {Archive, ArchiveRestore, Pencil} from 'lucide-react';
import type {components} from '../../api/klabisApi';
import {halResource} from '../../api/halResource';
import {TableCell} from '../../components/KlabisTable';
import type {TableCellRenderProps} from '../../components/KlabisTable/types.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {ListItem, RowActionButton, SectionCard} from '../../components/UI';
import {labels} from '../../localization';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type DisciplineListItem = components['schemas']['EntityModelDisciplineDto'];

export const DisciplinesPage = (): ReactElement => {
    const {resourceData} = useHalPageData();
    usePageTitle(resourceData ? labels.nav['disciplines'] : undefined);
    const actionDialog = useTemplateDialog({
        size: 'md',
        title: (template, name) => template.title ?? labels.templates[name as keyof typeof labels.templates],
    });

    const renderStatus = (discipline: DisciplineListItem) => (
        <span className={discipline.archived ? 'text-text-muted' : undefined}>
            {discipline.archived ? labels.ui.disciplineArchived : labels.ui.disciplineActive}
        </span>
    );

    const renderActions = (discipline: DisciplineListItem) => {
        const actions = halResource(discipline);
        const editAction = actions.template('updateDiscipline');
        const archiveAction = actions.template('archiveDiscipline');
        const restoreAction = actions.template('restoreDiscipline');

        return (
            <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                {editAction && (
                    <RowActionButton
                        icon={Pencil}
                        label={labels.templates.updateDiscipline}
                        onClick={() => actionDialog.open(editAction)}
                    />
                )}
                {archiveAction && (
                    <RowActionButton
                        icon={Archive}
                        label={labels.templates.archiveDiscipline}
                        onClick={() => actionDialog.open(archiveAction)}
                    />
                )}
                {restoreAction && (
                    <RowActionButton
                        icon={ArchiveRestore}
                        label={labels.templates.restoreDiscipline}
                        onClick={() => actionDialog.open(restoreAction)}
                    />
                )}
            </div>
        );
    };

    return (
        <div className="flex flex-col gap-4">
            <SectionCard
                title={labels.sections.disciplinesListHeading}
                flush
                actions={<HalFormButton name="createDiscipline" modal={true} label={labels.templates.createDiscipline} navigateOnSuccess={false}/>}
            >
                <HalEmbeddedTable<DisciplineListItem>
                    tableId="disciplines"
                    defaultOrderBy="name"
                    renderMobileItem={(discipline) => (
                        <ListItem
                            title={discipline.name}
                            meta={<>{discipline.code} · {renderStatus(discipline)}</>}
                            trailing={renderActions(discipline)}
                        />
                    )}
                >
                    <TableCell sortable column="code">{labels.fields.code}</TableCell>
                    <TableCell sortable column="name">{labels.fields.name}</TableCell>
                    <TableCell column="archived" dataRender={({item}: TableCellRenderProps<DisciplineListItem>) => renderStatus(item)}>{labels.tables.status}</TableCell>
                    <TableCell column="_actions" dataRender={({item}: TableCellRenderProps<DisciplineListItem>) => renderActions(item)}>{labels.tables.actions}</TableCell>
                </HalEmbeddedTable>
            </SectionCard>

            {actionDialog.dialog}
        </div>
    );
};
