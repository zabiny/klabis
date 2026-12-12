import {type ReactElement, type ReactNode, useEffect} from 'react';
import {useFormikContext} from 'formik';
import {DetailRow} from '../../components/UI';
import {useNow} from '../../hooks/useNow.ts';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import type {components} from '../../api/klabisApi';
import {labels} from '../../localization';
import {Section} from './MemberSection.tsx';
import {isMinorOnDate} from './registrationAge.ts';

type LegalGuardianProfile = components['schemas']['LegalGuardianResponse'];

interface RegistrationSectionProps {
    renderInput: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
}

interface RegistrationGuardianSectionsProps extends RegistrationSectionProps {
    initialTakeOverId?: string;
}

const useIsMinor = (): boolean | undefined => {
    const {values} = useFormikContext<Record<string, unknown>>();
    const now = useNow();
    return isMinorOnDate(values.dateOfBirth, now);
};

/** Backend requires own email and phone only for adults, so the required mark follows the age. */
export const RegistrationContactSection = ({renderInput, hasField}: RegistrationSectionProps): ReactElement => {
    const isMinor = useIsMinor();
    const mark = (label: string) => isMinor === false ? `${label} *` : label;
    return (
        <Section title={labels.sections.contact}>
            {hasField('email') && <DetailRow label={mark(labels.fields.email)}>{renderInput('email')}</DetailRow>}
            {hasField('phone') && <DetailRow label={mark(labels.fields.phone)}>{renderInput('phone')}</DetailRow>}
            {isMinor === true && (
                <p className="text-xs text-text-secondary pt-2">{labels.ui.registrationMinorContactHint}</p>
            )}
        </Section>
    );
};

export const RegistrationGuardianSections = ({renderInput, hasField, initialTakeOverId}: RegistrationGuardianSectionsProps): ReactElement | null => {
    const {values, setFieldValue} = useFormikContext<Record<string, unknown>>();
    const isMinor = useIsMinor();
    const takeoverId = typeof values.legalGuardianUserId === 'string' ? values.legalGuardianUserId : '';
    const hasGuardianValue = Array.isArray(values.legalGuardians) && values.legalGuardians.length > 0;

    useEffect(() => {
        if (initialTakeOverId) void setFieldValue('legalGuardianUserId', initialTakeOverId);
    }, [initialTakeOverId, setFieldValue]);

    useEffect(() => {
        if (isMinor === false && hasGuardianValue) void setFieldValue('legalGuardians', []);
    }, [isMinor, hasGuardianValue, setFieldValue]);

    const {data: profile} = useAuthorizedQuery<LegalGuardianProfile>(`/legal-guardians/${takeoverId}`, {
        enabled: takeoverId !== '',
    });

    useEffect(() => {
        if (!profile) return;
        void setFieldValue('firstName', profile.firstName);
        void setFieldValue('lastName', profile.lastName);
        void setFieldValue('email', profile.email);
        void setFieldValue('phone', profile.phone);
    }, [profile, setFieldValue]);

    const showGuardians = isMinor === true && hasField('legalGuardians');
    const showTakeover = hasField('legalGuardianUserId');
    if (!showGuardians && !showTakeover) return null;
    return (
        <>
            {showGuardians && (
                <Section title={labels.sections.legalGuardians}>
                    <p className="text-xs text-text-secondary pb-2">{labels.ui.registrationGuardiansRequiredHint}</p>
                    {renderInput('legalGuardians')}
                </Section>
            )}
            {showTakeover && (
                <Section title={labels.sections.legalGuardianTakeover}>
                    <p className="text-xs text-text-secondary pb-2">{labels.ui.registrationTakeoverHint}</p>
                    <DetailRow label={labels.fields.legalGuardianUserId}>{renderInput('legalGuardianUserId')}</DetailRow>
                </Section>
            )}
        </>
    );
};
