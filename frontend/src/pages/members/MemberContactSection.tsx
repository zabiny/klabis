import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail} from './memberDetailFields';
import {labels} from '../../localization';
import {DisplayContactText} from './DisplayContactText.tsx';

interface MemberContactSectionProps {
    member: MemberDetail;
    field: FieldRenderer;
}

export const MemberContactSection = ({member, field}: MemberContactSectionProps): ReactElement => (
    <Section title={labels.sections.contact}>
        <DetailRow label={labels.fields.email}>{field('email', <DisplayContactText contact={member.displayContact?.email}/>)}</DetailRow>
        <DetailRow label={labels.fields.phone}>{field('phone', <DisplayContactText contact={member.displayContact?.phone}/>)}</DetailRow>
    </Section>
);
