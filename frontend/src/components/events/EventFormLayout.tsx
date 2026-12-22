import {type ReactElement, type ReactNode, useId} from 'react';
import {labels} from '../../localization';
import {EventAccommodationCapacityFields} from './EventAccommodationCapacityFields.tsx';
import {EventBusCapacityFields} from './EventBusCapacityFields.tsx';
import {EventSiPolicyFields} from './EventSiPolicyFields.tsx';
import {OrisMarker} from './OrisMarker.tsx';
import {FieldLabelAdornmentContext} from '../UI/forms/fieldLabelAdornment.ts';

export interface EventFormLayoutProps {
    /** Renders a template field with its label; also renders the "cancel" and "submit" buttons. */
    renderField: (name: string) => ReactNode;
    /** Renders a template field without a label of its own. */
    renderInput: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
    /** Shown above the form, under the page heading. */
    intro?: ReactNode;
    /** The event is imported from ORIS: the values ORIS owns are marked and explained. */
    orisImported?: boolean;
    /** Shown under the categories. */
    categoriesWarning?: ReactNode;
}

const ORIS_OWNED_FIELDS = new Set(['name', 'eventDate', 'organizer', 'location', 'websiteUrl', 'ranking', 'baseEntryFee']);

const FormSection = ({title, marker, children}: {title: string; marker?: ReactNode; children: ReactNode}): ReactElement => {
    const headingId = useId();
    return (
        <section aria-labelledby={headingId} className="flex flex-col gap-4">
            <div className="flex items-center gap-2 border-b border-border pb-1">
                <h2 id={headingId} className="text-base font-bold text-text-primary">{title}</h2>
                {marker}
            </div>
            {children}
        </section>
    );
};

const FieldPair = ({children}: {children: ReactNode}): ReactElement => (
    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-start empty:hidden">{children}</div>
);

/** Single-column layout shared by the event create and edit forms. */
export const EventFormLayout = ({
    renderField, renderInput, hasField, intro, orisImported = false, categoriesWarning,
}: EventFormLayoutProps): ReactElement => {
    const field = (name: string): ReactNode => hasField(name) ? (
        <div key={name} data-testid={`event-field-${name}`}>
            <FieldLabelAdornmentContext value={orisImported && ORIS_OWNED_FIELDS.has(name) ? <OrisMarker/> : null}>
                {renderField(name)}
            </FieldLabelAdornmentContext>
        </div>
    ) : null;
    const hasAny = (...names: string[]) => names.some(hasField);

    return (
        <div className="flex flex-col gap-4">
            {intro && <p className="text-sm text-text-secondary">{intro}</p>}
            <div className="bg-surface-raised rounded-md border border-border p-4 sm:p-6 flex flex-col gap-8">
                {hasAny('name', 'eventDate', 'organizer', 'location', 'websiteUrl', 'eventTypeId', 'baseEntryFee', 'ranking', 'coordinators') && (
                    <FormSection title={labels.sections.eventBasicInfo}>
                        {field('name')}
                        <FieldPair>{field('eventDate')}{field('organizer')}</FieldPair>
                        <FieldPair>{field('location')}{field('websiteUrl')}</FieldPair>
                        <FieldPair>{field('eventTypeId')}{field('baseEntryFee')}</FieldPair>
                        {field('ranking')}
                        {field('coordinators')}
                    </FormSection>
                )}
                {hasField('deadlines') && (
                    <FormSection title={labels.sections.eventDeadlines} marker={orisImported && <OrisMarker/>}>
                        {renderInput('deadlines')}
                    </FormSection>
                )}
                {hasField('categories') && (
                    <FormSection title={labels.sections.eventCategories}>
                        {orisImported && <p className="text-sm text-text-secondary">{labels.eventForm.orisCategoriesNote}</p>}
                        {renderInput('categories')}
                        {categoriesWarning}
                    </FormSection>
                )}
                {hasAny('transportMode', 'sharedAccommodationEnabled') && (
                    <FormSection title={labels.sections.eventTransportAndAccommodation}>
                        {field('transportMode')}
                        <FieldPair><EventBusCapacityFields renderRow={field}/></FieldPair>
                        {field('sharedAccommodationEnabled')}
                        <FieldPair><EventAccommodationCapacityFields renderRow={field}/></FieldPair>
                    </FormSection>
                )}
                {hasAny('siUsage', 'siRentalAllowed') && (
                    <FormSection title={labels.sections.siPolicy}>
                        <EventSiPolicyFields renderRow={field}/>
                    </FormSection>
                )}
                {hasField('memberInfo') && (
                    <FormSection title={labels.sections.memberInfo}>{renderInput('memberInfo')}</FormSection>
                )}
                <div className="flex flex-col gap-3 sm:flex-row sm:items-center pt-4 border-t border-border">
                    <div className="min-w-0 sm:flex-1 flex flex-col gap-1 text-sm text-text-secondary">
                        {orisImported && (
                            <p className="flex items-center gap-2"><OrisMarker/>{labels.eventForm.orisSyncNote}</p>
                        )}
                        <span>{labels.eventForm.requiredHint}</span>
                    </div>
                    <div className="flex shrink-0 justify-end gap-3">
                        {renderField('cancel')}
                        {renderField('submit')}
                    </div>
                </div>
            </div>
        </div>
    );
};
