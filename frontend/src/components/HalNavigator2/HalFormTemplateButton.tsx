/**
 * Shared presentational component for HAL Forms template button
 * Used by both HalFormButton and HalFormsSection
 */

import type {ReactElement, ReactNode} from 'react';
import type {HalFormsTemplate} from '../../api';
import {Button} from '../UI';
import type {ButtonVariant} from '../UI/Button';
import {templateLabel} from '../../localization';

export interface HalFormTemplateButtonProps {
    /** The HAL Forms template */
    template: HalFormsTemplate;

    /** The template name (used as fallback if template.title is not set) */
    templateName: string;

    /** Click handler */
    onClick: () => void;

    /** Optional explicit label — overrides template.title and templateName */
    label?: string;

    /** Optional additional CSS classes */
    className?: string;

    /** Optional button variant — defaults to 'primary' */
    variant?: ButtonVariant;

    /** Optional icon rendered before the label */
    icon?: ReactNode;

    /** Hide the label text — use with icon for icon-only buttons */
    hideLabel?: boolean;
}

/**
 * Button component for displaying a HAL Forms template action
 * Pure presentational component with consistent styling
 *
 * @example
 * <HalFormTemplateButton
 *   template={template}
 *   templateName="create"
 *   onClick={() => handleClick()}
 * />
 */
export function HalFormTemplateButton({
                                          template,
                                          templateName,
                                          onClick,
                                          label,
                                          className = '',
                                          variant = 'primary',
                                          icon,
                                          hideLabel = false,
                                      }: HalFormTemplateButtonProps): ReactElement {
    const displayText = label || templateLabel(templateName, template);

    return (
        <Button
            onClick={onClick}
            variant={variant}
            size="sm"
            className={className}
            title={displayText}
            aria-label={hideLabel ? displayText : undefined}
            data-testid={`form-template-button-${templateName}`}
            startIcon={hideLabel ? undefined : icon}
        >
            {hideLabel ? <span className="inline-flex">{icon}</span> : displayText}
        </Button>
    );
}
