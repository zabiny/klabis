import '@testing-library/jest-dom';
import {screen, waitFor} from '@testing-library/react';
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

const trainee = (id: string, firstName: string, lastName: string) => ({
    memberId: id,
    firstName,
    lastName,
    ageThisYear: 9,
    outsideAgeRange: false,
    joinedAt: '2025-01-15T00:00:00Z',
    _links: {self: {href: `/api/training-groups/tg-1/members/${id}`}, member: {href: `/api/members/${id}`}},
});

const group: HalResponse = {
    id: 'tg-1',
    name: 'Žáci',
    ageRange: {minAge: 8, maxAge: 10},
    trainers: [],
    members: [
        trainee('m-1', 'Jan', 'Novák'),
        trainee('m-2', 'Jana', 'Dvořáková'),
        trainee('m-3', 'Petr', 'Svoboda'),
    ],
    _links: {self: {href: '/api/training-groups/tg-1'}},
};

const renderPage = () => renderDetailPage(<TrainingGroupDetailPage/>, group, {pathname: '/training-groups/tg-1'});

describe('TrainingGroupDetailPage — trainee search', () => {
    beforeEach(() => {
        vi.stubGlobal('fetch', vi.fn());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('narrows the list to trainees matching the first name', async () => {
        const user = userEvent.setup();
        renderPage();

        await user.type(screen.getByRole('textbox', {name: 'Hledat trenovaného člena'}), 'jan');

        await waitFor(() => expect(screen.queryByText('Petr Svoboda')).not.toBeInTheDocument());
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(screen.getByText('Jana Dvořáková')).toBeInTheDocument();
    });

    it('matches regardless of diacritics', async () => {
        const user = userEvent.setup();
        renderPage();

        await user.type(screen.getByRole('textbox', {name: 'Hledat trenovaného člena'}), 'dvorakova');

        await waitFor(() => expect(screen.queryByText('Jan Novák')).not.toBeInTheDocument());
        expect(screen.getByText('Jana Dvořáková')).toBeInTheDocument();
        expect(screen.queryByText('Petr Svoboda')).not.toBeInTheDocument();
    });

    it('shows all trainees again after clearing the search', async () => {
        const user = userEvent.setup();
        renderPage();
        const input = screen.getByRole('textbox', {name: 'Hledat trenovaného člena'});

        await user.type(input, 'jan');
        await waitFor(() => expect(screen.queryByText('Petr Svoboda')).not.toBeInTheDocument());
        await user.clear(input);

        expect(await screen.findByText('Petr Svoboda')).toBeInTheDocument();
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(screen.getByText('Jana Dvořáková')).toBeInTheDocument();
    });
});
