import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail, val} from './memberDetailFields';
import {labels} from '../../localization';

interface MemberSupplementarySectionProps {
    member: MemberDetail;
    isEditing: boolean;
    field: FieldRenderer;
}

export const MemberSupplementarySection = ({member, isEditing, field}: MemberSupplementarySectionProps): ReactElement => (
    <Section title={labels.sections.supplementary}>
        <DetailRow label={labels.fields.chipNumber}>{field('chipNumber', val(member.chipNumber))}</DetailRow>
        <DetailRow label={isEditing ? `${labels.fields.bankAccountNumber} ${labels.ui.optional}` : labels.fields.bankAccountNumber}>
            {field('bankAccountNumber', val(member.bankAccountNumber))}
            {isEditing && (
                <p className="mt-1 text-sm text-text-tertiary">{labels.memberDetail.bankAccountHint}</p>
            )}
        </DetailRow>
        <DetailRow label={labels.fields.dietaryRestrictions}>{field('dietaryRestrictions', val(member.dietaryRestrictions))}</DetailRow>
    </Section>
);
