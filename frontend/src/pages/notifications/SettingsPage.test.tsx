import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

const fiveCategories = [
    {category: 'FINANCE', label: 'Finance', push: true, email: true},
    {category: 'TRAINING_GROUPS', label: 'Tréninkové skupiny', push: true, email: false},
    {category: 'GROUPS', label: 'Skupiny', push: true, email: true},
    {category: 'REGISTRATIONS', label: 'Přihlášky', push: true, email: true},
    {category: 'EVENT_COORDINATION', label: 'Vedoucí akce', push: true, email: true},
];

const settings = (overrides: Record<string, unknown> = {}) => ({
    pushAvailable: true,
    managedByGuardians: false,
    vapidPublicKey: 'key',
    devices: [],
    preferences: [{category: 'FINANCE', label: 'Finance', push: true, email: true}],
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
        expect(screen.getByRole('switch', {name: 'Finance: Push'})).toBeInTheDocument();
        expect(await screen.findByText(labels.notifications.devicesHeading)).toBeInTheDocument();
    });

    it('hides the device part when push is not available', () => {
        renderView(settings({pushAvailable: false, vapidPublicKey: undefined}));

        expect(screen.getByRole('switch', {name: 'Finance: Push'})).toBeInTheDocument();
        expect(screen.queryByText(labels.notifications.devicesHeading)).not.toBeInTheDocument();
    });

    it('shows refreshed preferences when the server data changes', () => {
        const {rerender} = renderView(settings());
        expect(screen.getByRole('switch', {name: 'Finance: E-mail'})).toBeChecked();

        vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: settings({
            preferences: [{category: 'FINANCE', label: 'Finance', push: true, email: false}],
        }) as never}));
        rerender(<MemoryRouter><SettingsView/></MemoryRouter>);

        expect(screen.getByRole('switch', {name: 'Finance: E-mail'})).not.toBeChecked();
    });

    it('shows the preferences read-only without the update template', () => {
        renderView(settings({_templates: {}}));

        expect(screen.getByRole('switch', {name: 'Finance: Push'})).toBeDisabled();
        expect(screen.queryByRole('button', {name: labels.buttons.save})).not.toBeInTheDocument();
    });
});

describe('SettingsPage minors and managed settings', () => {
    const mutate = vi.fn();
    const child = (id: string, firstName: string, lastName: string) => ({
        memberId: id,
        firstName,
        lastName,
        preferences: [{category: 'FINANCE', label: 'Finance', push: true, email: true}],
        _templates: {
            updateNotificationPreferences: {method: 'PUT', target: `/api/notifications/preferences/${id}`, properties: []},
        },
    });

    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate, isPending: false} as never);
    });

    it('lists every category in the own and in the child section', () => {
        renderView(settings({preferences: fiveCategories, minors: [{...child('c1', 'Adam', 'Dlouhý'), preferences: fiveCategories}]}));

        [labels.notifications.preferencesHeading, 'Adam Dlouhý'].forEach(name => {
            const section = screen.getByRole('region', {name});
            fiveCategories.forEach(({label}) => expect(within(section).getByRole('cell', {name: label})).toBeInTheDocument());
        });
    });

    it('shows a section per child and saves only the changed child to its own url', async () => {
        renderView(settings({minors: [child('c1', 'Adam', 'Dlouhý'), child('c2', 'Klára', 'Dlouhá')]}));

        const adam = screen.getByRole('region', {name: 'Adam Dlouhý'});
        const klara = screen.getByRole('region', {name: 'Klára Dlouhá'});
        await userEvent.click(within(adam).getByRole('switch', {name: 'Finance: E-mail'}));

        expect(within(klara).getByRole('switch', {name: 'Finance: E-mail'})).toBeChecked();
        await userEvent.click(within(adam).getByRole('button', {name: labels.buttons.save}));

        expect(mutate).toHaveBeenCalledTimes(1);
        expect(mutate.mock.calls[0][0]).toMatchObject({
            url: '/api/notifications/preferences/c1',
            data: {preferences: [{category: 'FINANCE', push: true, email: false}]},
        });
    });

    it('keeps the own switches unambiguous when children are shown', () => {
        renderView(settings({minors: [child('c1', 'Adam', 'Dlouhý')]}));

        expect(screen.getAllByRole('switch', {name: 'Finance: Push'})).toHaveLength(2);
        const own = screen.getByRole('region', {name: labels.notifications.preferencesHeading});
        expect(within(own).getAllByRole('switch')).toHaveLength(2);
    });

    it('keeps the saved message when refetched data arrives and shows the new data', async () => {
        mutate.mockImplementation((_vars, options) => options.onSuccess());
        const {rerender} = renderView(settings({minors: [child('c1', 'Adam', 'Dlouhý')]}));
        const adam = () => screen.getByRole('region', {name: 'Adam Dlouhý'});

        await userEvent.click(within(adam()).getByRole('switch', {name: 'Finance: E-mail'}));
        await userEvent.click(within(adam()).getByRole('button', {name: labels.buttons.save}));
        expect(within(adam()).getByText(labels.notifications.preferencesSaved)).toBeInTheDocument();

        const refetched = {...child('c1', 'Adam', 'Dlouhý'),
            preferences: [{category: 'FINANCE', label: 'Finance', push: false, email: false}]};
        vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: settings({minors: [refetched]}) as never}));
        rerender(<MemoryRouter><SettingsView/></MemoryRouter>);

        expect(within(adam()).getByText(labels.notifications.preferencesSaved)).toBeInTheDocument();
        expect(within(adam()).getByRole('switch', {name: 'Finance: Push'})).not.toBeChecked();
    });

    it('shows no child sections for an adult without children', () => {
        renderView(settings({minors: []}));

        expect(screen.queryByRole('region', {name: /Dlouh/})).not.toBeInTheDocument();
        expect(screen.getAllByRole('region')).toHaveLength(1);
    });

    it('shows own settings read-only with a note for a minor', () => {
        renderView(settings({managedByGuardians: true, _templates: {}}));

        expect(screen.getByText(labels.notifications.managedByGuardiansNote)).toBeInTheDocument();
        expect(screen.getByRole('switch', {name: 'Finance: Push'})).toBeDisabled();
        expect(screen.queryByRole('button', {name: labels.buttons.save})).not.toBeInTheDocument();
    });

    it('shows no note for an adult', () => {
        renderView(settings());

        expect(screen.queryByText(labels.notifications.managedByGuardiansNote)).not.toBeInTheDocument();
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
            expect(screen.getByRole('alert')).toHaveTextContent(message);
        } else {
            expect(container).not.toBeEmptyDOMElement();
            expect(screen.queryByRole('alert')).not.toBeInTheDocument();
        }
    });
});
