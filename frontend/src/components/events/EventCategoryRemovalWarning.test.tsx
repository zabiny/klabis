import '@testing-library/jest-dom';
import {screen} from '@testing-library/react';
import {renderInForm} from '../../__mocks__/eventForm';
import {EventCategoryRemovalWarning} from './EventCategoryRemovalWarning';

const originalCategories = [{id: 'c1'}, {id: 'c2'}];
const registrations = ['c1', 'c1', 'c1', 'c2'].map(id => ({category: {id}}));

const render = (categories: Array<{id?: string; name?: string}>, rows = registrations) => renderInForm(
    <EventCategoryRemovalWarning originalCategories={originalCategories} registrations={rows}/>,
    {initialValues: {categories}},
);

describe('EventCategoryRemovalWarning', () => {
    it('shows nothing while every category is kept', () => {
        render([{id: 'c1'}, {id: 'c2'}]);

        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });

    it('counts the registrations of the removed category', () => {
        render([{id: 'c2'}]);

        expect(screen.getByRole('alert'))
            .toHaveTextContent('Odebráním kategorie zůstanou 3 přihlášky bez kategorie (přihlášky se zachovají).');
    });

    it('counts all registrations when the list is replaced by categories without ids', () => {
        render([{name: 'D21'}]);

        expect(screen.getByRole('alert')).toHaveTextContent('4 přihlášky');
    });

    it('shows nothing when the removed category has no registrations', () => {
        render([{id: 'c2'}], []);

        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });
});
