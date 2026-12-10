import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {Skeleton} from '../../components/UI';
import {ErrorPage} from '../ErrorPage.tsx';
import {labels} from '../../localization';
import type {GetEventResource, GetTransportListResource} from '../../api';
import {toHref} from '../../api/hateoas.ts';
import {PrintListHeader} from './PrintListHeader.tsx';

const CELL = 'border border-border px-3 py-2 print:border-black';
const HEAD = `${CELL} text-left font-semibold`;

export const TransportListPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const {data: eventData, isLoading: eventLoading, error: eventError} =
        useAuthorizedQuery<GetEventResource>(`/api/events/${eventId}`);

    const transportListLink = eventData?._links?.transportList;
    const transportListUrl = transportListLink ? toHref(transportListLink) : undefined;

    const {data: list, isLoading: listLoading, error: listError} =
        useAuthorizedQuery<GetTransportListResource>(transportListUrl);

    if (eventLoading || listLoading) {
        return <Skeleton/>;
    }

    const error = eventError ?? listError;
    if (error) {
        return <ErrorPage error={error}/>;
    }

    if (eventData && !transportListUrl) {
        return <ErrorPage error={{status: 403}}/>;
    }

    const rows = list?.rows ?? [];

    return (
        <div className="flex flex-col gap-6 print:gap-4">
            <PrintListHeader
                eventId={eventId}
                title={labels.sections.transportList}
                eventName={eventData?.name ?? ''}
                csvUrl={transportListUrl ?? ''}
                csvFallbackFilename="doprava.csv"
            >
                <p className="font-medium text-text-primary print:text-black">
                    {labels.ui.transportPeopleCount(list?.count ?? rows.length)}
                </p>
            </PrintListHeader>

            <div className="overflow-x-auto">
                <table className="w-full border-collapse text-sm print:text-xs print:text-black">
                    <thead>
                        <tr className="bg-bg-secondary print:bg-white print:border-b-2 print:border-black">
                            <th className={HEAD}>{labels.fields.firstName}</th>
                            <th className={HEAD}>{labels.fields.lastName}</th>
                            <th className={HEAD}>{labels.fields.phone}</th>
                        </tr>
                    </thead>
                    <tbody>
                        {rows.map((row, index) => (
                            <tr key={index} className="even:bg-bg-secondary print:even:bg-white print:border-b print:border-black">
                                <td className={CELL}>{row.firstName}</td>
                                <td className={CELL}>{row.lastName}</td>
                                <td className={CELL}>{row.telephone}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
        </div>
    );
};
