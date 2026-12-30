import type {ReactElement} from 'react';
import {FileX, Pencil, Undo2, UserMinus} from 'lucide-react';
import type {GetRegistrationResource, HalResourceLinks, Link as HalLink} from '../../api';
import {asLinkArray} from '../../api/hateoas';
import {halResource} from '../../api/halResource';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {useTemplateDialog} from '../HalNavigator2/useTemplateDialog';
import {Badge, Button, DetailRow, SectionCard} from '../UI';
import {getFieldLabel, labels} from '../../localization';
import {formatDateTime} from '../../utils/dateUtils';
import {renderYesNo} from '../../utils/formatters';
import {TransportChoiceValue} from './TransportChoiceValue';
import type {TransportMode} from '../../utils/transportMode';
import {AccommodationChoiceValue} from './AccommodationChoiceValue';

interface OwnRegistrationColumnProps {
    ownRegistrationLink: HalResourceLinks;
    transportMode?: TransportMode;
    onEdit: (registration: HalLink) => void;
    onUnregister: (registration: HalLink) => void;
    className?: string;
}

const hasText = (value: unknown): value is string => typeof value === 'string' && value.trim() !== '';

export const OwnRegistrationColumn = ({ownRegistrationLink, transportMode, onEdit, onUnregister, className}: OwnRegistrationColumnProps): ReactElement | null => {
    const href = asLinkArray(ownRegistrationLink)[0]?.href;
    const {data: registration} = useAuthorizedQuery<GetRegistrationResource>(href, {retry: false});
    const actionDialog = useTemplateDialog({size: 'md'});

    if (!registration || !href) return null;

    const actions = halResource(registration);
    const editAction = actions.template('editRegistration');
    const unregisterAction = actions.template('unregisterFromEvent');
    const excuseAction = actions.template('excuseRegistration');
    const withdrawExcuseAction = actions.template('withdrawExcuse');
    const registrationLink: HalLink = {href};
    const category = registration.category?.name;
    const driverLink = asLinkArray(registration._links?.transportDriver)[0];

    return (
        <SectionCard title={labels.sections.ownRegistration} caption data-testid="own-registration" className={className}>
            {registration.excused === true && (
                <div className="mb-2"><Badge variant="default">{labels.events.excused}</Badge></div>
            )}
            <dl>
                {category && <DetailRow label={labels.events.registrationModal.category}>{category}</DetailRow>}
                {registration.siCardNumber != null && (
                    <DetailRow label={labels.events.registrationModal.siChip}>{String(registration.siCardNumber)}</DetailRow>
                )}
                {registration.wantsToRentSi === true && (
                    <DetailRow label={labels.events.registrationModal.rentSi}>{renderYesNo(true)}</DetailRow>
                )}
                {registration.excused === true && hasText(registration.excuseReason) && (
                    <DetailRow label={labels.events.excuseReason}>{registration.excuseReason}</DetailRow>
                )}
                {registration.registeredAt && (
                    <DetailRow label={labels.tables.registeredAt}>{formatDateTime(registration.registeredAt)}</DetailRow>
                )}
                {registration.transportChoice != null && (
                    <DetailRow label={getFieldLabel('transportChoice')}>
                        <TransportChoiceValue
                            choice={registration.transportChoice}
                            status={registration.transportStatus}
                            mode={transportMode}
                            driverLink={driverLink}
                        />
                    </DetailRow>
                )}
                {registration.accommodationChoice != null && (
                    <DetailRow label={getFieldLabel('accommodationChoice')}>
                        <AccommodationChoiceValue
                            choice={registration.accommodationChoice}
                            status={registration.accommodationStatus}
                        />
                    </DetailRow>
                )}
                {hasText(registration.internalNote) && (
                    <DetailRow label={getFieldLabel('internalNote')}>{registration.internalNote}</DetailRow>
                )}
                {hasText(registration.orisNote) && (
                    <DetailRow label={getFieldLabel('orisNote')}>{registration.orisNote}</DetailRow>
                )}
            </dl>
            {(editAction || unregisterAction || excuseAction || withdrawExcuseAction) && (
                <div className="mt-4 flex flex-wrap gap-3">
                    {editAction && (
                        <Button variant="secondary" startIcon={<Pencil className="w-4 h-4"/>} onClick={() => onEdit(registrationLink)}>
                            {labels.templates.editRegistration}
                        </Button>
                    )}
                    {excuseAction && (
                        <Button variant="secondary" startIcon={<FileX className="w-4 h-4"/>} onClick={() => actionDialog.open(excuseAction)}>
                            {labels.templates.excuseRegistration}
                        </Button>
                    )}
                    {withdrawExcuseAction && (
                        <Button variant="secondary" startIcon={<Undo2 className="w-4 h-4"/>} onClick={() => actionDialog.open(withdrawExcuseAction)}>
                            {labels.templates.withdrawExcuse}
                        </Button>
                    )}
                    {unregisterAction && (
                        <Button variant="warning-ghost" startIcon={<UserMinus className="w-4 h-4"/>} onClick={() => onUnregister(registrationLink)}>
                            {labels.buttons.unregister}
                        </Button>
                    )}
                </div>
            )}
            {actionDialog.dialog}
        </SectionCard>
    );
};
