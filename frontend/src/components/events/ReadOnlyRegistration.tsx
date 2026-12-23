import type {ReactNode} from 'react';
import {getFieldLabel, labels} from '../../localization';
import {renderYesNo} from '../../utils/formatters';
import {formatDateTime} from '../../utils/dateUtils';
import {asLinkArray} from '../../api/hateoas';
import type {HalResourceLinks} from '../../api';
import type {RegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import {Badge, Button, DetailRow} from '../UI';
import {SyncStatusIndicator} from '../sync/SyncStatusIndicator.tsx';
import {TransportChoiceValue} from './TransportChoiceValue';
import {AccommodationChoiceValue} from './AccommodationChoiceValue';
import {MissingInOrisNotice} from './MissingInOrisNotice';

const hasText = (value: unknown): boolean => typeof value === 'string' && value.trim() !== '';

export function ReadOnlyRegistration({registration, memberName, eventContext, onClose, syncLink, actions}: {
    actions?: ReactNode;
    syncLink?: HalResourceLinks;
    registration: Record<string, unknown>;
    memberName: string;
    eventContext: RegistrationDialogData['eventContext'];
    onClose: () => void;
}) {
    const category = (registration.category as {name?: string} | null | undefined)?.name;
    const registeredAt = registration.registeredAt as string | undefined;

    return (
        <div data-testid="event-registration-detail" className="flex flex-col gap-4">
            {registration.missingInOris === true && <MissingInOrisNotice/>}
            {registration.excused === true && (
                <div data-testid="excused-notice">
                    <Badge variant="default">{labels.events.excused}</Badge>
                </div>
            )}
            <SyncStatusIndicator syncLink={syncLink} mode="icon+date"/>
            <dl className="flex flex-col">
                {memberName && <DetailRow label={labels.fields.memberId}>{memberName}</DetailRow>}
                {category && <DetailRow label={labels.events.registrationModal.category}>{category}</DetailRow>}
                {registration.siCardNumber != null && (
                    <DetailRow label={labels.events.registrationModal.siChip}>{String(registration.siCardNumber)}</DetailRow>
                )}
                {registration.wantsToRentSi === true && (
                    <DetailRow label={labels.events.registrationModal.rentSi}>{renderYesNo(true)}</DetailRow>
                )}
                {registration.excused === true && hasText(registration.excuseReason) && (
                    <DetailRow label={labels.events.excuseReason}>{String(registration.excuseReason)}</DetailRow>
                )}
                {registeredAt && (
                    <DetailRow label={labels.tables.registeredAt}>{formatDateTime(registeredAt)}</DetailRow>
                )}
                {registration.transportChoice != null && (
                    <DetailRow label={getFieldLabel('transportChoice')}><TransportChoiceValue
                        choice={registration.transportChoice as string}
                        status={registration.transportStatus as string | undefined}
                        mode={eventContext?.transportMode}
                        driverLink={asLinkArray((registration._links as Record<string, HalResourceLinks> | undefined)?.transportDriver)[0]}
                    /></DetailRow>
                )}
                {registration.accommodationChoice != null && (
                    <DetailRow label={getFieldLabel('accommodationChoice')}><AccommodationChoiceValue
                        choice={registration.accommodationChoice as string}
                        status={registration.accommodationStatus as string | undefined}
                    /></DetailRow>
                )}
                {hasText(registration.internalNote) && (
                    <DetailRow label={getFieldLabel('internalNote')}>{String(registration.internalNote)}</DetailRow>
                )}
                {hasText(registration.orisNote) && (
                    <DetailRow label={getFieldLabel('orisNote')}>{String(registration.orisNote)}</DetailRow>
                )}
            </dl>
            <div className="mt-2 flex items-center justify-end gap-3 border-t border-border pt-4">
                {actions}
                <Button variant="secondary" onClick={onClose}>{labels.buttons.close}</Button>
            </div>
        </div>
    );
}
