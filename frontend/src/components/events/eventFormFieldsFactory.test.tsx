import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import {Form, Formik} from 'formik';
import {vi} from 'vitest';
import {eventFormFieldsFactory} from './eventFormFieldsFactory.tsx';
import type {HalFormsInputProps} from '../HalNavigator2/halforms/types.ts';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {eventFormQueries} from '../../__mocks__/eventForm';
import {labels} from '../../localization';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));

function createConf(name: string, type = 'text', overrides: Partial<HalFormsInputProps> = {}): HalFormsInputProps {
    return {
        prop: {name, type, prompt: name},
        errorText: undefined,
        subElementProps: vi.fn() as unknown as HalFormsInputProps['subElementProps'],
        ...overrides,
    };
}

describe('eventFormFieldsFactory', () => {
    beforeEach(() => {
        vi.mocked(useAuthorizedQuery).mockImplementation(eventFormQueries(() => ({
            '/api/event-types': {_embedded: {eventTypeDtoList: [{id: 'type-1', name: 'Závod', sortOrder: 1}]}},
        })) as unknown as typeof useAuthorizedQuery);
    });

    it.each(['text', 'UUID'])('offers the event types for the eventTypeId field of type %s', (fieldType) => {
        render(
            <Formik initialValues={{eventTypeId: 'type-1'}} onSubmit={vi.fn()}>
                <Form>{eventFormFieldsFactory(fieldType, createConf('eventTypeId', fieldType))}</Form>
            </Formik>
        );

        const select = screen.getByRole('combobox', {name: labels.eventForm.fields.eventTypeId});
        expect(within(select).getAllByRole('option').map(option => option.textContent)).toEqual(['—', 'Závod']);
        expect(select).toHaveValue('type-1');
    });

    describe('shared-service boolean fields (event-shared-transport-accommodation 6.1)', () => {
        // The backend serialises boolean HAL-FORMS properties with type "Boolean"
        // (Spring HATEOAS has no HtmlInputType for java.lang.Boolean).
        const renderField = (name: string) => render(
            <Formik initialValues={{[name]: false}} onSubmit={vi.fn()}>
                <Form>{eventFormFieldsFactory('Boolean', createConf(name, 'Boolean'))}</Form>
            </Formik>
        );

        it.each(['sharedAccommodationEnabled', 'siRentalAllowed'])('puts the label of %s beside its checkbox', (name) => {
            renderField(name);

            const checkbox = screen.getByRole('checkbox', {name});
            expect(checkbox.closest('label')).toHaveTextContent(name);
        });
    });
});
