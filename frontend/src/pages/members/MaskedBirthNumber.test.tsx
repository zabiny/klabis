import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MaskedBirthNumber} from './MaskedBirthNumber';

describe('MaskedBirthNumber', () => {
    it.each([
        ['backend already includes the slash', '900515/0123'],
        ['backend returns it without the slash', '9005150123'],
    ])('reveals birth number as 900515/0123 when %s', async (_label, birthNumber) => {
        const user = userEvent.setup();
        render(<MaskedBirthNumber value={birthNumber}/>);

        await user.click(screen.getByRole('button', {name: /zobrazit/i}));

        expect(screen.getByText('900515/0123')).toBeInTheDocument();
        expect(screen.queryByText('900515//0123')).not.toBeInTheDocument();
    });
});
