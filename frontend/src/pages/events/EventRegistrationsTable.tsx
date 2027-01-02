import type {ReactElement} from 'react';
import {Banknote, Eye, FileX, Pencil, Undo2} from 'lucide-react';
import {Badge, RowActionButton} from '../../components/UI';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {TableCell} from '../../components/KlabisTable';
import type {TableCellRenderProps} from '../../components/KlabisTable/types.ts';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {formatDateTime} from '../../utils/dateUtils.ts';
import type {GetEventResource, Link as HalLink, ListRegistrationsItemResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {halResource} from '../../api/halResource.ts';
import {labels} from '../../localization';

type EventCategory = components['schemas']['EventCategoryDto'];

type RegistrationData = ListRegistrationsItemResource;

interface EventRegistrationsTableProps {
    event: GetEventResource;
    onOpenRegistrationDialog: (registrationLink: HalLink | null) => void;
    onOpenTransactionDialog: (accountLink: HalLink) => void;
}

export const EventRegistrationsTable = ({event, onOpenRegistrationDialog, onOpenTransactionDialog}: EventRegistrationsTableProps): ReactElement => {
    const excuseDialog = useTemplateDialog({size: 'md'});

    const renderActions = (registration: RegistrationData) => {
        const actions = halResource(registration);
        const editAction = actions.template('editRegistration');
        const accountAction = actions.link('recordTransaction');
        const registrationAction = actions.link('self');
        const syncAction = actions.link('sync');
        const excuseAction = actions.template('excuseRegistration');
        const withdrawExcuseAction = actions.template('withdrawExcuse');

        const rowAction = editAction
            ? {label: labels.templates.editRegistration, Icon: Pencil}
            : {label: labels.templates.showRegistrationDetail, Icon: Eye};

        const hasAnyAction = registrationAction || accountAction || syncAction || excuseAction || withdrawExcuseAction;
        if (!hasAnyAction) return null;

        return (
            <div className="flex items-center gap-1">
                {accountAction && (
                    <RowActionButton
                        icon={Banknote}
                        label={labels.finance.openTransactionDialogAriaLabel}
                        className="text-link"
                        onClick={() => onOpenTransactionDialog(accountAction.link)}
                    />
                )}
                {registrationAction && (
                    <RowActionButton
                        icon={rowAction.Icon}
                        label={rowAction.label}
                        onClick={() => onOpenRegistrationDialog(registrationAction.link)}
                    />
                )}
                {excuseAction && (
                    <RowActionButton
                        icon={FileX}
                        label={labels.templates.excuseRegistration}
                        onClick={() => excuseDialog.open(excuseAction)}
                    />
                )}
                {withdrawExcuseAction && (
                    <RowActionButton
                        icon={Undo2}
                        label={labels.templates.withdrawExcuse}
                        onClick={() => excuseDialog.open(withdrawExcuseAction)}
                    />
                )}
                {syncAction && <SyncStatusIndicator syncLink={syncAction.link} mode="icon"/>}
            </div>
        );
    };

    const renderBadges = (item: RegistrationData) => (
        <>
            {item.missingInOris === true && (
                <Badge variant="warning">{labels.events.missingInOris}</Badge>
            )}
            {item.excused === true && (
                <Badge variant="default">{labels.events.excused}</Badge>
            )}
        </>
    );

    const renderActionsCell = ({item}: TableCellRenderProps<RegistrationData>) => renderActions(item);

    const renderMobileItem = (item: RegistrationData) => {
        const details = [
            event.categories?.length ? item.category?.name ?? labels.ui.notProvided : undefined,
            item.registrationTime && formatDateTime(item.registrationTime),
            item.excused === true ? item.excuseReason : undefined,
        ].filter(Boolean).join(' · ');

        return (
            <div className="flex items-center gap-3">
                <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2 text-[15px] font-medium text-text">
                        {item.firstName} {item.lastName}
                        {renderBadges(item)}
                    </div>
                    {details && <div className="num text-[13px] text-text-muted">{details}</div>}
                </div>
                {renderActions(item)}
            </div>
        );
    };

    return (
        <>
            <HalEmbeddedTable<RegistrationData> hideEmptyColumns defaultOrderBy="registrationTime" renderMobileItem={renderMobileItem}>
                <TableCell column="firstName" sortable>{labels.fields.firstName}</TableCell>
                <TableCell<RegistrationData>
                    column="lastName"
                    sortable
                    dataRender={({value, item}) => (
                        <span className="inline-flex flex-wrap items-center gap-2">
                            {value as string}
                            {renderBadges(item)}
                            {item.excused === true && item.excuseReason && (
                                <span className="text-sm text-text-muted">{item.excuseReason}</span>
                            )}
                        </span>
                    )}
                >{labels.fields.lastName}</TableCell>
                {event.categories && event.categories.length > 0 && (
                    <TableCell
                        column="category"
                        sortable
                        dataRender={({value}) => {
                            const category = value as EventCategory | null | undefined;
                            return category?.name ?? labels.ui.notProvided;
                        }}
                    >{labels.fields.categories}</TableCell>
                )}
                <TableCell column="registrationTime" sortable dataRender={({value}) => formatDateTime(value as string)}>{labels.tables.registeredAt}</TableCell>
                <TableCell column="_actions" dataRender={renderActionsCell} alwaysVisible>{labels.tables.actions}</TableCell>
            </HalEmbeddedTable>
            {excuseDialog.dialog}
        </>
    );
};
