import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {Skeleton} from '../../components/UI';
import {ErrorPage} from '../ErrorPage.tsx';
import {labels} from '../../localization';
import type {GetEventResource, GetTransportListResource} from '../../api';
import {toHref} from '../../api/hateoas.ts';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

const CELL = 'border border-border px-3 py-2 print:border-black';
const HEAD = `${CELL} text-left font-semibold`;

type TransportRow = NonNullable<GetTransportListResource['rows']>[number];

type TransportSection = { key: string; title: string; rows: TransportRow[] };

const buildSections = (rows: TransportRow[]): TransportSection[] => {
    const sections: TransportSection[] = [];
    const add = (key: string, title: string, row: TransportRow) => {
        const existing = sections.find(section => section.key === key);
        if (existing) {
            existing.rows.push(row);
        } else {
            sections.push({key, title, rows: [row]});
        }
    };
    const rank = (key: string) => (key === 'BUS' ? 1 : key === 'NOT_SEATED' ? 2 : 0);
    rows.forEach(row => {
        if (row.group === 'CAR') {
            add(`CAR:${row.driverName ?? ''}`, labels.sections.transportCar(row.driverName ?? ''), row);
        } else if (row.group === 'NOT_SEATED') {
            add('NOT_SEATED', labels.sections.transportNotSeated, row);
        } else {
            add('BUS', labels.sections.transportBus, row);
        }
    });
    return sections.sort((a, b) => rank(a.key) - rank(b.key));
};

const TransportTable = ({rows, markSubstitutes = false}: { rows: TransportRow[]; markSubstitutes?: boolean }): ReactElement => (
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
                        <td className={CELL}>{formatPersonName(row, 'firstName')}</td>
                        <td className={CELL}>
                            {formatPersonName(row, 'lastName')}
                            {markSubstitutes && row.substitute && ` ${labels.ui.substituteMark}`}
                        </td>
                        <td className={CELL}>{row.telephone}</td>
                    </tr>
                ))}
            </tbody>
        </table>
    </div>
);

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
    const grouped = eventData?.transportMode === 'CARPOOL' || eventData?.transportMode === 'COMBINED';
    const seated = rows.filter(row => !row.substitute);
    const substitutes = rows.filter(row => row.substitute);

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
                    {labels.ui.transportPeopleCount(list?.count ?? 0)}
                </p>
            </PrintListHeader>

            {grouped && buildSections(rows).map((section, index) => (
                <section key={section.key} aria-labelledby={`transport-section-${index}`} className="flex flex-col gap-2">
                    <h2 id={`transport-section-${index}`} className="text-lg font-semibold print:text-black">
                        {section.title}
                    </h2>
                    <TransportTable rows={section.rows} markSubstitutes/>
                </section>
            ))}

            {!grouped && <TransportTable rows={seated}/>}

            {!grouped && substitutes.length > 0 && (
                <section aria-labelledby="transport-substitutes" className="flex flex-col gap-2">
                    <h2 id="transport-substitutes" className="text-lg font-semibold print:text-black">
                        {labels.sections.transportSubstitutes}
                    </h2>
                    <TransportTable rows={substitutes}/>
                </section>
            )}
        </div>
    );
};
