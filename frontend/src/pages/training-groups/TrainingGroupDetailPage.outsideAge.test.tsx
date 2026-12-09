import '@testing-library/jest-dom';
import {screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {TrainingGroupDetailPage} from './TrainingGroupDetailPage';
import {renderDetailPage} from '../../__mocks__/halGroupPageTest';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const fetchSpy = vi.fn();

const buildGroup = (members?: unknown[]): HalResponse => ({
    id: 'tg-1',
    name: 'Žáci',
    ageRange: {minAge: 8, maxAge: 10},
    trainers: [],
    ...(members ? {members} : {}),
    _links: {self: {href: '/api/training-groups/tg-1'}},
});

const trainee = (overrides: Record<string, unknown>) => ({
    memberId: 'm-1',
    firstName: 'Jan',
    lastName: 'Novák',
    ageThisYear: 12,
    outsideAgeRange: false,
    joinedAt: '2025-01-15T00:00:00Z',
    _links: {self: {href: '/api/training-groups/tg-1/members/m-1'}, member: {href: '/api/members/m-1'}},
    ...overrides,
});

const renderPage = (resourceData: HalResponse) =>
    renderDetailPage(<TrainingGroupDetailPage/>, resourceData, {pathname: '/training-groups/tg-1'});

describe('TrainingGroupDetailPage — outside age range', () => {
    beforeEach(() => {
        fetchSpy.mockReset();
        vi.stubGlobal('fetch', fetchSpy);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('shows trainee name from the item without fetching the member', () => {
        renderPage(buildGroup([trainee({})]));

        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(fetchSpy).not.toHaveBeenCalled();
    });

    it('shows badge with tooltip for a trainee outside the age range', async () => {
        const user = userEvent.setup();
        renderPage(buildGroup([trainee({outsideAgeRange: true})]));

        const badge = screen.getByText('Mimo věk');
        await user.hover(badge);

        expect(await screen.findByRole('tooltip')).toHaveTextContent('12 let, skupina 8–10');
    });

    it('shows no badge for a trainee within the age range', () => {
        renderPage(buildGroup([trainee({outsideAgeRange: false})]));

        expect(screen.queryByText('Mimo věk')).not.toBeInTheDocument();
    });

    it('shows no badge and no trainees in the reduced shape', () => {
        renderPage(buildGroup());

        expect(screen.queryByText('Mimo věk')).not.toBeInTheDocument();
        expect(screen.getByText('Skupina nemá žádné členy.')).toBeInTheDocument();
    });
});
