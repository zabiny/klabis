import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {Skeleton} from '../../components/UI';
import {ErrorPage} from '../ErrorPage.tsx';
import {labels} from '../../localization';
import type {GetEventResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {toHref} from '../../api/hateoas.ts';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

type RegisteredListItem = components['schemas']['RegisteredListItemDto'];

const CELL = 'border border-border px-3 py-2 print:border-black';
const HEAD = `${CELL} text-left font-semibold`;

const siCardCell = (item: RegisteredListItem): string =>
    item.wantsToRentSi ? labels.ui.rentSi : (item.siCardNumber ?? '');

const participationCell = (item: RegisteredListItem): string => {
    if (!item.participationState) return '';
    const state = labels.enums.participationState[item.participationState];
    return item.excuseReason ? `${state} (${item.excuseReason})` : state;
};

export const RegisteredListPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const {data: eventData, isLoading: eventLoading, error: eventError} =
        useAuthorizedQuery<GetEventResource>(`/api/events/${eventId}`);

    const registeredListLink = eventData?._links?.registeredList;
    const registeredListUrl = registeredListLink ? toHref(registeredListLink) : undefined;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<RegisteredListItem>(registeredListUrl);

    if (eventLoading || listLoading) {
        return <Skeleton/>;
    }

    const error = eventError ?? listError;
    if (error) {
        return <ErrorPage error={error}/>;
    }

    if (eventData && !registeredListUrl) {
        return <ErrorPage error={{status: 403}}/>;
    }

    return (
        <div className="flex flex-col gap-6 print:gap-4">
            <PrintListHeader
                eventId={eventId}
                title={labels.sections.registeredList}
                eventName={eventData?.name ?? ''}
                csvUrl={registeredListUrl ?? ''}
                csvFallbackFilename="prihlaseni.csv"
            />

            <div className="overflow-x-auto">
                <table className="w-full border-collapse text-sm print:text-xs print:text-black">
                    <thead>
                        <tr className="bg-bg-secondary print:bg-white print:border-b-2 print:border-black">
                            <th className={HEAD}>{labels.fields.firstName}</th>
                            <th className={HEAD}>{labels.fields.lastName}</th>
                            <th className={HEAD}>{labels.fields.registrationNumber}</th>
                            <th className={HEAD}>{labels.fields.category}</th>
                            <th className={HEAD}>{labels.tables.siCard}</th>
                            <th className={HEAD}>{labels.tables.participationState}</th>
                            <th className={HEAD}>{labels.tables.note}</th>
                        </tr>
                    </thead>
                    <tbody>
                        {items.map((item) => (
                            <tr key={item.registrationNumber} className="even:bg-bg-secondary print:even:bg-white print:border-b print:border-black">
                                <td className={CELL}>{formatPersonName(item, 'firstName')}</td>
                                <td className={CELL}>{formatPersonName(item, 'lastName')}</td>
                                <td className={CELL}>{item.registrationNumber}</td>
                                <td className={CELL}>{item.category}</td>
                                <td className={CELL}>{siCardCell(item)}</td>
                                <td className={CELL}>{participationCell(item)}</td>
                                <td className={CELL}>{item.internalNote}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
        </div>
    );
};
