import '@testing-library/jest-dom';
import {screen, within} from '@testing-library/react';
import {eventFieldProp, inline, renderEventField} from '../../__mocks__/eventForm';

const render = (options: string[]) => renderEventField(
    eventFieldProp('ranking', {options: inline(options)}), {initialValues: {ranking: 'ŽB'}},
);

const select = () => screen.getByRole('combobox', {name: 'Žebříček'});

describe('EventRankingField', () => {
    it('selects the stored ranking and offers the listed levels', () => {
        render(['ŽA', 'ŽB']);

        expect(select()).toHaveValue('ŽB');
        expect(within(select()).getByRole('option', {name: 'ŽA'})).toBeInTheDocument();
    });

    it('keeps the stored ranking selected when there are no options', () => {
        const {values} = render([]);

        expect(select()).toHaveValue('ŽB');
        expect(values().ranking).toBe('ŽB');
    });

    it('lets another ranking be chosen and cleared', async () => {
        const {user, values} = render(['ŽA', 'ŽB']);

        await user.selectOptions(select(), 'ŽA');
        expect(values().ranking).toBe('ŽA');

        await user.selectOptions(select(), '');
        expect(values().ranking).toBe('');
    });
});
