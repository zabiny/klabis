import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail, val} from './memberDetailFields';
import {getEnumLabel, labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';
import {countryLabel} from '../../utils/countryName.ts';
import {isCzNationality} from './isCzNationality';
import {BirthNumberConditionalField} from './BirthNumberConditionalField';
import {MaskedBirthNumber} from './MaskedBirthNumber';

interface MemberPersonalInfoSectionProps {
    member: MemberDetail;
    isEditing: boolean;
    field: FieldRenderer;
    // The birth number row also shows for a field the template only synthesises as read-only.
    hasBirthNumberField: boolean;
}

export const MemberPersonalInfoSection = ({member, isEditing, field, hasBirthNumberField}: MemberPersonalInfoSectionProps): ReactElement => (
    <Section title={labels.sections.personalInfo} columns={isEditing}>
        <DetailRow label={labels.fields.firstName}>{field('firstName', val(member.firstName))}</DetailRow>
        <DetailRow label={labels.fields.lastName}>{field('lastName', val(member.lastName))}</DetailRow>
        <DetailRow label={labels.fields.dateOfBirth}>{field('dateOfBirth', val(member.dateOfBirth && formatDate(member.dateOfBirth)))}</DetailRow>
        <DetailRow label={labels.fields.gender}>{field('gender', val(member.gender && getEnumLabel('gender', member.gender)))}</DetailRow>
        <DetailRow label={labels.fields.nationality}>{field('nationality', val(countryLabel(member.nationality)))}</DetailRow>
        {isEditing
            ? hasBirthNumberField && (
                <BirthNumberConditionalField
                    renderInput={(name) => field(name, null)}
                    fallback={val(member.birthNumber && <MaskedBirthNumber value={member.birthNumber}/>)}
                />
            )
            : (isCzNationality(member.nationality) && member.birthNumber && (
                <DetailRow label={labels.fields.birthNumber}>
                    <MaskedBirthNumber value={member.birthNumber}/>
                </DetailRow>
            ))
        }
        {isEditing && (
            <DetailRow label={labels.fields.registrationNumber}>{field('registrationNumber', val(member.registrationNumber))}</DetailRow>
        )}
    </Section>
);
