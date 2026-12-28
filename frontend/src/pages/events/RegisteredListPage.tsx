import {type ReactElement} from 'react';
import {useParams} from 'react-router-dom';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useEventSubresource} from '../../hooks/useEventSubresource.ts';
import {EventSubresourceGate} from './EventSubresourceGate.tsx';
import {PrintTable} from './PrintTable.tsx';
import {labels} from '../../localization';
import type {components} from '../../api/klabisApi';
import {PrintListHeader} from './PrintListHeader.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

type RegisteredListItem = components['schemas']['RegisteredListItemDto'];

const siCardCell = (item: RegisteredListItem): string =>
    item.wantsToRentSi ? labels.ui.rentSi : (item.siCardNumber ?? '');

const participationCell = (item: RegisteredListItem): string => {
    if (!item.participationState) return '';
    const state = labels.enums.participationState[item.participationState];
    return item.excuseReason ? `${state} (${item.excuseReason})` : state;
};

export const RegisteredListPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const subresource = useEventSubresource(eventId, 'registeredList');
    const {event: eventData, url: registeredListUrl} = subresource;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<RegisteredListItem>(registeredListUrl);

    return (
        <EventSubresourceGate subresource={subresource} isLoading={listLoading} error={listError}>
            {() => (
                <div className="flex flex-col gap-6 print:gap-4">
                    <PrintListHeader
                        eventId={eventId}
                        title={labels.sections.registeredList}
                        eventName={eventData?.name ?? ''}
                        csvUrl={registeredListUrl ?? ''}
                        csvFallbackFilename="prihlaseni.csv"
                    />

                    <PrintTable
                        mobileLines={[[2, 3, 4], [5, 6]]}
                        labelledColumns={[4]}
                        headers={[
                            labels.fields.firstName,
                            labels.fields.lastName,
                            labels.fields.registrationNumber,
                            labels.fields.category,
                            labels.tables.siCard,
                            labels.tables.participationState,
                            labels.tables.note,
                        ]}
                        rows={items.map((item, index) => ({
                            key: item.registrationNumber ?? index,
                            cells: [
                                formatPersonName(item, 'firstName'),
                                formatPersonName(item, 'lastName'),
                                item.registrationNumber,
                                item.category,
                                siCardCell(item),
                                participationCell(item),
                                item.internalNote,
                            ],
                        }))}
                    />
                </div>
            )}
        </EventSubresourceGate>
    );
};
