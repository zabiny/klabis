import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import type {MemberDetail} from './memberDetailFields';
import {getEnumLabel, labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';

export const MemberDeactivationSection = ({member}: {member: MemberDetail}): ReactElement => (
    <Section title={labels.sections.deactivation}>
        {member.suspensionReason && (
            <DetailRow label="Důvod">
                {getEnumLabel('deactivationReason', member.suspensionReason)}
            </DetailRow>
        )}
        {member.suspendedAt && (
            <DetailRow label="Datum">{formatDate(member.suspendedAt)}</DetailRow>
        )}
        {member.suspensionNote && (
            <DetailRow label="Poznámka">{member.suspensionNote}</DetailRow>
        )}
        {member.suspendedBy && (
            <DetailRow label="Deaktivoval/a">{member.suspendedBy}</DetailRow>
        )}
    </Section>
);
