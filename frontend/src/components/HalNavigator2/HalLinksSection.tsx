/**
 * Reusable component for displaying HAL resource links
 * Shows available actions grouped by link relationship
 * Automatically uses resourceData._links if links prop is not provided
 */

import {type ReactElement, useCallback} from 'react';
import {useNavigate} from 'react-router-dom';
import type {HalResourceLinks} from '../../api';
import {useHalPageData} from '../../hooks/useHalPageData';
import {HAL_LINK_RELS} from '../../constants/hal.ts';
import {UI_MESSAGES} from '../../constants/messages.ts';
import {toRoutePath} from '../../api/apiPath';
import {linkSectionStyles} from '../../theme/designTokens';
import {Button} from '../UI';
import {getLinkLabel, labels} from '../../localization';

const navLabels: Partial<Record<string, string>> = labels.nav;

interface HalLinksSectionProps {
    /** Links object from HAL resource. If not provided, uses resourceData._links */
    links?: Record<string, HalResourceLinks>;
    /** Callback when a link is clicked. If not provided, uses useNavigate from React Router */
    onNavigate?: (href: string) => void;
}

/**
 * Component to display available links/actions from a HAL resource
 * Filters out self-links and renders clickable buttons for navigation
 *
 * If `links` is not provided, automatically fetches from useHalRoute()._links
 * If `onNavigate` is not provided, uses React Router's useNavigate() hook
 *
 * @example
 * // Automatic - uses resourceData._links and React Router navigation
 * <HalLinksSection />
 *
 * @example
 * // Manual - provides explicit links and handler
 * <HalLinksSection
 *   links={customLinks}
 *   onNavigate={(href) => handleCustomNavigation(href)}
 * />
 */
export function HalLinksSection({
                                    links: propsLinks,
                                    onNavigate: propsOnNavigate
                                }: HalLinksSectionProps): ReactElement | null {
    const {resourceData} = useHalPageData();
    const routerNavigate = useNavigate();

    // Use provided links or fallback to resourceData._links
    const links = propsLinks || resourceData?._links;

    // Memoize default navigation callback to prevent unnecessary re-renders
    const defaultNavigate = useCallback((href: string) => {
        const path = toRoutePath(href);
        routerNavigate(path);
    }, [routerNavigate]);

    // Use provided callback or the memoized default
    const onNavigate = propsOnNavigate || defaultNavigate;

    if (!links || Object.keys(links).length === 0) {
        return null;
    }

    const displayLinks = Object.entries(links)
        .filter((([rel]) => rel !== HAL_LINK_RELS.SELF));

    if (displayLinks.length === 0) {
        return null;
    }

    return (
        <div className={linkSectionStyles.container}>
            <h3 className={linkSectionStyles.heading}>{UI_MESSAGES.AVAILABLE_ACTIONS}</h3>
            <div className={linkSectionStyles.buttonContainer}>
                {displayLinks
                    .map(([rel, link]: [string, HalResourceLinks]) => {
                        const linkArray = Array.isArray(link) ? link : [link];
                        return linkArray.map((l, idx: number) => (
                            <Button
                                key={`${rel}-${idx}`}
                                variant="secondary"
                                size="sm"
                                onClick={() => l.href && onNavigate(l.href)}
                                title={rel}
                            >
                                {getLinkLabel(rel) ?? l.title ?? navLabels[rel] ?? rel}
                            </Button>
                        ));
                    })}
            </div>
        </div>
    );
}
