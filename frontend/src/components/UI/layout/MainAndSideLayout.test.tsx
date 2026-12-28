import {render, screen} from '@testing-library/react';
import {describe, expect, it} from 'vitest';
import {MainAndSideLayout} from './MainAndSideLayout.tsx';

const follows = (first: HTMLElement, second: HTMLElement) =>
    Boolean(first.compareDocumentPosition(second) & Node.DOCUMENT_POSITION_FOLLOWING);

describe('MainAndSideLayout', () => {
    it('keeps the main content before the side cards, as they are read on screen', () => {
        render(<MainAndSideLayout main={<p>Členové</p>} side={<p>Správci</p>}/>);

        expect(follows(screen.getByText('Členové'), screen.getByText('Správci'))).toBe(true);
        expect(screen.getByText('Členové').parentElement).toHaveClass('lg:col-span-2');
    });

    it('gives the main content the whole width without side cards', () => {
        render(<MainAndSideLayout main={<p>Členové</p>} side={false}/>);

        expect(screen.getByText('Členové').parentElement).toHaveClass('lg:col-span-3');
    });

    it('gives the side cards the whole width without main content', () => {
        render(<MainAndSideLayout main={undefined} side={<p>Správci</p>}/>);

        expect(screen.getByText('Správci').parentElement).toHaveClass('lg:col-span-3');
    });
});
