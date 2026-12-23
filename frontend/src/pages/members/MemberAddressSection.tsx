import type {ReactElement} from 'react';
import {DetailRow} from '../../components/UI';
import {Section} from './MemberSection';
import {type FieldRenderer, type MemberDetail, val} from './memberDetailFields';
import {labels} from '../../localization';
import {countryLabel} from '../../utils/countryName.ts';

interface MemberAddressSectionProps {
    member: MemberDetail;
    isEditing: boolean;
    field: FieldRenderer;
}

export const MemberAddressSection = ({member, isEditing, field}: MemberAddressSectionProps): ReactElement => {
    const address = member.address;

    return (
        <Section title={labels.sections.address}>
            {isEditing ? field('address', null) : (
                address ? (
                    <>
                        <DetailRow label={labels.memberDetail.street}>{val(address.street)}</DetailRow>
                        <DetailRow label={labels.memberDetail.city}>{val(address.city)}</DetailRow>
                        <DetailRow label={labels.memberDetail.postalCode}>{val(address.postalCode)}</DetailRow>
                        <DetailRow label={labels.memberDetail.country}>{val(countryLabel(address.country))}</DetailRow>
                    </>
                ) : <span className="text-sm text-text-tertiary">{'\u2014'}</span>
            )}
        </Section>
    );
};
