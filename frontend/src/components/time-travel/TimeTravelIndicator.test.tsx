import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {TimeTravelIndicator} from './TimeTravelIndicator';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const jsonResponse = (data: unknown) => ({
    ok: true,
    status: 200,
    json: async () => data,
    headers: new Headers(),
    clone: function () { return this; },
}) as unknown as Response;

const timeTravelBody = (applicationTime: string, withTemplate: boolean) => ({
    applicationTime,
    offset: 'P3D',
    _links: {self: {href: 'http://localhost/api/time-travel'}},
    ...(withTemplate && {
        _templates: {advanceTime: {method: 'POST', target: 'http://localhost/api/time-travel', properties: []}},
    }),
});

interface Setup {
    withLink?: boolean;
    withTemplate?: boolean;
    afterAdvance?: string;
}

const setup = ({withLink = true, withTemplate = true, afterAdvance = '2030-05-18T10:00:00+02:00'}: Setup = {}) => {
    let advanced = false;
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.endsWith('/api/time-travel')) {
            if (init?.method === 'POST') advanced = true;
            return jsonResponse(timeTravelBody(advanced ? afterAdvance : '2030-05-17T10:00:00+02:00', withTemplate));
        }
        return jsonResponse({_links: withLink ? {timeTravel: {href: 'http://localhost/api/time-travel'}} : {}});
    });
    (globalThis as Record<string, unknown>).fetch = fetchMock;
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries');
    render(<QueryClientProvider client={queryClient}><TimeTravelIndicator/></QueryClientProvider>);
    return {fetchMock, invalidate};
};

afterEach(() => {
    delete (globalThis as Record<string, unknown>).fetch;
    vi.clearAllMocks();
});

describe('TimeTravelIndicator', () => {
    it('shows application date and time when the timeTravel link is present', async () => {
        setup({withTemplate: false});

        expect(await screen.findByText(/17\.\s*5\.\s*2030\s+10:0\d/)).toBeInTheDocument();
    });

    it('shows nothing without the timeTravel link', async () => {
        const {fetchMock} = setup({withLink: false});

        await waitFor(() => expect(fetchMock).toHaveBeenCalled());
        expect(screen.queryByText(/2030/)).not.toBeInTheDocument();
        expect(screen.queryByRole('button')).not.toBeInTheDocument();
    });

    it('hides the +1 den button without the advanceTime template', async () => {
        setup({withTemplate: false});

        await screen.findByText(/2030/);
        expect(screen.queryByRole('button', {name: '+1 den'})).not.toBeInTheDocument();
    });

    it('advances time on click, shows the new date and invalidates queries', async () => {
        const {fetchMock, invalidate} = setup();
        await userEvent.click(await screen.findByRole('button', {name: '+1 den'}));

        expect(await screen.findByText(/18\.\s*5\.\s*2030/)).toBeInTheDocument();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST');
        expect(String(post?.[0])).toContain('/api/time-travel');
        expect(invalidate).toHaveBeenCalled();
    });
});
