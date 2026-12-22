import '@testing-library/jest-dom';
import {fireEvent, screen} from '@testing-library/react';
import {eventFieldProp, input, renderEventField} from '../../__mocks__/eventForm';

const render = (deadlines: string[] = [], errorText?: string) => renderEventField(
    eventFieldProp('deadlines', {type: 'date', multi: true}), {initialValues: {deadlines}}, errorText,
);

const type = (label: string, value: string) => fireEvent.change(input(label), {target: {value}});
const leave = (label: string) => fireEvent.blur(input(label));

describe('EventDeadlinesField', () => {
    it('opens each deadline only after the previous one is filled', () => {
        const {values} = render();

        expect(input('2. termín')).toBeDisabled();
        expect(input('3. termín')).toBeDisabled();
        type('1. termín', '2027-02-01');
        expect(input('2. termín')).toBeEnabled();
        expect(input('3. termín')).toBeDisabled();
        type('2. termín', '2027-02-10');
        expect(input('3. termín')).toBeEnabled();

        expect(values().deadlines).toEqual(['2027-02-01', '2027-02-10']);
    });

    it('keeps the later deadlines while a date being typed is temporarily incomplete', () => {
        const {values} = render(['2027-02-01', '2027-02-10', '2027-02-20']);

        // A native date input reports '' until all segments form a valid date.
        type('1. termín', '');
        expect(input('2. termín')).toHaveValue('2027-02-10');
        expect(input('3. termín')).toHaveValue('2027-02-20');
        type('1. termín', '2027-02-02');
        leave('1. termín');

        expect(values().deadlines).toEqual(['2027-02-02', '2027-02-10', '2027-02-20']);
    });

    it('drops the later deadlines when the field is left empty', () => {
        const {values} = render(['2027-02-01', '2027-02-10', '2027-02-20']);

        type('1. termín', '');
        leave('1. termín');

        expect(input('2. termín')).toHaveValue('');
        expect(input('3. termín')).toHaveValue('');
        expect(values().deadlines).toEqual([]);
    });

    it('never has a hole in the value, even before the field is left', () => {
        const {values} = render(['2027-02-01', '2027-02-10', '2027-02-20']);

        type('2. termín', '');

        expect(values().deadlines).toEqual(['2027-02-01']);
    });

    it('shows the error of the deadlines', () => {
        render([], 'Uzávěrky musí jít po sobě');

        expect(screen.getByText('Uzávěrky musí jít po sobě')).toBeInTheDocument();
    });
});
