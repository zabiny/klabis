import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {Skeleton} from '../../components/UI';
import {ErrorPage} from '../ErrorPage.tsx';
import {labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';
import type {GetEventResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {toHref} from '../../api/hateoas.ts';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

type AccommodationListItem = components['schemas']['AccommodationListItemDto'];
type EventData = GetEventResource;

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

    const eventUrl = `/api/events/${eventId}`;

    const {data: eventData, isLoading: eventLoading, error: eventError} =
        useAuthorizedQuery<EventData>(eventUrl);

    const accommodationListLink = eventData?._links?.['accommodation-list'];
    const accommodationListUrl = accommodationListLink ? toHref(accommodationListLink) : undefined;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<AccommodationListItem>(accommodationListUrl);

    if (eventLoading || listLoading) {
        return <Skeleton/>;
    }

    const error = eventError ?? listError;
    if (error) {
        return <ErrorPage error={error}/>;
    }

    if (eventData && !accommodationListUrl) {
        return <ErrorPage error={{status: 403}}/>;
    }

    const renderTable = (rows: AccommodationListItem[]) => (
                <div className="overflow-x-auto">
                    <table className="w-full border-collapse text-sm print:text-xs print:text-black">
                        <thead>
                            <tr className="bg-bg-secondary print:bg-white print:border-b-2 print:border-black">
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.fields.firstName}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.fields.lastName}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.tables.identityCardNumber}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.tables.identityCardValidityDate}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.tables.dateOfBirth}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold print:border-black">{labels.tables.address}</th>
                            </tr>
                        </thead>
                        <tbody>
                            {rows.map((item, index) => {
                                const address = formatAddress(item);
                                return (
                                    <tr key={index} className="even:bg-bg-secondary print:even:bg-white print:border-b print:border-black">
                                        <td className="border border-border px-3 py-2 print:border-black">{formatPersonName(item, 'firstName')}</td>
                                        <td className="border border-border px-3 py-2 print:border-black">{formatPersonName(item, 'lastName')}</td>
                                        <td className="border border-border px-3 py-2 print:border-black">{item.identityCardNumber ?? NOT_PROVIDED}</td>
                                        <td className="border border-border px-3 py-2 print:border-black">{item.identityCardValidityDate ? formatDate(item.identityCardValidityDate) : NOT_PROVIDED}</td>
                                        <td className="border border-border px-3 py-2 print:border-black">{item.dateOfBirth ? formatDate(item.dateOfBirth) : NOT_PROVIDED}</td>
                                        <td className="border border-border px-3 py-2 print:border-black">{address ?? NOT_PROVIDED}</td>
                                    </tr>
                                );
                            })}
                        </tbody>
                    </table>
                </div>
    );

    const bedHolders = items.filter(item => !item.substitute);
    const substitutes = items.filter(item => item.substitute);

    return (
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
                    <h2 className="text-lg font-semibold print:text-black">{labels.ui.accommodationSubstitutesHeading}</h2>
                    {renderTable(substitutes)}
                </section>
            )}
        </div>
    );
};
