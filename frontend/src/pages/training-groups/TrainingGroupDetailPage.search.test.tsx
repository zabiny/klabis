import '@testing-library/jest-dom';
import {screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {TrainingGroupDetailPage} from './TrainingGroupDetailPage';
import {buildTrainee, buildTrainingGroupDetail, renderDetailPage} from '../../__mocks__/halGroupPageTest';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const group = buildTrainingGroupDetail({
    members: [
        buildTrainee({memberId: 'm-1', firstName: 'Jan', lastName: 'Novák', ageThisYear: 9, outsideAgeRange: false}),
        buildTrainee({memberId: 'm-2', firstName: 'Petr', lastName: 'Svoboda', ageThisYear: 9, outsideAgeRange: false}),
    ],
});

describe('TrainingGroupDetailPage — trainee search', () => {
    beforeEach(() => {
        vi.stubGlobal('fetch', vi.fn());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('narrows the trainee list to the query and shows all trainees again after clearing it', async () => {
        const user = userEvent.setup();
        renderDetailPage(<TrainingGroupDetailPage/>, group, {pathname: '/training-groups/tg-1'});
        const input = screen.getByRole('textbox', {name: 'Hledat trenovaného člena'});

        await user.type(input, 'jan');
        await waitFor(() => expect(screen.queryByText('Petr Svoboda')).not.toBeInTheDocument());
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();

        await user.clear(input);

        expect(await screen.findByText('Petr Svoboda')).toBeInTheDocument();
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
    });
});
