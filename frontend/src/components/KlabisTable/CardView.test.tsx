import '@testing-library/jest-dom';
import {fireEvent, render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import {CardView} from './CardView.tsx';

describe('CardView custom mobile rows', () => {
    const columns = [{name: 'name', label: 'Název', hidden: false, sortable: false, alwaysVisible: false}];

    it('renders the custom row instead of the label/value pairs and keeps the row clickable', () => {
        const onRowClick = vi.fn();
        render(<CardView data={[{name: 'Jarní závod'}]} columns={columns} emptyMessage="Nic" onRowClick={onRowClick}
                         renderItem={(item) => <span>Vlastní {item.name}</span>}/>);

        expect(screen.queryByText('Název')).not.toBeInTheDocument();
        fireEvent.click(screen.getByText('Vlastní Jarní závod'));
        expect(onRowClick).toHaveBeenCalledWith({name: 'Jarní závod'});
    });
});
