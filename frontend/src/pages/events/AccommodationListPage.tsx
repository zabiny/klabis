import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useEventSubresource} from '../../hooks/useEventSubresource.ts';
import {EventSubresourceGate} from './EventSubresourceGate.tsx';
import {PrintTable} from './PrintTable.tsx';
import {labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';
import type {components} from '../../api/klabisApi';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

type AccommodationListItem = components['schemas']['AccommodationListItemDto'];

function formatAddress(item: AccommodationListItem): string | null {
    const parts = [
        item.addressStreet,
        item.addressCity,
        item.addressPostalCode,
        item.addressCountry,
    ].filter(Boolean);
    return parts.length > 0 ? parts.join(', ') : null;
}

const NOT_PROVIDED = labels.ui.notProvided;

export const AccommodationListPage = (): ReactElement => {
    const {id: eventId} = useParams<{id: string}>();

    const subresource = useEventSubresource(eventId, 'accommodation-list');
    const {event: eventData, url: accommodationListUrl} = subresource;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<AccommodationListItem>(accommodationListUrl);

    const renderTable = (rows: AccommodationListItem[]) => (
        <PrintTable
            mobileLines={[[2, 3], [4], [5]]}
            labelledColumns={[2, 3, 4]}
            headers={[
                labels.fields.firstName,
                labels.fields.lastName,
                labels.tables.identityCardNumber,
                labels.tables.identityCardValidityDate,
                labels.tables.dateOfBirth,
                labels.tables.address,
            ]}
            rows={rows.map((item, index) => ({
                key: index,
                cells: [
                    formatPersonName(item, 'firstName'),
                    formatPersonName(item, 'lastName'),
                    item.identityCardNumber ?? NOT_PROVIDED,
                    item.identityCardValidityDate ? formatDate(item.identityCardValidityDate) : NOT_PROVIDED,
                    item.dateOfBirth ? formatDate(item.dateOfBirth) : NOT_PROVIDED,
                    formatAddress(item) ?? NOT_PROVIDED,
                ],
            }))}
        />
    );

    const bedHolders = items.filter(item => !item.substitute);
    const substitutes = items.filter(item => item.substitute);

    return (
        <EventSubresourceGate subresource={subresource} isLoading={listLoading} error={listError}>
            {() => (
                <div className="flex flex-col gap-6 print:gap-4">
                    <PrintListHeader
                        eventId={eventId}
                        title={labels.sections.accommodationList}
                        eventName={eventData?.name ?? ''}
                        csvUrl={accommodationListUrl ?? ''}
                        csvFallbackFilename="ubytovani.csv"
                    />

                    {renderTable(bedHolders)}

                    {substitutes.length > 0 && (
                        <section className="flex flex-col gap-2">
                            <h2 className="text-lg font-semibold text-text print:text-black">{labels.ui.accommodationSubstitutesHeading}</h2>
                            {renderTable(substitutes)}
                        </section>
                    )}
                </div>
            )}
        </EventSubresourceGate>
    );
};
