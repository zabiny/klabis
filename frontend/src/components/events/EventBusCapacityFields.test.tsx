import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {Formik} from 'formik';
import {getFieldLabel} from '../../localization';
import {EventBusCapacityFields} from './EventBusCapacityFields';

const renderRow = (name: string) => <div>{getFieldLabel(name)}<input data-testid={`input-${name}`}/></div>;

const renderFields = (transportMode: string | undefined, hasField: (name: string) => boolean = () => true) =>
    render(
        <Formik initialValues={{transportMode}} onSubmit={() => undefined}>
            <dl>
                <EventBusCapacityFields renderRow={renderRow} hasField={hasField}/>
            </dl>
        </Formik>
    );

describe('EventBusCapacityFields', () => {
    it('shows capacity and substitutes when the mode has a bus', () => {
        renderFields('CLUB_BUS');

        expect(screen.getByText('Kapacita autobusu')).toBeInTheDocument();
        expect(screen.getByTestId('input-busCapacity')).toBeInTheDocument();
        expect(screen.getByText('Počet náhradníků')).toBeInTheDocument();
        expect(screen.getByTestId('input-busSubstitutes')).toBeInTheDocument();
    });

    it('shows capacity and substitutes in the combined mode', () => {
        renderFields('COMBINED');

        expect(screen.getByTestId('input-busCapacity')).toBeInTheDocument();
        expect(screen.getByTestId('input-busSubstitutes')).toBeInTheDocument();
    });

    it.each(['NONE', 'CARPOOL', undefined])('hides the fields when the mode is %s', (mode) => {
        renderFields(mode);

        expect(screen.queryByTestId('input-busCapacity')).not.toBeInTheDocument();
        expect(screen.queryByTestId('input-busSubstitutes')).not.toBeInTheDocument();
    });

    it('renders only fields present in the template', () => {
        renderFields('CLUB_BUS', (name) => name === 'busCapacity');

        expect(screen.getByTestId('input-busCapacity')).toBeInTheDocument();
        expect(screen.queryByTestId('input-busSubstitutes')).not.toBeInTheDocument();
    });
});
