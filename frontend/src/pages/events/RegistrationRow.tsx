import type {ReactElement} from 'react';
import clsx from 'clsx';
import {Button} from '../../components/UI';
import {CheckboxField, SelectField, type SelectOption, TextField} from '../../components/UI/forms';
import {halResource} from '../../api/halResource.ts';
import type {GetRegistrationManagementResource} from '../../api';
import {getFieldLabel, labels} from '../../localization';
import {WANTS_ACCOMMODATION, wantsAccommodation} from '../../utils/accommodationChoice';
import {offersCar, WANTS_TRANSPORT, wantsTransport} from '../../utils/transportMode';
import {AccommodationChoiceValue} from '../../components/events/AccommodationChoiceValue';
import {TransportChoiceValue, TransportStatusDetail} from '../../components/events/TransportChoiceValue';
import {asLinkArray} from '../../api/hateoas';
import {formatPersonName} from '../../components/members/formatPersonName';
import {hasProperty, type Row, type RowDraft, writeAction} from './useRegistrationDrafts.ts';

const t = labels.events.registrationManagement;

export interface RegistrationColumns {
    showSiCardNumber: boolean;
    showRent: boolean;
    showCategory: boolean;
    showTransport: boolean;
    showAccommodation: boolean;
    showInternalNote: boolean;
    showOrisNote: boolean;
}

interface RegistrationRowProps {
    row: Row;
    draft: RowDraft;
    error: string | undefined;
    columns: RegistrationColumns;
    categoryOptions: SelectOption[];
    transportMode: GetRegistrationManagementResource['transportMode'];
    onChange: (patch: Partial<RowDraft>) => void;
}

export const RegistrationRow = ({row, draft, error: rowError, columns, categoryOptions, transportMode, onChange}: RegistrationRowProps): ReactElement => {
    const registered = row.registration !== undefined;
    const blocked = !registered && row.blockedReason !== undefined;
    const action = writeAction(row);
    const unregisterAction = halResource(row).template('unregisterFromEvent');
    const editable = !blocked && action !== undefined && !draft.unregister && (registered || draft.selected);
    const name = formatPersonName(row);
    const transportProperty = action?.template.properties.find(property => property.name === 'transportChoice');
    const reasonProperty = unregisterAction?.template.properties.find(property => property.name === 'reason');

    return (
        <tr className={clsx('border-t border-border align-top', blocked && 'opacity-50', draft.unregister && 'bg-warning-subtle')}>
            <td className="px-3 py-2">
                <CheckboxField
                    aria-label={registered ? t.registeredRow(name) : t.selectRow(name)}
                    checked={registered || draft.selected}
                    disabled={registered || blocked || action === undefined}
                    onChange={(checked) => onChange({selected: checked})}
                />
            </td>
            <td className="px-3 py-2">{formatPersonName(row, 'firstName')}</td>
            <td className="px-3 py-2">
                <span data-testid="registration-management-last-name">{formatPersonName(row, 'lastName')}</span>
                {blocked && (
                    <p className="text-xs text-text-muted">
                        {t.blockedReasons[row.blockedReason as string] ?? t.blockedReasonUnknown}
                    </p>
                )}
                {rowError && <p role="alert" className="text-xs text-danger">{rowError}</p>}
            </td>
            {columns.showSiCardNumber && (
                <td className="px-3 py-2">
                    <TextField
                        compact
                        className="num min-w-24"
                        aria-label={t.siCardNumber}
                        value={draft.siCardNumber}
                        disabled={!editable || !hasProperty(action, 'siCardNumber')}
                        onChange={(event) => onChange({siCardNumber: event.target.value})}
                    />
                </td>
            )}
            {columns.showRent && (
                <td className="px-3 py-2">
                    {hasProperty(action, 'wantsToRentSi') && (
                        <CheckboxField
                            aria-label={t.rentSi}
                            checked={draft.wantsToRentSi}
                            disabled={!editable}
                            onChange={(checked) => onChange({wantsToRentSi: checked})}
                        />
                    )}
                </td>
            )}
            {columns.showCategory && (
                <td className="px-3 py-2">
                    <SelectField
                        compact
                        aria-label={t.category}
                        className="min-w-24"
                        options={categoryOptions}
                        placeholder={labels.events.registrationModal.selectCategoryPlaceholder}
                        value={draft.categoryId}
                        disabled={!editable || !hasProperty(action, 'categoryId')}
                        onChange={(event) => onChange({categoryId: event.target.value})}
                    />
                </td>
            )}
            {columns.showTransport && (
                <td className="px-3 py-2">
                    {offersCar(draft.transportChoice) || transportProperty?.readOnly ? (
                        <TransportChoiceValue choice={draft.transportChoice}/>
                    ) : (
                        <span className="inline-flex items-center gap-2">
                            {hasProperty(action, 'transportChoice') && (
                                <CheckboxField
                                    aria-label={t.sharedTransportCheckbox}
                                    title={t.sharedTransportCheckbox}
                                    checked={wantsTransport(draft.transportChoice)}
                                    disabled={!editable}
                                    onChange={(checked) => onChange({transportChoice: checked ? WANTS_TRANSPORT : 'NONE'})}
                                />
                            )}
                            {wantsTransport(draft.transportChoice) && row.registration && (
                                <span className="text-sm text-text-muted">
                                    <TransportStatusDetail
                                        status={row.registration.transportStatus}
                                        mode={transportMode}
                                        driverLink={asLinkArray(row._links?.transportDriver)[0]}
                                    />
                                </span>
                            )}
                        </span>
                    )}
                </td>
            )}
            {columns.showAccommodation && (
                <td className="px-3 py-2">
                    <span className="inline-flex items-center gap-2">
                        {hasProperty(action, 'accommodationChoice') && (
                            <CheckboxField
                                aria-label={t.sharedAccommodation}
                                checked={wantsAccommodation(draft.accommodationChoice)}
                                disabled={!editable}
                                onChange={(checked) => onChange({accommodationChoice: checked ? WANTS_ACCOMMODATION : 'NONE'})}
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
            {columns.showInternalNote && (
                <td className="px-3 py-2">
                    <TextField
                    compact
                        className="min-w-32"
                        aria-label={getFieldLabel('internalNote')}
                        value={draft.internalNote}
                        disabled={!editable || !hasProperty(action, 'internalNote')}
                        onChange={(event) => onChange({internalNote: event.target.value})}
                    />
                </td>
            )}
            {columns.showOrisNote && (
                <td className="px-3 py-2">
                    <TextField
                    compact
                        className="min-w-32"
                        aria-label={getFieldLabel('orisNote')}
                        value={draft.orisNote}
                        disabled={!editable || !hasProperty(action, 'orisNote')}
                        onChange={(event) => onChange({orisNote: event.target.value})}
                    />
                </td>
            )}
            <td className="px-3 py-2">
                {registered && unregisterAction && !draft.unregister && (
                    <Button variant="secondary" size="sm" onClick={() => onChange({unregister: true})}>
                        {t.markUnregister}
                    </Button>
                )}
                {draft.unregister && (
                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-medium text-text">{t.markedForUnregister}</span>
                        {reasonProperty && (
                            <TextField
                    compact
                                aria-label={t.reason}
                                placeholder={t.reason}
                                required={reasonProperty.required}
                                value={draft.reason}
                                onChange={(event) => onChange({reason: event.target.value})}
                            />
                        )}
                        <Button variant="ghost" size="sm" onClick={() => onChange({unregister: false, reason: ''})}>
                            {t.undoUnregister}
                        </Button>
                    </div>
                )}
            </td>
        </tr>
    );
};
