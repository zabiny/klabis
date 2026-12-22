import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {Formik} from 'formik';
import {getFieldLabel} from '../../localization';
import {EventAccommodationCapacityFields} from './EventAccommodationCapacityFields';

const renderRow = (name: string) => <div>{getFieldLabel(name)}<input data-testid={`input-${name}`}/></div>;

const renderFields = (enabled: boolean | undefined, hasField: (name: string) => boolean = () => true) =>
    render(
        <Formik initialValues={{sharedAccommodationEnabled: enabled}} onSubmit={() => undefined}>
            <dl>
                <EventAccommodationCapacityFields renderRow={renderRow} hasField={hasField}/>
            </dl>
        </Formik>
    );

describe('EventAccommodationCapacityFields', () => {
    it('shows capacity and substitutes when accommodation is offered', () => {
        renderFields(true);

        expect(screen.getByText('Kapacita ubytování')).toBeInTheDocument();
        expect(screen.getByTestId('input-accommodationCapacity')).toBeInTheDocument();
        expect(screen.getByText('Počet náhradníků na ubytování')).toBeInTheDocument();
        expect(screen.getByTestId('input-accommodationSubstitutes')).toBeInTheDocument();
    });

    it.each([false, undefined])('hides the fields when the offer is %s', (enabled) => {
        renderFields(enabled);

        expect(screen.queryByTestId('input-accommodationCapacity')).not.toBeInTheDocument();
        expect(screen.queryByTestId('input-accommodationSubstitutes')).not.toBeInTheDocument();
    });

    it('renders only fields present in the template', () => {
        renderFields(true, (name) => name === 'accommodationCapacity');

        expect(screen.getByTestId('input-accommodationCapacity')).toBeInTheDocument();
        expect(screen.queryByTestId('input-accommodationSubstitutes')).not.toBeInTheDocument();
    });
});
