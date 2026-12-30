/**
 * Reusable component for displaying HAL form templates as modal buttons
 * Shows available forms using HalFormButton components with modal overlays
 * Automatically uses the current page resource if the resource prop is not provided
 */

import {type ReactElement} from 'react';
import {halResource} from '../../api/halResource';
import {useHalPageData} from '../../hooks/useHalPageData';
import {UI_MESSAGES} from '../../constants/messages.ts';
import {HalFormButton} from './HalFormButton.tsx';
import {formsSectionStyles} from '../../theme/designTokens';

/**
 * Props for HalFormsSection component
 */
interface HalFormsSectionProps {
    /** HAL resource whose templates are offered. Defaults to the current page resource. */
    resource?: object;
}

/**
 * Component to display available form templates from a HAL resource
 * Shows all available templates as buttons that open forms in modal overlays
 *
 * @example
 * // Automatic - templates of the current page resource
 * <HalFormsSection />
 *
 * @example
 * // Explicit resource
 * <HalFormsSection resource={item} />
 */
export function HalFormsSection({resource}: HalFormsSectionProps): ReactElement | null {
    const {resourceData} = useHalPageData();

    const actions = halResource(resource ?? resourceData).templates();

    if (actions.length === 0) {
        return null;
    }

    return (
        <div className={formsSectionStyles.container}>
            <h3 className={formsSectionStyles.heading}>{UI_MESSAGES.AVAILABLE_FORMS}</h3>
            <div className={formsSectionStyles.buttonContainer}>
                {actions.map(({name}) => (
                    <HalFormButton
                        key={name}
                        name={name}
                        variant="secondary"
                    />
                ))}
            </div>
        </div>
    );
}
