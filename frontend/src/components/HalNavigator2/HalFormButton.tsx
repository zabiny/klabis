/**
 * Button for a single HAL Forms template of the current resource; opens the form in a modal.
 */

import {type ReactElement, type ReactNode} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useTemplateDialog} from './useTemplateDialog.tsx';
import {HalFormTemplateButton} from './HalFormTemplateButton.tsx';
import type {HalFormFieldFactory} from './halforms';
import {halResource} from '../../api/halResource';
import type {ButtonVariant} from '../UI/Button';

/**
 * Props for HalFormButton component
 */
export interface HalFormButtonProps {
    /** Name of the HAL Forms template to display */
    name: string;

    /** Optional explicit button label — overrides template.title and templateName */
    label?: string;

    /** Optional custom field factory for overriding individual field rendering */
    fieldsFactory?: HalFormFieldFactory;

    /** Optional additional CSS classes passed to the button */
    className?: string;

    /** Optional button variant — defaults to 'primary' */
    variant?: ButtonVariant;

    /** Optional icon rendered before the label */
    icon?: ReactNode;

    /** Optional title shown in the dialog header (overrides template.title) */
    dialogTitle?: string;

    /** When false, suppresses auto-navigation after POST+Location response */
    navigateOnSuccess?: boolean;

    /** Hide the label text — use with icon for icon-only buttons */
    hideLabel?: boolean;
}

/**
 * Renders nothing when the current resource has no template of that name. The button renders the dialog
 * itself, so the dialog sees the nearest HalRouteProvider resource.
 *
 * @example
 * <HalFormButton name="create" />
 */
export function HalFormButton({name, label, fieldsFactory, className, variant, icon, dialogTitle, navigateOnSuccess, hideLabel}: HalFormButtonProps): ReactElement | null {
    const {resourceData} = useHalPageData();
    const templateDialog = useTemplateDialog({
        title: dialogTitle,
        size: '2xl',
        navigateOnSuccess,
        fieldsFactory,
    });
    const action = halResource(resourceData).template(name);

    if (!action) {
        return null;
    }

    return (
        <>
            <HalFormTemplateButton
                template={action.template}
                templateName={name}
                label={label}
                onClick={() => templateDialog.open(action)}
                className={className}
                variant={variant}
                icon={icon}
                hideLabel={hideLabel}
            />
            {templateDialog.dialog}
        </>
    );
}
