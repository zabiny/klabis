import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import {labels} from '../../localization';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {SettingsPage, SettingsView} from './SettingsPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useRootNavigation', () => ({useRootLinkHref: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedMutation: vi.fn()}));
vi.mock('../../pwa/registerServiceWorker', () => ({getServiceWorkerRegistration: vi.fn().mockResolvedValue(null)}));

const settings = (overrides: Record<string, unknown> = {}) => ({
    pushAvailable: true,
    managedByGuardians: false,
    vapidPublicKey: 'key',
    devices: [],
    preferences: [{type: 'negative-balance', label: 'Záporný zůstatek', push: true, email: true}],
    _templates: {
        updateNotificationPreferences: {method: 'PUT', target: '/api/notifications/preferences/m1', properties: []},
    },
    ...overrides,
});

const renderView = (resourceData: object) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resourceData as never}));
    return render(<MemoryRouter><SettingsView/></MemoryRouter>);
};

describe('SettingsPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate: vi.fn(), isPending: false} as never);
    });

    it('shows the notification settings tab with the preferences table and the device part', async () => {
        renderView(settings());

        expect(screen.getByRole('heading', {name: labels.settings.title})).toBeInTheDocument();
        expect(screen.getByRole('tab', {name: labels.settings.tabNotifications})).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByRole('switch', {name: 'Záporný zůstatek: Push'})).toBeInTheDocument();
        expect(await screen.findByText(labels.notifications.devicesHeading)).toBeInTheDocument();
    });

    it('hides the device part when push is not available', () => {
        renderView(settings({pushAvailable: false, vapidPublicKey: undefined}));

        expect(screen.getByRole('switch', {name: 'Záporný zůstatek: Push'})).toBeInTheDocument();
        expect(screen.queryByText(labels.notifications.devicesHeading)).not.toBeInTheDocument();
    });

    it('shows refreshed preferences when the server data changes', () => {
        const {rerender} = renderView(settings());
        expect(screen.getByRole('switch', {name: 'Záporný zůstatek: E-mail'})).toBeChecked();

        vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: settings({
            preferences: [{type: 'negative-balance', label: 'Záporný zůstatek', push: true, email: false}],
        }) as never}));
        rerender(<MemoryRouter><SettingsView/></MemoryRouter>);

        expect(screen.getByRole('switch', {name: 'Záporný zůstatek: E-mail'})).not.toBeChecked();
    });

    it('shows the preferences read-only without the update template', () => {
        renderView(settings({_templates: {}}));

        expect(screen.getByRole('switch', {name: 'Záporný zůstatek: Push'})).toBeDisabled();
        expect(screen.queryByRole('button', {name: labels.buttons.save})).not.toBeInTheDocument();
    });
});

describe('SettingsPage root link resolution', () => {
    it.each([
        ['is loading', {data: undefined, isLoading: true}, null],
        ['has no settings link', {data: undefined, isLoading: false}, labels.settings.unavailable],
    ])('while the root %s', (_name, result, message) => {
        vi.mocked(useRootLinkHref).mockReturnValue(result as never);
        const {container} = render(<MemoryRouter><SettingsPage/></MemoryRouter>);

        if (message) {
            expect(screen.getByText(message)).toBeInTheDocument();
        } else {
            expect(container).not.toBeEmptyDOMElement();
        }
    });
});
