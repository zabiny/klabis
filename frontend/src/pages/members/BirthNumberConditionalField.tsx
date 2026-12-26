import {type ReactElement, type ReactNode, useEffect} from 'react';
import {useFormikContext} from 'formik';
import {DetailRow} from '../../components/UI';
import {isCzNationality} from './isCzNationality';
import {labels} from '../../localization';

interface BirthNumberConditionalFieldProps {
    renderInput: (name: string) => ReactNode;
    // Used when birthNumber is visible but not editable (e.g. self-editing member without
    // MEMBERS:MANAGE) — renderInput then returns null and the masked value is shown instead.
    fallback?: ReactNode;
}

export const BirthNumberConditionalField = ({renderInput, fallback}: BirthNumberConditionalFieldProps): ReactElement | null => {
    const {values, setFieldValue} = useFormikContext<Record<string, unknown>>();
    const isCz = isCzNationality(values.nationality);

    useEffect(() => {
        if (!isCz && values.birthNumber) {
            setFieldValue('birthNumber', '');
        }
    }, [isCz, setFieldValue, values.birthNumber]);

    if (!isCz) return null;

    return (
        <DetailRow label={labels.fields.birthNumber}>
            {renderInput('birthNumber') ?? fallback}
        </DetailRow>
    );
};
