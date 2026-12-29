import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {describe, expect, it, vi} from 'vitest';
import {HalFormTemplateButton} from './HalFormTemplateButton';

const template = {method: 'POST' as const, title: 'Publikovat', properties: []};
const icon = <svg data-testid="icon"/>;

describe('HalFormTemplateButton', () => {
    it('puts the icon beside the label, not inside it', () => {
        render(<HalFormTemplateButton template={template} templateName="publish" onClick={vi.fn()} icon={icon}/>);

        const button = screen.getByRole('button', {name: 'Publikovat'});
        expect(button.firstElementChild).toContainElement(screen.getByTestId('icon'));
        expect(button.firstElementChild).not.toHaveTextContent('Publikovat');
    });

    it('keeps an icon-only button named', () => {
        render(<HalFormTemplateButton template={template} templateName="publish" onClick={vi.fn()} icon={icon} hideLabel/>);

        const button = screen.getByRole('button', {name: 'Publikovat'});
        expect(button).toContainElement(screen.getByTestId('icon'));
        expect(button).toHaveTextContent('');
    });
});
