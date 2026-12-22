import {type ReactElement, type ReactNode, useId} from 'react';
import {labels} from '../../localization';
import {EventAccommodationCapacityFields} from './EventAccommodationCapacityFields.tsx';
import {EventBusCapacityFields} from './EventBusCapacityFields.tsx';
import {EventSiPolicyFields} from './EventSiPolicyFields.tsx';

export interface EventFormLayoutProps {
    /** Renders a template field with its label; also renders the "cancel" and "submit" buttons. */
    renderField: (name: string) => ReactNode;
    /** Renders a template field without a label of its own. */
    renderInput: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
    /** Shown above the form, under the page heading. */
    intro?: ReactNode;
}

const FormSection = ({title, children}: {title: string; children: ReactNode}): ReactElement => {
    const headingId = useId();
    return (
        <section aria-labelledby={headingId} className="flex flex-col gap-4">
            <h2 id={headingId} className="text-base font-bold text-text-primary border-b border-border pb-1">{title}</h2>
            {children}
        </section>
    );
};

const FieldPair = ({children}: {children: ReactNode}): ReactElement => (
    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-start empty:hidden">{children}</div>
);

/** Single-column layout shared by the event create and edit forms. */
export const EventFormLayout = ({renderField, renderInput, hasField, intro}: EventFormLayoutProps): ReactElement => {
    const field = (name: string): ReactNode => hasField(name) ? <div key={name}>{renderField(name)}</div> : null;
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
                    <FormSection title={labels.sections.eventDeadlines}>{renderInput('deadlines')}</FormSection>
                )}
                {hasField('categories') && (
                    <FormSection title={labels.sections.eventCategories}>{renderInput('categories')}</FormSection>
                )}
                {hasAny('transportMode', 'sharedAccommodationEnabled') && (
                    <FormSection title={labels.sections.eventTransportAndAccommodation}>
                        {field('transportMode')}
                        <FieldPair><EventBusCapacityFields renderRow={field} hasField={hasField}/></FieldPair>
                        {field('sharedAccommodationEnabled')}
                        <FieldPair><EventAccommodationCapacityFields renderRow={field} hasField={hasField}/></FieldPair>
                    </FormSection>
                )}
                {hasAny('siUsage', 'siRentalAllowed') && (
                    <FormSection title={labels.sections.siPolicy}>
                        <EventSiPolicyFields renderRow={field} hasField={hasField}/>
                    </FormSection>
                )}
                {hasField('memberInfo') && (
                    <FormSection title={labels.sections.memberInfo}>{renderInput('memberInfo')}</FormSection>
                )}
                <div className="flex flex-wrap items-center justify-end gap-3 pt-4 border-t border-border">
                    <span className="mr-auto text-sm text-text-secondary">{labels.eventForm.requiredHint}</span>
                    {renderField('cancel')}
                    {renderField('submit')}
                </div>
            </div>
        </div>
    );
};
