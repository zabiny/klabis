import '@testing-library/jest-dom';
import {fireEvent, render, screen} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {ToastProvider} from '../../contexts/ToastContext';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';
import {OwnRegistrationColumn} from './OwnRegistrationColumn';

vi.mock('../../hooks/useAuthorizedFetch', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../hooks/useAuthorizedFetch')>()),
    useAuthorizedQuery: vi.fn(),
}));
vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
}));
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));
vi.mock('../../hooks/useHalFormGetAvailability', () => ({
    useHalFormGetAvailability: vi.fn(() => ({isGetAllowed: false, isLoading: false, error: null})),
}));
vi.mock('../../hooks/useIsAuthReady', () => ({useIsAuthReady: () => true}));

const ownUrl = 'http://localhost:8443/api/events/1/registrations/member-1';
const ownLink = {href: ownUrl};

const template = (title: string, method: 'PUT' | 'DELETE' = 'PUT', properties: unknown[] = []) =>
    mockHalFormsTemplate({method, title, target: ownUrl, properties: properties as never});

const registration = (overrides: Record<string, unknown> = {}, templates: Record<string, unknown> = {}) => ({
    firstName: 'Jana',
    lastName: 'Nováková',
    registeredAt: '2025-01-02T10:00:00Z',
    category: {id: 'cat-2', name: 'M21'},
    siCardNumber: '123456',
    _links: {self: ownLink},
    _templates: templates,
    ...overrides,
});

const renderColumn = (data: unknown, handlers: {onEdit?: () => void; onUnregister?: () => void} = {}) => {
    vi.mocked(useAuthorizedQuery).mockImplementation((() => ({
        data,
        isLoading: false,
        error: null,
    })) as unknown as typeof useAuthorizedQuery);
    return render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
            <ToastProvider>
                <MemoryRouter>
                    <OwnRegistrationColumn
                        ownRegistrationLink={ownLink}
                        onEdit={handlers.onEdit ?? vi.fn()}
                        onUnregister={handlers.onUnregister ?? vi.fn()}
                    />
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
};

describe('OwnRegistrationColumn', () => {
    it('shows registration details and notes', () => {
        renderColumn(registration({internalNote: 'Vezmu psa', transportChoice: 'WANTS_TRANSPORT'}));
        expect(screen.getByText(labels.sections.ownRegistration)).toBeInTheDocument();
        expect(screen.getByText('M21')).toBeInTheDocument();
        expect(screen.getByText('123456')).toBeInTheDocument();
        expect(screen.getByText('Vezmu psa')).toBeInTheDocument();
    });

    it('shows omluven with the reason', () => {
        renderColumn(registration({excused: true, excuseReason: 'Nemoc'}));
        expect(screen.getByText(labels.events.excused)).toBeInTheDocument();
        expect(screen.getByText('Nemoc')).toBeInTheDocument();
    });

    it('renders nothing while the registration is not loaded', () => {
        renderColumn(undefined);
        expect(screen.queryByTestId('own-registration')).not.toBeInTheDocument();
    });

    it.each([
        ['editRegistration', labels.templates.editRegistration],
        ['excuseRegistration', labels.templates.excuseRegistration],
        ['withdrawExcuse', labels.templates.withdrawExcuse],
        ['unregisterFromEvent', labels.buttons.unregister],
    ])('shows the %s action iff its template is present', (templateName, buttonLabel) => {
        const {unmount} = renderColumn(registration({}, {[templateName]: template('Akce')}));
        expect(screen.getByRole('button', {name: buttonLabel})).toBeInTheDocument();
        unmount();

        renderColumn(registration());
        expect(screen.queryByRole('button', {name: buttonLabel})).not.toBeInTheDocument();
    });

    it('hands the registration link to the page for edit and unregister', () => {
        const onEdit = vi.fn();
        const onUnregister = vi.fn();
        renderColumn(
            registration({}, {editRegistration: template('Upravit'), unregisterFromEvent: template('Odhlásit', 'DELETE')}),
            {onEdit, onUnregister},
        );
        fireEvent.click(screen.getByRole('button', {name: labels.templates.editRegistration}));
        fireEvent.click(screen.getByRole('button', {name: labels.buttons.unregister}));
        expect(onEdit).toHaveBeenCalledWith(ownLink);
        expect(onUnregister).toHaveBeenCalledWith(ownLink);
    });

    it('opens the excuse dialog', async () => {
        renderColumn(registration({}, {
            excuseRegistration: template('Omluvit', 'PUT', [{name: 'reason', type: 'textarea', required: true}]),
        }));
        fireEvent.click(screen.getByRole('button', {name: labels.templates.excuseRegistration}));
        expect(await screen.findByLabelText(/Důvod omluvy/)).toBeInTheDocument();
    });
});
