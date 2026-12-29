import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail} from './memberDetailFields';
import {labels} from '../../localization';
import {DisplayContactText} from './DisplayContactText.tsx';

interface MemberContactSectionProps {
    member: MemberDetail;
    isEditing: boolean;
    field: FieldRenderer;
}

export const MemberContactSection = ({member, isEditing, field}: MemberContactSectionProps): ReactElement => (
    <Section title={labels.sections.contact} columns={isEditing}>
        <DetailRow label={labels.fields.email}>{field('email', <DisplayContactText contact={member.displayContact?.email}/>)}</DetailRow>
        <DetailRow label={labels.fields.phone}>{field('phone', <DisplayContactText contact={member.displayContact?.phone}/>)}</DetailRow>
    </Section>
);
