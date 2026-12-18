import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClientProvider} from '@tanstack/react-query';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {ApplicationTimeProvider} from '../../contexts/ApplicationTimeProvider';
import {createTestQueryClient, stubFetch} from '../../__mocks__/halDialogTest';
import {labels} from '../../localization';
import {TimeTravelIndicator} from './TimeTravelIndicator';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const timeTravelBody = (applicationTime: string, withTemplate: boolean, withReset: boolean, active: boolean) => ({
    applicationTime,
    offset: active ? 'P3D' : 'P0D',
    active,
    _links: {self: {href: 'http://localhost/api/time-travel'}},
    _templates: {
        ...(withTemplate && {
            advanceTime: {method: 'POST', target: 'http://localhost/api/time-travel', properties: []},
        }),
        ...(withReset && {
            resetTime: {method: 'POST', target: 'http://localhost/api/time-travel/reset', title: 'Reset', properties: []},
        }),
    },
});

interface Setup {
    withLink?: boolean;
    withTemplate?: boolean;
    withReset?: boolean;
    active?: boolean;
    afterAdvance?: string;
}

const setup = ({withLink = true, withTemplate = true, withReset = false, active = true, afterAdvance = '2030-05-18T10:00:00+02:00'}: Setup = {}) => {
    let advanced = false;
    const {fetchSpy} = stubFetch((url, init) => {
        if (url.endsWith('/api/time-travel/reset')) {
            return timeTravelBody('2030-05-17T10:00:00+02:00', true, false, false);
        }
        if (url.endsWith('/api/time-travel')) {
            if (init?.method === 'POST') advanced = true;
            return timeTravelBody(advanced ? afterAdvance : '2030-05-17T10:00:00+02:00', withTemplate, withReset, active);
        }
        return {_links: withLink ? {timeTravel: {href: 'http://localhost/api/time-travel'}} : {}};
    });
    const queryClient = createTestQueryClient();
    render(
        <QueryClientProvider client={queryClient}>
            <ApplicationTimeProvider><TimeTravelIndicator/></ApplicationTimeProvider>
        </QueryClientProvider>
    );
    return {fetchSpy};
};

afterEach(() => {
    vi.unstubAllGlobals();
});

describe('TimeTravelIndicator', () => {
    it('shows application date and time when the timeTravel link is present', async () => {
        setup({withTemplate: false});

        expect(await screen.findByText(/17\.\s*5\.\s*2030\s+10:0\d/)).toBeInTheDocument();
    });

    it('shows nothing without the timeTravel link', async () => {
        const {fetchSpy} = setup({withLink: false});

        await waitFor(() => expect(fetchSpy).toHaveBeenCalled());
        expect(screen.queryByText(/2030/)).not.toBeInTheDocument();
        expect(screen.queryByRole('button')).not.toBeInTheDocument();
    });

    it('hides the +1 den button without the advanceTime template', async () => {
        setup({withTemplate: false});

        await screen.findByText(/2030/);
        expect(screen.queryByRole('button', {name: '+1 den'})).not.toBeInTheDocument();
    });

    it('advances time on click and shows the refetched application date', async () => {
        const {fetchSpy} = setup();
        await userEvent.click(await screen.findByRole('button', {name: '+1 den'}));

        expect(await screen.findByText(/18\.\s*5\.\s*2030/)).toBeInTheDocument();
        const post = fetchSpy.mock.calls.find(([, init]) => init?.method === 'POST');
        expect(String(post?.[0])).toContain('/api/time-travel');
    });

    it('hides the clock for a user without advanceTime when time travel is not active', async () => {
        const {fetchSpy} = setup({withTemplate: false, active: false});

        await waitFor(() => expect(fetchSpy).toHaveBeenCalledTimes(2));
        await waitFor(() => expect(screen.queryByText(/2030/)).not.toBeInTheDocument());
    });

    it('shows the clock to an administrator when time travel is not active', async () => {
        setup({active: false});

        expect(await screen.findByText(/2030/)).toBeInTheDocument();
    });

    it('highlights the time while time travel is active', async () => {
        setup();

        expect(await screen.findByText(/2030/)).toHaveClass('text-amber-700', 'font-semibold');
    });

    it('does not highlight the time when time travel is not active', async () => {
        setup({active: false});

        const time = await screen.findByText(/2030/);
        expect(time).not.toHaveClass('text-amber-700');
        expect(time).not.toHaveClass('font-semibold');
    });

    it('hides the Reset button without the resetTime template', async () => {
        setup();

        await screen.findByText(/2030/);
        expect(screen.queryByRole('button', {name: 'Reset'})).not.toBeInTheDocument();
    });

    it('opens a confirmation dialog on Reset click without posting', async () => {
        const {fetchSpy} = setup({withReset: true});
        await userEvent.click(await screen.findByRole('button', {name: 'Reset'}));

        expect(await screen.findByText(labels.timeTravel.resetConfirm)).toBeInTheDocument();
        expect(fetchSpy.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
    });

    it('does nothing when the reset is cancelled', async () => {
        const {fetchSpy} = setup({withReset: true});
        await userEvent.click(await screen.findByRole('button', {name: 'Reset'}));
        await userEvent.click(await screen.findByRole('button', {name: labels.buttons.cancel}));

        await waitFor(() => expect(screen.queryByText(labels.timeTravel.resetConfirm)).not.toBeInTheDocument());
        expect(fetchSpy.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
    });

    it('posts the resetTime template after confirmation', async () => {
        const {fetchSpy} = setup({withReset: true});
        await userEvent.click(await screen.findByRole('button', {name: 'Reset'}));
        await userEvent.click(await screen.findByRole('button', {name: labels.timeTravel.resetConfirmButton}));

        await waitFor(() => {
            const post = fetchSpy.mock.calls.find(([, init]) => init?.method === 'POST');
            expect(String(post?.[0])).toContain('/api/time-travel/reset');
        });
        await waitFor(() => expect(screen.queryByText(labels.timeTravel.resetConfirm)).not.toBeInTheDocument());
    });
});
