import '@testing-library/jest-dom';
import {screen} from '@testing-library/react';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {eventFieldProp, eventFormQueries, renderEventField, type RenderFormOptions} from '../../__mocks__/eventForm';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));
vi.mock('../../contexts/halRouteContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/halRouteContext')>()),
    useHalRoute: () => ({resourceData: {_links: {categoryPresets: {href: '/api/category-presets'}}}}),
}));

const render = (categories: unknown[] = [], options: Partial<RenderFormOptions<Record<string, unknown>>> = {}) =>
    renderEventField(eventFieldProp('categories', {type: 'CategoryRequest', multi: true}), {initialValues: {categories}, ...options});

const names = () => screen.getAllByRole('textbox', {name: /^Kategorie/});
const fees = () => screen.getAllByRole('spinbutton', {name: 'Startovné kategorie (volitelné)'});

describe('EventCategoriesField', () => {
    beforeEach(() => {
        vi.mocked(useAuthorizedQuery).mockImplementation(eventFormQueries(() => ({})) as unknown as typeof useAuthorizedQuery);
    });

    it('edits categories in a table: adds and removes rows', async () => {
        const {user, values} = render();

        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));
        expect(screen.getByRole('columnheader', {name: 'Kategorie'})).toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Vlastní startovné'})).toBeInTheDocument();
        await user.type(names()[0], 'H21');
        expect(values().categories).toEqual([{name: 'H21'}]);

        await user.click(screen.getByRole('button', {name: 'Odebrat kategorii'}));
        expect(values().categories).toEqual([]);
    });

    it('starts a new row with an empty name, the same as a name typed and deleted', async () => {
        const {user, values} = render();

        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));
        expect(values().categories).toEqual([{name: ''}]);

        await user.type(names()[0], 'H21');
        await user.clear(names()[0]);
        expect(values().categories).toEqual([{name: ''}]);
    });

    it('removes only the chosen row, keeping the ids of the others', async () => {
        const {user, values} = render([{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}]);

        await user.click(screen.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(values().categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it('enters a new own fee in CZK and sends null for an emptied one', async () => {
        const {user, values} = render([{id: 'c1', name: 'D21'}]);

        await user.type(fees()[0], '150');
        expect(values().categories).toEqual([{id: 'c1', name: 'D21', fee: {amount: '150', currency: 'CZK'}}]);
        expect(screen.getByText('Kč')).toBeInTheDocument();

        await user.clear(fees()[0]);
        expect(values().categories).toEqual([{id: 'c1', name: 'D21', fee: null}]);
    });

    it('keeps the currency of an existing own fee that was cleared and retyped', async () => {
        const {user, values} = render([{id: 'c1', name: 'D21', fee: {amount: 20, currency: 'EUR'}}]);

        await user.clear(fees()[0]);
        await user.type(fees()[0], '30');

        expect(values().categories).toEqual([{id: 'c1', name: 'D21', fee: {amount: '30', currency: 'EUR'}}]);
        expect(screen.getByText('EUR')).toBeInTheDocument();
    });

    it('shows the errors of a row at its inputs', () => {
        render([{name: 'D21'}, {name: ''}], {
            initialErrors: {categories: [undefined, {name: 'Vyplňte název', fee: {currency: 'Neznámá měna'}}] as never},
        });

        expect(names()[1].closest('tr')).toHaveTextContent('Vyplňte název');
        expect(fees()[1].closest('tr')).toHaveTextContent('Neznámá měna');
        expect(names()[0].closest('tr')).not.toHaveTextContent('Vyplňte název');
    });

    it('moves the row errors with their rows when an earlier row is removed', async () => {
        const {user} = render([{name: 'D21'}, {name: 'H21'}, {name: ''}], {
            initialErrors: {categories: [undefined, undefined, {name: 'Vyplňte název'}] as never},
        });

        await user.click(screen.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(names()[0].closest('tr')).not.toHaveTextContent('Vyplňte název');
        expect(names()[1].closest('tr')).toHaveTextContent('Vyplňte název');
    });

    it('replaces the list by a preset and forgets the errors of the old rows', async () => {
        const {user, values} = render([{name: ''}], {
            initialErrors: {categories: [{name: 'Vyplňte název'}] as never},
        });

        await user.click(screen.getByRole('button', {name: 'Vybrat ze šablon'}));
        await user.click(screen.getByRole('button', {name: 'Sprint'}));

        expect(values().categories).toEqual([{name: 'D21'}]);
        expect(screen.queryByText('Vyplňte název')).not.toBeInTheDocument();
    });
});
