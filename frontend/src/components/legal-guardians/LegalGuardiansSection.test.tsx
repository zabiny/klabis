import '@testing-library/jest-dom';
import {render as rtlRender, screen, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import type {ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {stubFetch, ToastProbe, createTestQueryClient} from '../../__mocks__/halDialogTest.tsx';
import {LegalGuardiansSection} from './LegalGuardiansSection';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
}));

const loadedGuardians = [{userId: 'u-1', firstName: 'Jana', lastName: 'Nováková', _links: {member: {href: '/api/members/u-1'}}}];

let guardians: unknown[];

const render = (ui: ReactElement) => rtlRender(
    <QueryClientProvider client={createTestQueryClient()}>
        <MemoryRouter>
            <ToastProvider>
                {ui}
                <ToastProbe/>
            </ToastProvider>
        </MemoryRouter>
    </QueryClientProvider>
);

const pageResource = (template: Parameters<typeof mockHalFormsTemplate>[0]) => ({
    _links: {self: {href: '/api/members/m-1'}},
    _templates: {setMemberLegalGuardians: mockHalFormsTemplate(template)},
});

const refetch = vi.fn();

const guardianLink = () => screen.findByRole('link', {name: /Jana Nováková/});

let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

afterEach(() => {
    vi.unstubAllGlobals();
});

beforeEach(() => {
    vi.clearAllMocks();
    guardians = loadedGuardians;
    ({writeCalls} = stubFetch(url => url === '/api/x/guardians'
        ? {_embedded: {legalGuardianGroupGuardianResponseList: guardians}}
        : {}));
    vi.mocked(useHalPageData).mockReturnValue({
        refetch,
    } as unknown as ReturnType<typeof useHalPageData>);
});

describe('LegalGuardiansSection', () => {
    it('offers no edit action without the template', async () => {
        render(<LegalGuardiansSection guardiansLink={{href: '/api/x/guardians'}}/>);
        await guardianLink();
        expect(screen.queryByRole('button', {name: 'Upravit zástupce'})).not.toBeInTheDocument();
    });

    it('opens the edit dialog, submits the current guardians to the template target and shows the saved toast', async () => {
        const user = userEvent.setup();
        const onEditStarted = vi.fn();
        render(<LegalGuardiansSection
            guardiansLink={{href: '/api/x/guardians'}}
            resource={pageResource({
                method: 'PUT',
                target: '/api/x/legal-guardians',
                properties: [],
            })}
            editTemplateName="setMemberLegalGuardians"
            onEditStarted={onEditStarted}
        />);

        await guardianLink();
        await user.click(screen.getByRole('button', {name: 'Upravit zástupce'}));

        expect(onEditStarted).toHaveBeenCalled();
        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Upravit zástupce');
        await user.click(await screen.findByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/x/legal-guardians');
        expect((writeCalls()[0][1] as RequestInit).method).toBe('PUT');
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        expect(screen.getByTestId('toast')).toHaveTextContent('Úspěšně uloženo');
    });

    it('submits to the page resource URL when the template has no target', async () => {
        const user = userEvent.setup();
        render(<LegalGuardiansSection
            guardiansLink={{href: '/api/x/guardians'}}
            resource={pageResource({method: 'PUT', target: undefined, properties: []})}
            editTemplateName="setMemberLegalGuardians"
        />);

        await guardianLink();
        await user.click(screen.getByRole('button', {name: 'Upravit zástupce'}));
        await user.click(await screen.findByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/members/m-1');
    });

    it('disables the edit action until the guardians are loaded', () => {
        // the guardians request never answers
        vi.stubGlobal('fetch', vi.fn(() => new Promise<Response>(() => {})));
        render(<LegalGuardiansSection
            guardiansLink={{href: '/api/x/guardians'}}
            resource={pageResource({method: 'PUT', target: '/api/x/legal-guardians'})}
            editTemplateName="setMemberLegalGuardians"
        />);
        expect(screen.getByRole('button', {name: 'Upravit zástupce'})).toBeDisabled();
    });

    it('links the guardian name to the guardian resource', async () => {
        render(<LegalGuardiansSection guardiansLink={{href: '/api/x/guardians'}}/>);
        expect(await screen.findByRole('link', {name: 'Jana Nováková'})).toHaveAttribute('href', '/members/u-1');
    });

    it('links a non-member guardian to the profile via the legalGuardian link', async () => {
        guardians = [{
            userId: 'u-2', firstName: 'Jana', lastName: 'Nováková',
            _links: {legalGuardian: {href: '/api/legal-guardians/u-2'}},
        }];
        render(<LegalGuardiansSection guardiansLink={{href: '/api/x/guardians'}}/>);
        expect(await guardianLink()).toHaveAttribute('href', '/legal-guardians/u-2');
    });

    it('shows an empty state without guardians', async () => {
        guardians = [];
        render(<LegalGuardiansSection
            guardiansLink={{href: '/api/x/guardians'}}
            resource={pageResource({method: 'PUT', target: '/api/x/legal-guardians'})}
            editTemplateName="setMemberLegalGuardians"
        />);
        // the enabled edit action says the guardians have arrived
        await waitFor(() => expect(screen.getByRole('button', {name: 'Upravit zástupce'})).toBeEnabled());
        expect(screen.getByText('Bez zákonného zástupce')).toBeInTheDocument();
    });
});
