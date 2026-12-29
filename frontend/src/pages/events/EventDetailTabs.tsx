import type {ReactElement} from 'react';
import {useSearchParams} from 'react-router-dom';
import {Bus, Download, List, Users} from 'lucide-react';
import {TabButton} from '../../components/UI';
import {EventAccommodationTab} from '../../components/events/EventAccommodationTab.tsx';
import {EventTransportTab} from '../../components/events/EventTransportTab.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import type {GetEventResource, Link as HalLink} from '../../api';
import {asLinkArray} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {EventActionLink} from './EventActionLink.tsx';
import {EventRegistrationsTable} from './EventRegistrationsTable.tsx';

const EVENT_TAB_PARAM = 'tab';

type EventTab = 'registrations' | 'transport' | 'accommodation';

interface EventDetailTabsProps {
    event: GetEventResource;
    onOpenRegistrationDialog: (registrationLink: HalLink | null) => void;
    onOpenTransactionDialog: (accountLink: HalLink) => void;
}

export const EventDetailTabs = ({event, onOpenRegistrationDialog, onOpenTransactionDialog}: EventDetailTabsProps): ReactElement => {
    const [searchParams, setSearchParams] = useSearchParams();

    const transportLink = asLinkArray(event._links?.transport)[0];
    const accommodationLink = asLinkArray(event._links?.accommodation)[0];
    const availableTabs: EventTab[] = [
        event._links?.registrations && 'registrations',
        transportLink && 'transport',
        accommodationLink && 'accommodation',
    ].filter((tab): tab is EventTab => !!tab);
    const requestedTab = searchParams.get(EVENT_TAB_PARAM);
    const activeTab = availableTabs.find((tab) => tab === requestedTab) ?? availableTabs[0];
    const selectTab = (tab: EventTab) => setSearchParams(
        tab === 'registrations' ? {} : {[EVENT_TAB_PARAM]: tab},
        {replace: true},
    );

    const accommodationListLink = event._links?.['accommodation-list'];
    const registeredListLink = event._links?.registeredList;
    const transportListLink = event._links?.transportList;
    const registrationManagementLink = event._links?.registrationManagement;

    return (
        <>
            {availableTabs.length >= 2 && (
                <div role="tablist" className="flex overflow-x-auto overflow-y-hidden border-b border-border">
                    {availableTabs.map((tab) => (
                        <TabButton
                            key={tab}
                            active={tab === activeTab}
                            onClick={() => selectTab(tab)}
                            label={labels.events.tabs[tab]}
                        />
                    ))}
                </div>
            )}

            {activeTab === 'registrations' && (
                <div className="flex flex-col gap-4">
                    {availableTabs.length < 2 && (
                        <h2 className="text-xl font-bold text-text">{labels.sections.registrations}</h2>
                    )}
                    <div className="flex flex-wrap gap-3">
                        <HalFormButton name="discoverOrisRegistrations" modal={true} variant="secondary" icon={<Download className="w-4 h-4"/>}/>
                        <EventActionLink link={registrationManagementLink} label={labels.buttons.registrationManagement} icon={<Users className="w-4 h-4"/>}/>
                        <EventActionLink link={registeredListLink} label={labels.buttons.registeredList} icon={<List className="w-4 h-4"/>}/>
                    </div>
                    <HalSubresourceProvider subresourceLinkName="registrations">
                        <EventRegistrationsTable
                            event={event}
                            onOpenRegistrationDialog={onOpenRegistrationDialog}
                            onOpenTransactionDialog={onOpenTransactionDialog}
                        />
                    </HalSubresourceProvider>
                </div>
            )}

            {activeTab === 'transport' && transportLink && (
                <div className="flex flex-col gap-4">
                    <div className="flex flex-wrap gap-3">
                        <EventActionLink link={transportListLink} label={labels.buttons.transportList} icon={<Bus className="w-4 h-4"/>}/>
                    </div>
                    <EventTransportTab transportLink={transportLink} busCapacity={event.busCapacity}/>
                </div>
            )}

            {activeTab === 'accommodation' && accommodationLink && (
                <div className="flex flex-col gap-4">
                    <div className="flex flex-wrap gap-3">
                        <EventActionLink link={accommodationListLink} label={labels.buttons.accommodationList} icon={<List className="w-4 h-4"/>}/>
                    </div>
                    <EventAccommodationTab accommodationLink={accommodationLink}/>
                </div>
            )}
        </>
    );
};
