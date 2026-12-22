import {type ReactElement, type ReactNode, useState} from 'react';
import clsx from 'clsx';
import {useQueryClient} from '@tanstack/react-query';
import {Check} from 'lucide-react';
import {HalPageGate} from '../HalPageGate.tsx';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {useHalFormOptions} from '../../hooks/useHalFormOptions.ts';
import {invalidateAuthorizedQueries} from '../../hooks/useAuthorizedFetch.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {authorizedFetch} from '../../api/authorizedFetch.ts';
import {ApiError} from '../../api/apiError.ts';
import {halResource, type HalTemplateAction} from '../../api/halResource.ts';
import type {GetRegistrationManagementResource, GetRegistrationManagementRowsItemResource} from '../../api';
import {Alert, Button, FilterCheckbox, FilterSelect} from '../../components/UI';
import {CheckboxField, SelectField, TextField} from '../../components/UI/forms';
import {describeError, getFieldLabel, labels} from '../../localization';
import {WANTS_ACCOMMODATION, wantsAccommodation, type AccommodationChoice} from '../../utils/accommodationChoice';
import {
    offersCar,
    transportModeOffersTransport,
    type TransportChoice,
    WANTS_TRANSPORT,
    wantsTransport,
} from '../../utils/transportMode';
import {AccommodationChoiceValue} from '../../components/events/AccommodationChoiceValue';
import {TransportChoiceValue, TransportStatusDetail} from '../../components/events/TransportChoiceValue';
import {asLinkArray} from '../../api/hateoas';
import {formatPersonName} from '../../components/members/formatPersonName';

type Row = GetRegistrationManagementRowsItemResource;

interface RowDraft {
    selected: boolean;
    unregister: boolean;
    reason: string;
    siCardNumber: string;
    categoryId: string;
    internalNote: string;
    orisNote: string;
    wantsToRentSi: boolean;
    transportChoice: TransportChoice;
    offeredCarSeats?: number;
    accommodationChoice: AccommodationChoice;
}

const t = labels.events.registrationManagement;

const initialDraft = (row: Row): RowDraft => {
    const registration = row.registration;
    return {
        selected: false,
        unregister: false,
        reason: '',
        siCardNumber: registration ? registration.siCardNumber ?? '' : row.profileSiCardNumber ?? '',
        categoryId: registration?.categoryId ?? '',
        internalNote: registration?.internalNote ?? '',
        orisNote: registration?.orisNote ?? '',
        wantsToRentSi: registration?.wantsToRentSi ?? false,
        transportChoice: registration?.transportChoice ?? 'NONE',
        offeredCarSeats: registration?.offeredCarSeats,
        accommodationChoice: registration?.accommodationChoice ?? 'NONE',
    };
};

const FIELD_KEYS = [
    'siCardNumber', 'categoryId', 'internalNote', 'orisNote',
    'wantsToRentSi', 'transportChoice', 'accommodationChoice',
] as const;

const isEdited = (draft: RowDraft, original: RowDraft): boolean =>
    FIELD_KEYS.some(key => draft[key] !== original[key]);

const writeAction = (row: Row): HalTemplateAction | undefined => {
    const resource = halResource(row);
    return row.registration ? resource.template('editRegistration') : resource.template('registerForEvent');
};

const hasProperty = (action: HalTemplateAction | undefined, name: string): boolean =>
    action?.template.properties.some(property => property.name === name) ?? false;

const buildPayload = (action: HalTemplateAction, draft: RowDraft, original: RowDraft): Record<string, unknown> => {
    const payload: Record<string, unknown> = {};
    FIELD_KEYS.forEach(key => {
        if (!hasProperty(action, key)) return;
        if (key === 'transportChoice' && offersCar(original.transportChoice)) return;
        const value = draft[key];
        if (value === '') return;
        payload[key] = value;
    });
    if (offersCar(original.transportChoice) && original.offeredCarSeats !== undefined
        && hasProperty(action, 'transportChoice') && hasProperty(action, 'offeredCarSeats')) {
        payload.transportChoice = original.transportChoice;
        payload.offeredCarSeats = original.offeredCarSeats;
    }
    return payload;
};

const describeRowError = (error: unknown): string => {
    if (error instanceof ApiError) {
        const fieldMessages = Object.values(error.fieldErrors);
        if (fieldMessages.length > 0) return fieldMessages.join(', ');
    }
    return describeError(error);
};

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
    const {refetch} = useHalPageData();
    const queryClient = useQueryClient();
    const {addToast} = useToast();

    const [drafts, setDrafts] = useState<Record<string, RowDraft>>({});
    const [rowErrors, setRowErrors] = useState<Record<string, string>>({});
    const [search, setSearch] = useState('');
    const [groupFilterId, setGroupFilterId] = useState('');
    const [registeredOnly, setRegisteredOnly] = useState(false);
    const [saving, setSaving] = useState(false);

    const rows = resource.rows;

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
    const showCategory = categoryProperty !== undefined;
    // The write templates always contain the service fields, so the event settings decide whether the service is offered.
    const showRent = resource.siRentalAllowed && offers('wantsToRentSi');
    const showTransport = transportModeOffersTransport(resource.transportMode) && offers('transportChoice');
    const showAccommodation = resource.sharedAccommodationEnabled && offers('accommodationChoice');
    const showInternalNote = offers('internalNote');
    const showOrisNote = offers('orisNote');

    const draftOf = (row: Row): RowDraft => drafts[row.memberId] ?? initialDraft(row);
    const update = (row: Row, patch: Partial<RowDraft>) =>
        setDrafts(current => ({...current, [row.memberId]: {...(current[row.memberId] ?? initialDraft(row)), ...patch}}));

    const requestFor = (row: Row): {action: HalTemplateAction; body?: Record<string, unknown>} | 'invalid' | null => {
        const draft = draftOf(row);
        const original = initialDraft(row);
        if (row.registration) {
            if (draft.unregister) {
                const action = halResource(row).template('unregisterFromEvent');
                if (!action) return null;
                const reasonProperty = action.template.properties.find(property => property.name === 'reason');
                const reason = draft.reason.trim();
                if (reasonProperty?.required && reason === '') return 'invalid';
                return {action, body: reason !== '' && reasonProperty ? {reason} : undefined};
            }
            const action = halResource(row).template('editRegistration');
            if (!action || !isEdited(draft, original)) return null;
            return {action, body: buildPayload(action, draft, original)};
        }
        const action = halResource(row).template('registerForEvent');
        if (!action || !draft.selected) return null;
        return {action, body: buildPayload(action, draft, original)};
    };

    const handleSave = async () => {
        setSaving(true);
        const errors: Record<string, string> = {};
        const succeeded: string[] = [];
        for (const row of rows) {
            const request = requestFor(row);
            if (request === null) continue;
            if (request === 'invalid') {
                errors[row.memberId] = t.reasonRequired;
                continue;
            }
            const href = request.action.href;
            if (!href) {
                errors[row.memberId] = t.missingTarget;
                continue;
            }
            try {
                await authorizedFetch(href, {
                    method: request.action.template.method,
                    headers: {'Content-Type': 'application/json'},
                    ...(request.body ? {body: JSON.stringify(request.body)} : {}),
                }, true);
                succeeded.push(row.memberId);
            } catch (error) {
                errors[row.memberId] = describeRowError(error);
            }
        }
        setRowErrors(errors);
        setDrafts(current => Object.fromEntries(Object.entries(current).filter(([id]) => !succeeded.includes(id))));
        setSaving(false);
        if (succeeded.length > 0) {
            addToast(t.savedCount(succeeded.length), 'success');
            void invalidateAuthorizedQueries(queryClient).catch(() => undefined);
            refetch();
        }
    };

    const headers: {key: string; label: ReactNode}[] = [
        {key: 'select', label: <span className="sr-only">{t.selectRow('')}</span>},
        {key: 'firstName', label: labels.fields.firstName},
        {key: 'lastName', label: labels.fields.lastName},
        {key: 'siCardNumber', label: t.siCardNumber},
        ...(showRent ? [{key: 'rentSi', label: t.rentSi}] : []),
        ...(showCategory ? [{key: 'category', label: t.category}] : []),
        ...(showTransport ? [{key: 'sharedTransport', label: t.sharedTransport}] : []),
        ...(showAccommodation ? [{key: 'sharedAccommodation', label: t.sharedAccommodation}] : []),
        ...(showInternalNote ? [{key: 'internalNote', label: t.internalNote}] : []),
        ...(showOrisNote ? [{key: 'orisNote', label: t.orisNote}] : []),
        {key: 'actions', label: labels.tables.actions},
    ];

    return (
        <div className="flex flex-col gap-4">
            <h1 className="text-3xl font-bold text-text-primary">{t.title}</h1>

            {resource.deadlinePassed && (
                <Alert severity="warning">{labels.events.registrationModal.deadlinePassedWarning}</Alert>
            )}

            <div className="flex flex-wrap items-end gap-3">
                <div className="min-w-48">
                    <TextField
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
                <div className="py-2">
                    <FilterCheckbox label={t.registeredOnly} checked={registeredOnly} onChange={setRegisteredOnly}/>
                </div>
            </div>

            <div className="overflow-x-auto rounded-md border border-border">
                <table className="min-w-full text-sm">
                    <thead className="bg-surface-raised text-left text-text-secondary">
                    <tr>
                        {headers.map(header => <th key={header.key} className="px-3 py-2">{header.label}</th>)}
                    </tr>
                    </thead>
                    <tbody>
                    {visibleRows.length === 0 && (
                        <tr><td colSpan={headers.length} className="px-3 py-4 text-text-secondary">{t.empty}</td></tr>
                    )}
                    {visibleRows.map(row => {
                        const draft = draftOf(row);
                        const registered = row.registration !== undefined;
                        const blocked = !registered && row.blockedReason !== undefined;
                        const action = writeAction(row);
                        const unregisterAction = halResource(row).template('unregisterFromEvent');
                        const editable = !blocked && action !== undefined && !draft.unregister && (registered || draft.selected);
                        const name = formatPersonName(row);
                        const rowError = rowErrors[row.memberId];
                        const reasonProperty = unregisterAction?.template.properties.find(property => property.name === 'reason');

                        return (
                            <tr
                                key={row.memberId}
                                className={clsx('border-t border-border align-top', blocked && 'opacity-50', draft.unregister && 'bg-warning-bg')}
                            >
                                <td className="px-3 py-2">
                                    <CheckboxField
                                        aria-label={registered ? t.registeredRow(name) : t.selectRow(name)}
                                        checked={registered || draft.selected}
                                        disabled={registered || blocked || action === undefined}
                                        onChange={(checked) => update(row, {selected: checked})}
                                    />
                                </td>
                                <td className="px-3 py-2">{formatPersonName(row, 'firstName')}</td>
                                <td className="px-3 py-2">
                                    <span data-testid="registration-management-last-name">{formatPersonName(row, 'lastName')}</span>
                                    {blocked && (
                                        <p className="text-xs text-text-secondary">
                                            {t.blockedReasons[row.blockedReason as string] ?? t.blockedReasonUnknown}
                                        </p>
                                    )}
                                    {rowError && <p role="alert" className="text-xs text-error">{rowError}</p>}
                                </td>
                                <td className="px-3 py-2">
                                    <TextField
                                        aria-label={t.siCardNumber}
                                        value={draft.siCardNumber}
                                        disabled={!editable || !hasProperty(action, 'siCardNumber')}
                                        onChange={(event) => update(row, {siCardNumber: event.target.value})}
                                    />
                                </td>
                                {showRent && (
                                    <td className="px-3 py-2">
                                        {hasProperty(action, 'wantsToRentSi') && (
                                            <CheckboxField
                                                aria-label={t.rentSi}
                                                checked={draft.wantsToRentSi}
                                                disabled={!editable}
                                                onChange={(checked) => update(row, {wantsToRentSi: checked})}
                                            />
                                        )}
                                    </td>
                                )}
                                {showCategory && (
                                    <td className="px-3 py-2">
                                        <SelectField
                                            aria-label={t.category}
                                            options={categoryOptions}
                                            placeholder={labels.events.registrationModal.selectCategoryPlaceholder}
                                            value={draft.categoryId}
                                            disabled={!editable || !hasProperty(action, 'categoryId')}
                                            onChange={(event) => update(row, {categoryId: event.target.value})}
                                        />
                                    </td>
                                )}
                                {showTransport && (
                                    <td className="px-3 py-2">
                                        {offersCar(draft.transportChoice) ? (
                                            <TransportChoiceValue choice={draft.transportChoice}/>
                                        ) : (
                                            <span className="inline-flex items-center gap-2">
                                                {hasProperty(action, 'transportChoice') && (
                                                    <CheckboxField
                                                        aria-label={t.sharedTransportCheckbox}
                                                        title={t.sharedTransportCheckbox}
                                                        checked={wantsTransport(draft.transportChoice)}
                                                        disabled={!editable}
                                                        onChange={(checked) => update(row, {transportChoice: checked ? WANTS_TRANSPORT : 'NONE'})}
                                                    />
                                                )}
                                                {wantsTransport(draft.transportChoice) && row.registration && (
                                                    <span className="text-sm text-text-secondary">
                                                        <TransportStatusDetail
                                                            status={row.registration.transportStatus}
                                                            mode={resource.transportMode}
                                                            driverLink={asLinkArray(row._links?.transportDriver)[0]}
                                                        />
                                                    </span>
                                                )}
                                            </span>
                                        )}
                                    </td>
                                )}
                                {showAccommodation && (
                                    <td className="px-3 py-2">
                                        <span className="inline-flex items-center gap-2">
                                            {hasProperty(action, 'accommodationChoice') && (
                                                <CheckboxField
                                                    aria-label={t.sharedAccommodation}
                                                    checked={wantsAccommodation(draft.accommodationChoice)}
                                                    disabled={!editable}
                                                    onChange={(checked) => update(row, {accommodationChoice: checked ? WANTS_ACCOMMODATION : 'NONE'})}
                                                />
                                            )}
                                            <AccommodationChoiceValue
                                                choice={draft.accommodationChoice}
                                                status={row.registration?.accommodationStatus}
                                                showChoice={false}
                                            />
                                        </span>
                                    </td>
                                )}
                                {showInternalNote && (
                                    <td className="px-3 py-2">
                                        <TextField
                                            aria-label={getFieldLabel('internalNote')}
                                            value={draft.internalNote}
                                            disabled={!editable || !hasProperty(action, 'internalNote')}
                                            onChange={(event) => update(row, {internalNote: event.target.value})}
                                        />
                                    </td>
                                )}
                                {showOrisNote && (
                                    <td className="px-3 py-2">
                                        <TextField
                                            aria-label={getFieldLabel('orisNote')}
                                            value={draft.orisNote}
                                            disabled={!editable || !hasProperty(action, 'orisNote')}
                                            onChange={(event) => update(row, {orisNote: event.target.value})}
                                        />
                                    </td>
                                )}
                                <td className="px-3 py-2">
                                    {registered && unregisterAction && !draft.unregister && (
                                        <Button variant="secondary" size="sm" onClick={() => update(row, {unregister: true})}>
                                            {t.markUnregister}
                                        </Button>
                                    )}
                                    {draft.unregister && (
                                        <div className="flex flex-col gap-2">
                                            <span className="text-xs font-medium text-text-primary">{t.markedForUnregister}</span>
                                            {reasonProperty && (
                                                <TextField
                                                    aria-label={t.reason}
                                                    placeholder={t.reason}
                                                    required={reasonProperty.required}
                                                    value={draft.reason}
                                                    onChange={(event) => update(row, {reason: event.target.value})}
                                                />
                                            )}
                                            <Button variant="ghost" size="sm" onClick={() => update(row, {unregister: false, reason: ''})}>
                                                {t.undoUnregister}
                                            </Button>
                                        </div>
                                    )}
                                </td>
                            </tr>
                        );
                    })}
                    </tbody>
                </table>
            </div>

            <div className="flex justify-end">
                <Button variant="primary" onClick={handleSave} disabled={saving} startIcon={<Check className="h-4 w-4"/>}>
                    {saving ? t.saving : t.save}
                </Button>
            </div>
        </div>
    );
};
