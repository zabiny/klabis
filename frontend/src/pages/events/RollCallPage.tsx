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
import {PageHeader} from '../../components/UI';
import {TableEmpty} from '../../components/KlabisTable/TableEmpty.tsx';
import {checkboxClasses} from '../../components/UI/forms/controlClasses.ts';
import {BELOW_MD_QUERY, useMediaQuery} from '../../hooks/useMediaQuery.ts';
import clsx from 'clsx';
import {describeError} from '../../localization/describeError.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {halResource} from '../../api/halResource.ts';
import type {GetRollCallItemResource} from '../../api';
import {formatPersonName} from '../../components/members/formatPersonName.ts';

const usePresence = (item: GetRollCallItemResource) => {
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

    const toggle = (
        <input
            type="checkbox"
            className={clsx(checkboxClasses, '!h-6 !w-6 rounded-sm')}
            aria-label={labels.ui.rollCallPresence(name)}
            checked={checked}
            disabled={!markPresence}
            onChange={(e) => handleChange(e.target.checked)}
        />
    );

    return {checked, name, toggle};
};

const phone = (item: GetRollCallItemResource): string => item.telephone ?? labels.ui.notProvided;

const RollCallRow = ({item}: { item: GetRollCallItemResource }): ReactElement => {
    const {checked, toggle} = usePresence(item);

    return (
        <tr className={clsx('border-t border-border', checked && 'bg-success-subtle')}>
            <td className="px-4 py-2">{formatPersonName(item, 'firstName')}</td>
            <td className="px-4 py-2">{formatPersonName(item, 'lastName')}</td>
            <td className="num px-4 py-2">{phone(item)}</td>
            <td className="px-4 py-2">{toggle}</td>
        </tr>
    );
};

const RollCallListItem = ({item}: { item: GetRollCallItemResource }): ReactElement => {
    const {checked, name, toggle} = usePresence(item);

    return (
        <li className={clsx('flex min-h-14 items-center gap-3 py-1 pl-4 pr-2', checked && 'bg-success-subtle')}>
            <div className="min-w-0 flex-1">
                <div className="text-[15px] font-medium text-text">{name}</div>
                <div className="num text-[13px] text-text-muted">{phone(item)}</div>
            </div>
            <label className="flex h-12 w-12 flex-none cursor-pointer items-center justify-center">{toggle}</label>
        </li>
    );
};

const RollCallHeader = ({eventId, eventName}: { eventId: string | undefined; eventName: string }): ReactElement => {
    usePageTitle(labels.sections.rollCall);

    return (
        <PageHeader
            breadcrumbs={<BackLink parent={{path: `/events/${eventId}`, title: eventName}}/>}
            title={labels.sections.rollCall}
            meta={eventName && <p className="text-text-muted">{eventName}</p>}
        />
    );
};

export const RollCallPage = (): ReactElement => {
    const {id: eventId} = useParams<{ id: string }>();

    const isMobile = useMediaQuery(BELOW_MD_QUERY);
    const subresource = useEventSubresource(eventId, 'rollCall');
    const {event: eventData, url: rollCallUrl} = subresource;

    const {items, isLoading: listLoading, error: listError} =
        useHalCollection<GetRollCallItemResource>(rollCallUrl);

    return (
        <EventSubresourceGate subresource={subresource} isLoading={listLoading} error={listError}>
            {() => (
                <div className="flex flex-col gap-4">
                    <RollCallHeader eventId={eventId} eventName={eventData?.name ?? ''}/>

                    {isMobile && items.length === 0 ? (
                        <div className="rounded-lg border border-border bg-surface shadow-sm">
                            <TableEmpty message={labels.tables.empty}/>
                        </div>
                    ) : isMobile ? (
                        <ul className="divide-y divide-border overflow-hidden rounded-lg border border-border bg-surface shadow-sm">
                            {items.map((item) => <RollCallListItem key={item.memberId} item={item}/>)}
                        </ul>
                    ) : (
                        <div className="overflow-x-auto rounded-lg border border-border bg-surface shadow-sm">
                            <table className="w-full text-sm">
                                <thead className="bg-surface-sunken">
                                <tr className="text-left text-[13px] text-text-muted">
                                    {[labels.fields.firstName, labels.fields.lastName, labels.fields.phone, labels.buttons.rollCall].map(header => (
                                        <th key={header} className="px-4 py-2 font-semibold">{header}</th>
                                    ))}
                                </tr>
                                </thead>
                                <tbody>
                                {items.map((item) => <RollCallRow key={item.memberId} item={item}/>)}
                                </tbody>
                            </table>
                        </div>
                    )}
                </div>
            )}
        </EventSubresourceGate>
    );
};
