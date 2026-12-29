import {type ReactElement} from 'react';
import {useSearchParams} from 'react-router-dom';
import type {GetNotificationSettingsResource} from '../../api';
import {halResource} from '../../api/halResource';
import {Alert, PageHeader, Skeleton, TabButton} from '../../components/UI';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate';
import {NotificationDevices} from './NotificationDevices';
import {NotificationPreferencesTable} from './NotificationPreferencesTable';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type TabId = 'notifications';

const NotificationSettingsTab = ({settings}: {settings: GetNotificationSettingsResource}): ReactElement => (
    <div className="flex flex-col gap-8">
        <NotificationPreferencesTable
            key="own"
            heading={labels.notifications.preferencesHeading}
            preferences={settings.preferences ?? []}
            updateTarget={halResource(settings).template('updateNotificationPreferences')?.href}
            note={settings.managedByGuardians ? labels.notifications.managedByGuardiansNote : undefined}
        />
        {(settings.minors ?? []).map(minor => (
            <NotificationPreferencesTable
                key={minor.memberId}
                heading={formatPersonName(minor)}
                preferences={minor.preferences ?? []}
                updateTarget={halResource(minor).template('updateNotificationPreferences')?.href}
            />
        ))}
        {settings.pushAvailable && <NotificationDevices settings={settings}/>}
    </div>
);

const SettingsContent = ({settings}: {settings: GetNotificationSettingsResource}): ReactElement => {
    usePageTitle(labels.settings.title);
    const [searchParams] = useSearchParams();
    const tabs: {id: TabId; label: string}[] = [
        {id: 'notifications', label: labels.settings.tabNotifications},
    ];
    const activeTab = tabs.find(tab => tab.id === searchParams.get('tab'))?.id ?? tabs[0].id;

    return (
        <div className="flex max-w-3xl flex-col gap-4">
            <PageHeader title={labels.settings.title}/>

            <div className="flex flex-col gap-4">
                <div role="tablist" className="flex overflow-x-auto overflow-y-hidden border-b border-border">
                    {tabs.map(tab => (
                        <TabButton key={tab.id} active={activeTab === tab.id} onClick={() => undefined}
                                   id={`settings-tab-${tab.id}`} controls={`settings-tabpanel-${tab.id}`}
                                   label={tab.label}/>
                    ))}
                </div>
                <div role="tabpanel" id={`settings-tabpanel-${activeTab}`} aria-labelledby={`settings-tab-${activeTab}`}>
                    {activeTab === 'notifications' && <NotificationSettingsTab settings={settings}/>}
                </div>
            </div>
        </div>
    );
};

export const SettingsView = (): ReactElement => (
    <HalPageGate<GetNotificationSettingsResource>>
        {settings => <SettingsContent settings={settings}/>}
    </HalPageGate>
);

export const SettingsPage = (): ReactElement | null => {
    const {data: settingsHref, isLoading} = useRootLinkHref('settings');

    if (isLoading) {
        return <Skeleton/>;
    }
    if (!settingsHref) {
        return <Alert severity="error">{labels.settings.unavailable}</Alert>;
    }

    return (
        <HalRouteProvider routeLink={{href: settingsHref}}>
            <SettingsView/>
        </HalRouteProvider>
    );
};
