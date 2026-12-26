import {type ReactElement, useState} from 'react';
import {useParams} from 'react-router-dom';
import {useQueryClient} from '@tanstack/react-query';
import {invalidateAuthorizedQueries, useAuthorizedMutation} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useEventSubresource} from '../../hooks/useEventSubresource.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {EventSubresourceGate} from './EventSubresourceGate.tsx';
import {labels} from '../../localization';
import {describeError} from '../../localization/describeError.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {halResource} from '../../api/halResource.ts';
import type {GetRollCallItemResource} from '../../api';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

const RollCallRow = ({item}: { item: GetRollCallItemResource }): ReactElement => {
    const {addToast} = useToast();
    const queryClient = useQueryClient();
    const {mutate} = useAuthorizedMutation({method: 'PUT'});
    const [override, setOverride] = useState<boolean | undefined>(undefined);

    const markPresence = halResource(item).template('markPresence');
    const checked = override ?? item.present ?? false;
    const name = formatPersonName(item);

    const handleChange = (present: boolean) => {
        if (!markPresence?.href) return;
        setOverride(present);
        mutate({url: markPresence.href, data: {present}}, {
            onSuccess: () => {
                void invalidateAuthorizedQueries(queryClient)
                    .catch(() => undefined)
                    .finally(() => setOverride(undefined));
            },
            onError: (error) => {
                setOverride(undefined);
                addToast(describeError(error), 'error');
            },
        });
    };

    return (
        <tr className="even:bg-bg-secondary">
            <td className="border border-border px-3 py-2">{formatPersonName(item, 'firstName')}</td>
            <td className="border border-border px-3 py-2">{formatPersonName(item, 'lastName')}</td>
            <td className="border border-border px-3 py-2">{item.telephone ?? labels.ui.notProvided}</td>
            <td className="border border-border px-3 py-2">
                <input
                    type="checkbox"
                    className="w-5 h-5"
                    aria-label={labels.ui.rollCallPresence(name)}
                    checked={checked}
                    disabled={!markPresence}
                    onChange={(e) => handleChange(e.target.checked)}
                />
            </td>
        </tr>
    );
};

const RollCallHeader = ({eventId, eventName}: { eventId: string | undefined; eventName: string }): ReactElement => {
    usePageTitle(labels.sections.rollCall);

    return (
        <>
            <div>
                <BackLink parent={{path: `/events/${eventId}`, title: eventName}}/>
            </div>

            <div>
                <h1 className="text-2xl font-bold text-text-primary">{labels.sections.rollCall}</h1>
                {eventName && <p className="text-text-secondary">{eventName}</p>}
            </div>
        </>
    );
};

export const RollCallPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const subresource = useEventSubresource(eventId, 'rollCall');
    const {event: eventData, url: rollCallUrl} = subresource;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<GetRollCallItemResource>(rollCallUrl);

    return (
        <EventSubresourceGate subresource={subresource} isLoading={listLoading} error={listError}>
            {() => (
                <div className="flex flex-col gap-6">
                    <RollCallHeader eventId={eventId} eventName={eventData?.name ?? ''}/>

                    <div className="overflow-x-auto">
                        <table className="w-full border-collapse text-sm">
                            <thead>
                            <tr className="bg-bg-secondary">
                                <th className="border border-border px-3 py-2 text-left font-semibold">{labels.fields.firstName}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold">{labels.fields.lastName}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold">{labels.fields.phone}</th>
                                <th className="border border-border px-3 py-2 text-left font-semibold">{labels.buttons.rollCall}</th>
                            </tr>
                            </thead>
                            <tbody>
                            {items.map((item) => (
                                <RollCallRow key={item.memberId} item={item}/>
                            ))}
                            </tbody>
                        </table>
                    </div>
                </div>
            )}
        </EventSubresourceGate>
    );
};
