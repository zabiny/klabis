import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {SectionCard} from './SectionCard';

describe('SectionCard', () => {
    it('is a section named by its title, which stays on paper', () => {
        render(<SectionCard title="Účastníci">obsah</SectionCard>);

        expect(screen.getByRole('region', {name: 'Účastníci'})).toHaveTextContent('obsah');
        // The print style hides every <header>.
        expect(screen.getByRole('heading', {name: 'Účastníci'}).closest('header')).toBeNull();
    });
});
