import {getIn, useFormikContext} from "formik";
import type React from "react";
import type {ReactNode} from "react";
import type {HalFormsProperty} from "../../../api";
import type {RenderMode} from "./types.ts";
import {fieldLabel} from "./fields/fieldLabel.ts";
import {FieldWrapper} from "../../UI/forms";

function formatReadOnlyValue(rawValue: unknown): string {
    if (rawValue == null || rawValue === '') {
        return '\u2014';
    } else if (Array.isArray(rawValue)) {
        return rawValue.join(', ');
    } else if (typeof rawValue === 'object') {
        return JSON.stringify(rawValue);
    } else {
        return String(rawValue);
    }
}

// Shared wrapper/dash/renderMode shell for read-only field display \u2014 value
// resolution differs per field type (e.g. HalFormsMemberId resolves an id to a
// name instead of stringifying the raw form value), so only the shell is shared.
export const ReadOnlyDisplay: React.FC<{ label?: string, value: ReactNode, renderMode?: RenderMode }> = ({
    label,
    value,
    renderMode = 'field',
}) => {
    if (renderMode === 'field') {
        return (
            <FieldWrapper label={label}>
                <span className="py-2.5 text-text-primary">{value}</span>
            </FieldWrapper>
        );
    }
    return <span className="text-text-primary">{value}</span>;
};

export const ReadOnlyField: React.FC<{ prop: HalFormsProperty, renderMode: RenderMode }> = ({prop, renderMode}) => {
    const {values} = useFormikContext<Record<string, unknown>>();
    const rawValue = getIn(values, prop.name);
    return <ReadOnlyDisplay
        label={renderMode === 'field' ? fieldLabel(prop) : undefined}
        value={formatReadOnlyValue(rawValue)}
        renderMode={renderMode}
    />;
};
