import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useEventSubresource} from '../../hooks/useEventSubresource.ts';
import {EventSubresourceGate} from './EventSubresourceGate.tsx';
import {PrintTable} from './PrintTable.tsx';
import {labels} from '../../localization';
import type {GetTransportListResource} from '../../api';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {transportModeAllowsCars} from '../../utils/transportMode.ts';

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
    <PrintTable
        mobileLines={[[2]]}
        headers={[labels.fields.firstName, labels.fields.lastName, labels.fields.phone]}
        rows={rows.map((row, index) => ({
            key: index,
            cells: [
                formatPersonName(row, 'firstName'),
                <>
                    {formatPersonName(row, 'lastName')}
                    {markSubstitutes && row.substitute && ` ${labels.ui.substituteMark}`}
                </>,
                row.telephone,
            ],
        }))}
    />
);

export const TransportListPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const subresource = useEventSubresource(eventId, 'transportList');
    const {event: eventData, url: transportListUrl} = subresource;

    const {data: list, isLoading: listLoading, error: listError} =
        useAuthorizedQuery<GetTransportListResource>(transportListUrl);

    const rows = list?.rows ?? [];
    const grouped = transportModeAllowsCars(eventData?.transportMode);
    const seated = rows.filter(row => !row.substitute);
    const substitutes = rows.filter(row => row.substitute);

    return (
        <EventSubresourceGate subresource={subresource} isLoading={listLoading} error={listError}>
            {() => (
                <div className="flex flex-col gap-6 print:gap-4">
                    <PrintListHeader
                        eventId={eventId}
                        title={labels.sections.transportList}
                        eventName={eventData?.name ?? ''}
                        csvUrl={transportListUrl ?? ''}
                        csvFallbackFilename="doprava.csv"
                    >
                        <p className="font-semibold text-text print:text-text">
                            {labels.ui.transportPeopleCount(list?.count ?? 0)}
                        </p>
                    </PrintListHeader>

                    {grouped && buildSections(rows).map((section, index) => (
                        <section key={section.key} aria-labelledby={`transport-section-${index}`} className="flex flex-col gap-2">
                            <h2 id={`transport-section-${index}`} className="text-lg font-semibold text-text print:text-text">
                                {section.title}
                            </h2>
                            <TransportTable rows={section.rows} markSubstitutes/>
                        </section>
                    ))}

                    {!grouped && <TransportTable rows={seated}/>}

                    {!grouped && substitutes.length > 0 && (
                        <section aria-labelledby="transport-substitutes" className="flex flex-col gap-2">
                            <h2 id="transport-substitutes" className="text-lg font-semibold text-text print:text-text">
                                {labels.sections.transportSubstitutes}
                            </h2>
                            <TransportTable rows={substitutes}/>
                        </section>
                    )}
                </div>
            )}
        </EventSubresourceGate>
    );
};
