import {type ReactElement, type ReactNode, useState} from 'react';
import {Check} from 'lucide-react';
import {HalPageGate} from '../HalPageGate.tsx';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {useHalFormOptions} from '../../hooks/useHalFormOptions.ts';
import type {HalTemplateAction} from '../../api/halResource.ts';
import type {GetRegistrationManagementResource} from '../../api';
import {Alert, Button, FilterCheckbox, FilterSelect, PageHeader} from '../../components/UI';
import {TextField} from '../../components/UI/forms';
import {labels} from '../../localization';
import {transportModeOffersTransport} from '../../utils/transportMode';
import {type RegistrationColumns, RegistrationRow} from './RegistrationRow.tsx';
import {hasProperty, type Row, useRegistrationDrafts, writeAction} from './useRegistrationDrafts.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const t = labels.events.registrationManagement;

const matchesSearch = (row: Row, search: string): boolean => {
    const needle = search.trim().toLocaleLowerCase('cs');
    if (needle === '') return true;
    return `${row.firstName} ${row.lastName}`.toLocaleLowerCase('cs').includes(needle)
        || `${row.lastName} ${row.firstName}`.toLocaleLowerCase('cs').includes(needle);
};

export const RegistrationManagementPage = (): ReactElement => (
    <HalPageGate<GetRegistrationManagementResource>>
        {(resource) => <RegistrationManagementContent resource={resource}/>}
    </HalPageGate>
);

const RegistrationManagementContent = ({resource}: {resource: GetRegistrationManagementResource}): ReactElement => {
    usePageTitle(t.title);
    const {refetch} = useHalPageData();
    const [search, setSearch] = useState('');
    const [groupFilterId, setGroupFilterId] = useState('');
    const [registeredOnly, setRegisteredOnly] = useState(false);

    const rows = resource.rows;
    const {draftOf, update, rowErrors, saving, save} = useRegistrationDrafts(rows, refetch);

    const activeGroupFilterId = resource.groupFilters.some(({id}) => id === groupFilterId) ? groupFilterId : '';
    // A row with a save error stays listed whatever the filters say, so the failure cannot go unnoticed.
    const visibleRows = rows.filter(row => rowErrors[row.memberId] !== undefined || (
        matchesSearch(row, search)
        && (activeGroupFilterId === '' || row.groupFilterIds.includes(activeGroupFilterId))
        && (!registeredOnly || row.registration !== undefined)));

    const allActions = rows.map(writeAction).filter((action): action is HalTemplateAction => action !== undefined);
    const offers = (name: string) => allActions.some(action => hasProperty(action, name));
    const categoryProperty = allActions
        .flatMap(action => action.template.properties)
        .find(property => property.name === 'categoryId');
    const {options: categoryOptions} = useHalFormOptions(categoryProperty?.options);
    // The write templates always contain the service fields, so the event settings decide whether the service is offered.
    const columns: RegistrationColumns = {
        showCategory: categoryProperty !== undefined,
        showRent: resource.siRentalAllowed && offers('wantsToRentSi'),
        showTransport: transportModeOffersTransport(resource.transportMode) && offers('transportChoice'),
        showAccommodation: resource.sharedAccommodationEnabled && offers('accommodationChoice'),
        showInternalNote: offers('internalNote'),
        showOrisNote: offers('orisNote'),
    };

    const headers: {key: string; label: ReactNode}[] = [
        {key: 'select', label: <span className="sr-only">{t.selectRow('')}</span>},
        {key: 'firstName', label: labels.fields.firstName},
        {key: 'lastName', label: labels.fields.lastName},
        {key: 'siCardNumber', label: t.siCardNumber},
        ...(columns.showRent ? [{key: 'rentSi', label: t.rentSi}] : []),
        ...(columns.showCategory ? [{key: 'category', label: t.category}] : []),
        ...(columns.showTransport ? [{key: 'sharedTransport', label: t.sharedTransport}] : []),
        ...(columns.showAccommodation ? [{key: 'sharedAccommodation', label: t.sharedAccommodation}] : []),
        ...(columns.showInternalNote ? [{key: 'internalNote', label: t.internalNote}] : []),
        ...(columns.showOrisNote ? [{key: 'orisNote', label: t.orisNote}] : []),
        {key: 'actions', label: labels.tables.actions},
    ];

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={t.title}/>

            {resource.deadlinePassed && (
                <Alert severity="warning">{labels.events.registrationModal.deadlinePassedWarning}</Alert>
            )}

            <div className="flex flex-wrap items-end gap-3 rounded-lg border border-border bg-surface px-4 py-3 shadow-sm">
                <div className="w-full sm:w-64">
                    <TextField
                        compact
                        aria-label={t.searchLabel}
                        placeholder={t.searchPlaceholder}
                        value={search}
                        onChange={(event) => setSearch(event.target.value)}
                    />
                </div>
                {resource.groupFilters.length > 0 && (
                    <FilterSelect
                        id="registration-management-group"
                        label={t.groupFilter}
                        value={activeGroupFilterId}
                        onChange={setGroupFilterId}
                    >
                        <option value="">{t.allGroups}</option>
                        {resource.groupFilters.map(({id, name}) => <option key={id} value={id}>{name}</option>)}
                    </FilterSelect>
                )}
                <div className="flex min-h-control-sm items-center">
                    <FilterCheckbox label={t.registeredOnly} checked={registeredOnly} onChange={setRegisteredOnly}/>
                </div>
            </div>

            <div className="overflow-x-auto rounded-lg border border-border bg-surface shadow-sm">
                <table className="min-w-full text-sm">
                    <thead className="bg-surface-sunken text-left text-[13px] text-text-muted">
                    <tr>
                        {headers.map(header => <th key={header.key} className="whitespace-nowrap px-3 py-2 font-semibold">{header.label}</th>)}
                    </tr>
                    </thead>
                    <tbody>
                    {visibleRows.length === 0 && (
                        <tr><td colSpan={headers.length} className="px-3 py-8 text-center text-text-muted">{t.empty}</td></tr>
                    )}
                    {visibleRows.map(row => (
                        <RegistrationRow
                            key={row.memberId}
                            row={row}
                            draft={draftOf(row)}
                            error={rowErrors[row.memberId]}
                            columns={columns}
                            categoryOptions={categoryOptions}
                            transportMode={resource.transportMode}
                            onChange={(patch) => update(row, patch)}
                        />
                    ))}
                    </tbody>
                </table>
            </div>

            <div className="flex justify-end">
                <Button variant="primary" onClick={save} disabled={saving} startIcon={<Check className="h-4 w-4"/>}>
                    {saving ? t.saving : t.save}
                </Button>
            </div>
        </div>
    );
};
