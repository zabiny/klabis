import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {type Mock, vi} from 'vitest';
import type {ReactElement} from 'react';
import {MemberDisplay} from './MemberDisplay';
import {createTestQueryClient, LocationProbe} from '../../__mocks__/halDialogTest';
import {createMockResponse} from '../../__mocks__/mockFetch';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));

const member = {firstName: 'Jana', lastName: 'Nováková', registrationNumber: 'ZBM9500'};
const link = {href: 'http://localhost:8443/api/members/1'};

describe('MemberDisplay', () => {
    let fetchSpy: Mock;
    const onRowClick = vi.fn();

    beforeEach(() => {
        vi.clearAllMocks();
        fetchSpy = vi.fn().mockResolvedValue(createMockResponse(member));
        vi.stubGlobal('fetch', fetchSpy);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    const renderInRow = (display: ReactElement) => render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter>
                <div onClick={onRowClick}>{display}</div>
                <LocationProbe/>
            </MemoryRouter>
        </QueryClientProvider>,
    );

    describe('with known data', () => {
        it('shows the full name as plain text without a request, even when a link is given', () => {
            renderInRow(<MemberDisplay member={member} link={link}/>);

            expect(screen.getByText('Jana Nováková')).toBeInTheDocument();
            expect(screen.queryByRole('link')).not.toBeInTheDocument();
            expect(fetchSpy).not.toHaveBeenCalled();
        });

        it('shows the requested variant', () => {
            renderInRow(<MemberDisplay member={member} variant="fullNameWithRegNumber"/>);

            expect(screen.getByText('Jana Nováková (ZBM9500)')).toBeInTheDocument();
        });
    });

    describe('with a member link', () => {
        it('loads the member and shows the name', async () => {
            renderInRow(<MemberDisplay link={link}/>);

            expect(await screen.findByText('Jana Nováková')).toBeInTheDocument();
            expect(fetchSpy.mock.calls[0][0]).toContain('/api/members/1');
            expect(screen.queryByRole('link')).not.toBeInTheDocument();
        });

        it.each([403, 404])('shows "—" without a detail link when the member cannot be loaded (%s)', async (status) => {
            fetchSpy.mockResolvedValue(createMockResponse(null, status));
            renderInRow(<MemberDisplay link={link} linkToDetail/>);

            await waitFor(() => expect(fetchSpy).toHaveBeenCalled());
            expect(screen.getByText('—')).toBeInTheDocument();
            expect(screen.queryByRole('link')).not.toBeInTheDocument();
        });
    });

    it('shows "—" without any request when it has neither data nor link', () => {
        renderInRow(<MemberDisplay linkToDetail/>);

        expect(screen.getByText('—')).toBeInTheDocument();
        expect(screen.queryByRole('link')).not.toBeInTheDocument();
        expect(fetchSpy).not.toHaveBeenCalled();
    });

    describe('linkToDetail', () => {
        it.each([
            ['known data', <MemberDisplay member={member} link={link} linkToDetail/>],
            ['a member link', <MemberDisplay link={link} linkToDetail/>],
        ])('with %s renders a link which navigates to the member and does not trigger the row click', async (_input, display) => {
            renderInRow(display);

            const detailLink = await screen.findByRole('link', {name: 'Jana Nováková'});
            expect(detailLink).toHaveAttribute('href', '/members/1');
            expect(detailLink).toHaveClass('hover:text-primary-hover');
            await userEvent.click(detailLink);

            expect(screen.getByTestId('location')).toHaveTextContent('/members/1');
            expect(onRowClick).not.toHaveBeenCalled();
        });

        it('follows the link on Enter instead of triggering the keyboard row action', async () => {
            const onRowKeyAction = vi.fn();
            renderInRow(
                // same keyboard handling as the clickable rows of KlabisTable and CardView
                <div onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        onRowKeyAction();
                    }
                }}>
                    <MemberDisplay member={member} link={link} linkToDetail/>
                </div>,
            );

            screen.getByRole('link', {name: 'Jana Nováková'}).focus();
            await userEvent.keyboard('{Enter}');

            expect(screen.getByTestId('location')).toHaveTextContent('/members/1');
            expect(onRowKeyAction).not.toHaveBeenCalled();
        });

        it('shows plain text when no link is available', () => {
            renderInRow(<MemberDisplay member={member} linkToDetail/>);

            expect(screen.getByText('Jana Nováková')).toBeInTheDocument();
            expect(screen.queryByRole('link')).not.toBeInTheDocument();
        });
    });
});
