import type {ReactElement} from 'react';
import {Badge, DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail, val} from './memberDetailFields';
import {labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';

interface MemberDocumentsSectionProps {
    member: MemberDetail;
    isEditing: boolean;
    field: FieldRenderer;
}

export const MemberDocumentsSection = ({member, isEditing, field}: MemberDocumentsSectionProps): ReactElement => {
    const identityCard = member.identityCard;
    const medicalCourse = member.medicalCourse;
    const trainerLicense = member.trainerLicense;
    const refereeLicense = member.refereeLicense;

    return (
        <Section title={labels.sections.documentsAndLicenses}>
            {isEditing ? field('identityCard', null) : (
                <DetailRow label={labels.memberDetail.identityCard}>
                    {identityCard?.cardNumber
                        ? <>{identityCard.cardNumber}{identityCard.validityDate && <span className="text-text-tertiary ml-2">{labels.memberDetail.identityCardValidUntil(formatDate(identityCard.validityDate))}</span>}</>
                        : '\u2014'}
                </DetailRow>
            )}
            <DetailRow label={labels.fields.drivingLicenseGroup}>{field('drivingLicenseGroup', val(member.drivingLicenseGroup))}</DetailRow>
            {isEditing ? (
                <div>
                    <p className="text-sm font-medium text-text-secondary mb-2">{labels.memberDetail.medicalCourse}</p>
                    {field('medicalCourse', null)}
                </div>
            ) : (
                <DetailRow label={labels.memberDetail.medicalCourse}>
                    {medicalCourse?.completionDate ? (
                        <span className="inline-flex items-center gap-2">
                            <Badge variant="success" size="sm">{labels.ui.yes}</Badge>
                            {medicalCourse.validityDate && <span className="text-text-tertiary text-sm">{labels.memberDetail.validUntil(formatDate(medicalCourse.validityDate))}</span>}
                        </span>
                    ) : (
                        <Badge variant="default" size="sm">{labels.ui.no}</Badge>
                    )}
                </DetailRow>
            )}
            {isEditing ? (
                <div>
                    <p className="text-sm font-medium text-text-secondary mb-2">{labels.memberDetail.trainer}</p>
                    {field('trainerLicense', null)}
                </div>
            ) : (
                <DetailRow label={labels.memberDetail.trainer}>
                    {trainerLicense?.level ? (
                        <span className="inline-flex items-center gap-2">
                            <Badge variant="orange" size="sm">{trainerLicense.level}</Badge>
                            {trainerLicense.validityDate && <span className="text-text-tertiary text-sm">{labels.memberDetail.licenseValidUntil(formatDate(trainerLicense.validityDate))}</span>}
                        </span>
                    ) : '\u2014'}
                </DetailRow>
            )}
            {isEditing ? (
                <div>
                    <p className="text-sm font-medium text-text-secondary mb-2">{labels.memberDetail.referee}</p>
                    {field('refereeLicense', null)}
                </div>
            ) : (
                <DetailRow label={labels.memberDetail.referee}>
                    {refereeLicense?.level ? (
                        <span className="inline-flex items-center gap-2">
                            <Badge variant="blue" size="sm">{refereeLicense.level}</Badge>
                            {refereeLicense.validityDate && <span className="text-text-tertiary text-sm">{labels.memberDetail.licenseValidUntil(formatDate(refereeLicense.validityDate))}</span>}
                        </span>
                    ) : '\u2014'}
                </DetailRow>
            )}
        </Section>
    );
};
