import {render, screen} from '@testing-library/react';
import {JsonPreview} from './JsonPreview';

describe('JsonPreview Component', () => {
    describe('Rendering', () => {
        it('should render label as heading', () => {
            render(<JsonPreview data={{}} label="Test Label"/>);
            const heading = screen.getByText('Test Label');
            expect(heading.tagName).toBe('H2');
        });

        it('should use default label when not provided', () => {
            render(<JsonPreview data={{}}/>);
            expect(screen.getByText('Data')).toBeInTheDocument();
        });

        it('should render data as formatted JSON', () => {
            const testData = {name: 'John', age: 30};
            render(<JsonPreview data={testData}/>);
            const preElement = screen.getByText(/John/);
            expect(preElement.tagName).toBe('PRE');
        });
    });

    describe('Label Variations', () => {
        it('should render custom label', () => {
            render(<JsonPreview data={{}} label="Custom Label"/>);
            expect(screen.getByText('Custom Label')).toBeInTheDocument();
        });
    });
});
