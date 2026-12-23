import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import type {MemberDetail} from './memberDetailFields';
import {getEnumLabel, labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';

export const MemberDeactivationSection = ({member}: {member: MemberDetail}): ReactElement => (
    <Section title={labels.sections.deactivation}>
        {member.suspensionReason && (
            <DetailRow label={labels.memberDetail.suspensionReason}>
                {getEnumLabel('deactivationReason', member.suspensionReason)}
            </DetailRow>
        )}
        {member.suspendedAt && (
            <DetailRow label={labels.tables.date}>{formatDate(member.suspendedAt)}</DetailRow>
        )}
        {member.suspensionNote && (
            <DetailRow label={labels.tables.note}>{member.suspensionNote}</DetailRow>
        )}
        {member.suspendedBy && (
            <DetailRow label={labels.memberDetail.suspendedBy}>{member.suspendedBy}</DetailRow>
        )}
    </Section>
);
