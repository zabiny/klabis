import '@testing-library/jest-dom';
import {screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {labels} from '../../localization';
import type {HalResponse} from '../../api';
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

const fetchSpy = vi.fn();

const groupWithTrainee = (outsideAgeRange: boolean): HalResponse => buildTrainingGroupDetail({
    members: [buildTrainee({memberId: 'm-1', firstName: 'Jan', lastName: 'Novák', ageThisYear: 12, outsideAgeRange})],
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
        renderPage(groupWithTrainee(false));

        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(fetchSpy).not.toHaveBeenCalled();
    });

    it.each([
        {title: 'shows', outsideAgeRange: true},
        {title: 'hides', outsideAgeRange: false},
    ])('$title the "Mimo věk" badge when outsideAgeRange is $outsideAgeRange', ({outsideAgeRange}) => {
        renderPage(groupWithTrainee(outsideAgeRange));

        expect(screen.queryByText('Mimo věk') !== null).toBe(outsideAgeRange);
    });

    it('explains the badge in a tooltip with the trainee age and group range', async () => {
        const user = userEvent.setup();
        renderPage(groupWithTrainee(true));

        await user.hover(screen.getByText('Mimo věk'));

        expect(await screen.findByRole('tooltip')).toHaveTextContent('12 let, skupina 8–10');
    });

    it('has no member section when the server withholds the trainees', () => {
        const reduced = buildTrainingGroupDetail();
        delete reduced.members;
        renderPage(reduced);

        expect(screen.queryByRole('heading', {name: labels.sections.trainingGroupMembers})).not.toBeInTheDocument();
    });
});
