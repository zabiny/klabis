import '@testing-library/jest-dom';
import {useState} from 'react';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {type Mock, vi} from 'vitest';
import {HalFormDisplay} from './HalFormDisplay.tsx';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {createMockResponse} from '../../__mocks__/mockFetch';
import type {HalResponse} from '../../api';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'})},
}));

vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast: vi.fn()}),
}));

const CONCURRENT_UPDATE_TEXT: Record<number, string> = {
    412: 'Data mezitím změnil někdo jiný. Zavřete formulář, otevřete ho znovu a zopakujte změnu.',
    409: 'Data mezitím změnil někdo jiný. Zkuste to znovu.',
};

interface Stored {
    name: string;
    etag?: string;
}

const problem = (status: number, type: string): Response =>
    createMockResponse({type}, status, {'Content-Type': 'application/problem+json'});

/** Resources by path; a save is refused when its If-Match is not the current ETag. */
const createServer = (resources: Record<string, Stored>) => {
    const reads: string[] = [];
    const saves: Array<{url: string; ifMatch: string | undefined}> = [];
    let refusal: Response | Promise<Response> | undefined;

    const fetchSpy = vi.fn(async (url: string, init?: RequestInit) => {
        const path = url.split('?')[0];
        const stored = resources[path];
        if (init?.method === 'OPTIONS') {
            return createMockResponse(null, 200, {Allow: stored ? 'GET, PATCH' : 'POST'});
        }
        if (init?.method && init.method !== 'GET') {
            const ifMatch = (init.headers as Record<string, string>)['If-Match'];
            saves.push({url, ifMatch});
            if (refusal) return refusal;
            if (ifMatch !== undefined && ifMatch !== stored?.etag) return problem(412, '/errors/concurrent-update');
            return createMockResponse(null, 204);
        }
        reads.push(path);
        return createMockResponse(
            {name: stored.name, _links: {self: {href: path}}},
            200,
            stored.etag ? {ETag: stored.etag} : {},
        );
    }) as Mock;
    vi.stubGlobal('fetch', fetchSpy);

    return {
        reads,
        saves,
        change: (path: string, stored: Stored) => {
            resources[path] = stored;
        },
        refuseWith: (response: Response | Promise<Response> | undefined) => {
            refusal = response;
        },
    };
};

const Harness = ({url, target}: {url: string; target?: string}) => {
    const {data} = useAuthorizedQuery<HalResponse>(url);
    const [isOpen, setIsOpen] = useState(true);
    if (!data) return null;
    if (!isOpen) return <button onClick={() => setIsOpen(true)}>Otevřít</button>;
    return (
        <>
            <span data-testid="page-name">{String((data as Record<string, unknown>).name)}</span>
            {/* a dialog can be closed while the form is submitting */}
            <button onClick={() => setIsOpen(false)}>Zavřít</button>
            <HalFormDisplay
                template={{method: 'PATCH', target, properties: [{name: 'name', prompt: 'Jméno', type: 'text'}]}}
                templateName="updateMember"
                // pages hand the form a copy of the loaded resource
                resourceData={{...data}}
                onClose={() => setIsOpen(false)}
            />
        </>
    );
};

describe('HalFormDisplay ETag', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    });

    afterEach(() => {
        queryClient.clear();
        vi.unstubAllGlobals();
    });

    const renderForm = (url = '/api/members/1', target?: string) => render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter>
                <Harness url={url} target={target}/>
            </MemoryRouter>
        </QueryClientProvider>,
    );

    const nameInput = () => screen.findByRole('textbox');
    const save = async () => userEvent.click(await screen.findByRole('button', {name: /uložit|odeslat/i}));

    it.each(['"3"', 'W/"3"'])('sends the ETag %s of the loaded data unchanged in If-Match', async (etag) => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag}});
        renderForm('/api/members/1?tab=profile');
        await nameInput();

        await save();

        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual([etag]));
    });

    it('sends the ETag the form was opened with after the data were refreshed in the background', async () => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag: '"1"'}});
        renderForm();
        await nameInput();

        server.change('/api/members/1', {name: 'Petr', etag: '"2"'});
        await queryClient.invalidateQueries();
        await waitFor(() => expect(screen.getByTestId('page-name')).toHaveTextContent('Petr'));
        await save();

        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual(['"1"']));
    });

    it('sends no If-Match when the data had no ETag', async () => {
        const server = createServer({'/api/members/1': {name: 'Jan'}});
        renderForm();
        await nameInput();

        await save();

        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual([undefined]));
    });

    it('sends no If-Match when the form saves to another address', async () => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag: '"1"'}});
        renderForm('/api/members/1', '/api/members/1/suspend');
        await nameInput();

        await save();

        await waitFor(() => expect(server.saves).toEqual([{url: '/api/members/1/suspend', ifMatch: undefined}]));
    });

    it('sends the ETag of the data the form was prefilled with from its target', async () => {
        const server = createServer({
            '/api/members/1': {name: 'Jan', etag: '"1"'},
            '/api/members/1/contact': {name: 'Kontakt', etag: '"7"'},
        });
        renderForm('/api/members/1', '/api/members/1/contact');
        await waitFor(async () => expect(await nameInput()).toHaveValue('Kontakt'));

        await save();

        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual(['"7"']));
    });

    it('waits for a fresh fetch instead of opening with cached data of the target', async () => {
        const server = createServer({
            '/api/members/1': {name: 'Jan', etag: '"1"'},
            '/api/members/1/contact': {name: 'Kontakt', etag: '"7"'},
        });
        queryClient.setQueryData(['authorized', '/api/members/1/contact'], {name: 'Starý', _etag: {value: '"6"', path: '/api/members/1/contact'}});
        renderForm('/api/members/1', '/api/members/1/contact');

        expect(await nameInput()).toHaveValue('Kontakt');
        await save();

        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual(['"7"']));
    });

    it.each([412, 409])('after %s concurrent-update keeps the typed values and reloads the data only when the form closes', async (status) => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag: '"1"'}});
        renderForm();
        const input = await nameInput();
        await userEvent.clear(input);
        await userEvent.type(input, 'Karel');
        server.change('/api/members/1', {name: 'Petr', etag: '"2"'});
        server.refuseWith(problem(status, '/errors/concurrent-update'));

        await save();

        expect(await screen.findByText(CONCURRENT_UPDATE_TEXT[status])).toBeInTheDocument();
        expect(await nameInput()).toHaveValue('Karel');
        expect(server.reads).toHaveLength(1);

        await save();
        await waitFor(() => expect(server.saves.map(s => s.ifMatch)).toEqual(['"1"', '"1"']));

        server.refuseWith(undefined);
        await userEvent.click(screen.getByRole('button', {name: 'Zrušit'}));
        await waitFor(() => expect(server.reads).toHaveLength(2));
        await userEvent.click(screen.getByRole('button', {name: 'Otevřít'}));
        expect(await nameInput()).toHaveValue('Petr');
        await save();

        expect(await screen.findByRole('button', {name: 'Otevřít'})).toBeInTheDocument();
        expect(server.saves.at(-1)?.ifMatch).toBe('"2"');
    });

    it('reloads the data at once when the refusal arrives after the form was closed', async () => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag: '"1"'}});
        renderForm();
        await nameInput();
        let refuse: () => void = () => {};
        server.refuseWith(new Promise<Response>(resolve => {
            refuse = () => resolve(problem(412, '/errors/concurrent-update'));
        }));
        await save();
        await waitFor(() => expect(server.saves).toHaveLength(1));

        await userEvent.click(screen.getByRole('button', {name: 'Zavřít'}));
        expect(server.reads).toHaveLength(1);
        refuse();

        await waitFor(() => expect(server.reads).toHaveLength(2));
    });

    it('does not reload the data after another conflict', async () => {
        const server = createServer({'/api/members/1': {name: 'Jan', etag: '"1"'}});
        renderForm();
        await nameInput();
        server.refuseWith(problem(409, '/errors/conflict'));

        await save();

        await screen.findByText(/v rozporu s aktuálním stavem/);
        expect(server.reads).toHaveLength(1);
    });
});
