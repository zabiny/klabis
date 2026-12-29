/**
 * Component for displaying HAL _embedded collections as a table
 * Uses KlabisTableWithQuery to fetch and render data with pagination and sorting
 */

import {labels} from '../../localization'
import {type ReactElement} from 'react'
import {useHalPageData} from '../../hooks/useHalPageData'
import {KlabisTableWithQuery} from '../KlabisTable'
import {ErrorDisplay, Spinner} from '../UI'
import {containerStyles} from '../../theme/designTokens'
import {type SortDirection} from '../../api'
import {parseHalHref, serializeHalHref} from '../../api/hateoas'

/**
 * Props for HalEmbeddedTable component
 */
export interface HalEmbeddedTableProps<T = Record<string, unknown>> {
    /** Callback when a row is clicked */
    onRowClick?: (item: T) => void

    /** Default column to sort by */
    defaultOrderBy?: string

    /** Default sort direction (asc or desc) */
    defaultOrderDirection?: SortDirection

    /** Message to display when no data is available */
    emptyMessage?: string

    /** Hide columns where all values are empty */
    hideEmptyColumns?: boolean

    /** Content of a row on a small screen */
    renderMobileItem?: (item: T) => React.ReactNode

    /** Stable identifier for this table — enables sort persistence in localStorage */
    tableId?: string

    /** Query of the table request: replaces the whole query of the self link, even when empty. string[] values are sent as multi-value params. */
    extraParams?: Record<string, string | string[]>

    /** Column definitions (TableCell components) */
    children: React.ReactNode
}

/**
 * Component for displaying HAL _embedded collections in a table format
 *
 * Automatically fetches data from the current resource's _embedded property
 * and displays it using KlabisTableWithQuery with pagination and sorting support.
 *
 * @example
 * // Display members from the resource's embedded collection
 * <HalEmbeddedTable
 *   defaultOrderBy="lastName"
 *   defaultOrderDirection="asc"
 *   onRowClick={(member) => navigate(`/members/${member.id}`)}
 * >
 *   <TableCell column="firstName" sortable>Jméno</TableCell>
 *   <TableCell column="lastName" sortable>Příjmení</TableCell>
 *   <TableCell column="registrationNumber">Reg. číslo</TableCell>
 * </HalEmbeddedTable>
 */
export function HalEmbeddedTable<T extends object = Record<string, unknown>>({
                                                                              onRowClick,
                                                                              defaultOrderBy,
                                                                              defaultOrderDirection = 'asc',
                                                                              emptyMessage = labels.tables.empty,
                                                                              hideEmptyColumns,
                                                                              tableId,
                                                                              extraParams,
                                                                              renderMobileItem,
                                                                              children,
                                                                          }: HalEmbeddedTableProps<T>): ReactElement {
    const {getResourceLink, isLoading} = useHalPageData()

    // Extract self link from HAL resource
    const selfLink = getResourceLink();

    if (isLoading) {
        return (
            <div className={containerStyles.loadingContainer}>
                <Spinner/>
                <span>{labels.tables.loading}</span>
            </div>
        )
    }

    // Show error state if self link is not available
    if (!selfLink || !selfLink.href) {
        const error = new Error('Self link not found in resource data - cannot fetch table data')
        console.error('Failed to fetch table data:', error)
        return (
            <ErrorDisplay
                error={error}
                title={labels.errors.loadDataFailed}
            />
        )
    }

    const tableLinkHref = (() => {
        if (!extraParams) return selfLink.href;
        const url = parseHalHref(selfLink.href);
        // The self link may still carry the previous filter while the page resource reloads.
        url.search = '';
        Object.entries(extraParams).forEach(([key, value]) => {
            if (Array.isArray(value)) {
                value.forEach((v) => url.searchParams.append(key, v));
            } else {
                url.searchParams.set(key, value);
            }
        });
        return serializeHalHref(url);
    })();

    const tableLink = {href: tableLinkHref};

    return (
        <KlabisTableWithQuery<T>
            link={tableLink}
            onRowClick={onRowClick}
            defaultOrderBy={defaultOrderBy}
            defaultOrderDirection={defaultOrderDirection}
            emptyMessage={emptyMessage}
            hideEmptyColumns={hideEmptyColumns}
            renderMobileItem={renderMobileItem}
            tableId={tableId}
        >
            {children}
        </KlabisTableWithQuery>
    )
}
