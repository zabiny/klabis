import {useState} from 'react';
import {useQueryClient} from '@tanstack/react-query';
import {invalidateAuthorizedQueries} from '../../hooks/useAuthorizedFetch.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {authorizedFetch} from '../../api/authorizedFetch.ts';
import {halResource, type HalTemplateAction} from '../../api/halResource.ts';
import type {GetRegistrationManagementRowsItemResource} from '../../api';
import {describeFormErrorInline, labels, withTemplateFieldPrompts} from '../../localization';
import {fieldLabel} from '../../components/HalNavigator2/halforms/fields/fieldLabel.ts';
import type {AccommodationChoice} from '../../utils/accommodationChoice';
import {offersCar, type TransportChoice} from '../../utils/transportMode';

export type Row = GetRegistrationManagementRowsItemResource;

export interface RowDraft {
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

export const writeAction = (row: Row): HalTemplateAction | undefined => {
    const resource = halResource(row);
    return row.registration ? resource.template('editRegistration') : resource.template('registerForEvent');
};

export const hasProperty = (action: HalTemplateAction | undefined, name: string): boolean =>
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

const fieldPrompts = ({name, template}: HalTemplateAction): Record<string, string> =>
    Object.fromEntries(withTemplateFieldPrompts(template, name).properties.map(p => [p.name, fieldLabel(p)]));

/** Edited values per row and their saving one by one; a failed row keeps its values and shows its error. */
export const useRegistrationDrafts = (rows: Row[], onSaved: () => void) => {
    const queryClient = useQueryClient();
    const {addToast} = useToast();

    const [drafts, setDrafts] = useState<Record<string, RowDraft>>({});
    const [rowErrors, setRowErrors] = useState<Record<string, string>>({});
    const [saving, setSaving] = useState(false);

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
                errors[row.memberId] = describeFormErrorInline(error, fieldPrompts(request.action));
            }
        }
        setRowErrors(errors);
        setDrafts(current => Object.fromEntries(Object.entries(current).filter(([id]) => !succeeded.includes(id))));
        setSaving(false);
        if (succeeded.length > 0) {
            addToast(t.savedCount(succeeded.length), 'success');
            void invalidateAuthorizedQueries(queryClient).catch(() => undefined);
            onSaved();
        }
    };

    return {draftOf, update, rowErrors, saving, save: handleSave};
};
