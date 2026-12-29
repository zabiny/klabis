import {useState} from 'react';
import {fireEvent, render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {MoneyInput, type MoneyInputProps} from './MoneyInput.tsx';

type HarnessProps = Partial<Omit<MoneyInputProps, 'value' | 'onChange'>> & {
    initialValue?: string | null;
    loadedValue?: string;
    onChange?: (value: string | null) => void;
};

const Harness = ({initialValue = null, loadedValue, onChange, ...props}: HarnessProps) => {
    const [value, setValue] = useState<string | null>(initialValue);
    return (
        <>
            <MoneyInput
                label="Částka"
                {...props}
                value={value}
                onChange={(next) => {
                    setValue(next);
                    onChange?.(next);
                }}
            />
            <button type="button" onClick={() => setValue(loadedValue ?? null)}>load</button>
        </>
    );
};

const renderInput = (props: HarnessProps = {}) => {
    const onChange = vi.fn();
    render(<Harness onChange={onChange} {...props}/>);
    return {onChange, input: screen.getByRole<HTMLInputElement>('textbox'), user: userEvent.setup()};
};

describe('MoneyInput', () => {
    it.each([
        ['250', '250 CZK', '250 Kč'],
        ['250 Kč', '250 CZK', '250 Kč'],
        ['250 kč', '250 CZK', '250 Kč'],
        ['100Kč', '100 CZK', '100 Kč'],
        ['250 CZK', '250 CZK', '250 Kč'],
        ['250czk', '250 CZK', '250 Kč'],
        ['20 eur', '20 EUR', '20 EUR'],
        ['12,5 EUR', '12.5 EUR', '12,50 EUR'],
        ['12.50 EUR', '12.5 EUR', '12,50 EUR'],
        ['1 200', '1200 CZK', '1 200 Kč'],
        ['1\u00a0200\u00a0000 Kč', '1200000 CZK', '1 200 000 Kč'],
        ['007,00', '7 CZK', '7 Kč'],
        ['0', '0 CZK', '0 Kč'],
    ])('sends "%s" as %s and shows %s after leaving the field', async (typed, sent, shown) => {
        const {input, onChange, user} = renderInput();

        await user.type(input, typed);
        await user.tab();

        expect(onChange).toHaveBeenLastCalledWith(sent);
        expect(input).toHaveValue(shown);
        expect(input).not.toHaveAttribute('aria-invalid', 'true');
    });

    it('does not rewrite the text while it is being typed', async () => {
        const {input, user} = renderInput();

        await user.type(input, '1200');

        expect(input).toHaveValue('1200');
    });

    it('shows a loaded value in the UI form', () => {
        const {input} = renderInput({initialValue: '1200 CZK'});

        expect(input).toHaveValue('1 200 Kč');
    });

    it('keeps the loaded currency when the number is edited in place', async () => {
        const {input, onChange, user} = renderInput({initialValue: '20 EUR'});

        await user.type(input, '{Backspace}5', {initialSelectionStart: 2, initialSelectionEnd: 2});
        await user.tab();

        expect(onChange).toHaveBeenLastCalledWith('25 EUR');
        expect(input).toHaveValue('25 EUR');
    });

    it('keeps the loaded currency when the whole text is replaced by a number', () => {
        const {input, onChange} = renderInput({initialValue: '20 EUR'});

        fireEvent.change(input, {target: {value: '25'}});

        expect(onChange).toHaveBeenLastCalledWith('25 EUR');
    });

    it('starts from CZK after the field was cleared', async () => {
        const {input, onChange, user} = renderInput({initialValue: '20 EUR'});

        await user.clear(input);
        await user.type(input, '25');
        await user.tab();

        expect(onChange).toHaveBeenLastCalledWith('25 CZK');
        expect(input).toHaveValue('25 Kč');
    });

    it('switches the currency by a typed code', async () => {
        const {input, onChange, user} = renderInput({initialValue: '20 EUR'});

        await user.clear(input);
        await user.type(input, '30 USD');

        expect(onChange).toHaveBeenLastCalledWith('30 USD');
    });

    it('sends null for an emptied field', async () => {
        const {input, onChange, user} = renderInput({initialValue: '20 EUR'});

        await user.clear(input);
        await user.tab();

        expect(onChange).toHaveBeenLastCalledWith(null);
        expect(screen.queryByText(/částk[au] /i)).not.toBeInTheDocument();
    });

    it.each([
        ['250 XYZ', 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.'],
        ['12,345 EUR', 'Nejvýše 2 desetinná místa.'],
        ['100 200 300,1 1', 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.'],
        ['12 50', 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.'],
        ['abc', 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.'],
        ['1.200,50', 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.'],
    ])('shows an error for "%s"', async (typed, message) => {
        const {input, user} = renderInput();

        await user.type(input, typed);
        await user.tab();

        expect(screen.getByText(message)).toBeInTheDocument();
        expect(input).toHaveAttribute('aria-invalid', 'true');
        expect(input).toHaveValue(typed);
    });

    it('refuses a negative amount', async () => {
        const {input, user} = renderInput();

        await user.type(input, '-5');
        await user.tab();

        expect(screen.getByText('Částka nesmí být záporná.')).toBeInTheDocument();
    });

    it('never turns an unparsable text into an amount', async () => {
        const {input, onChange, user} = renderInput();

        await user.type(input, '12,345');

        expect(onChange).toHaveBeenLastCalledWith('12,345');
    });

    it('refuses zero when the amount has to be positive', async () => {
        const {input, user} = renderInput({positive: true});

        await user.type(input, '0');
        await user.tab();

        expect(screen.getByText('Částka musí být větší než 0.')).toBeInTheDocument();
    });

    it('refuses another currency in a CZK-only field', async () => {
        const {input, user} = renderInput({czkOnly: true});

        await user.type(input, '20 EUR');
        await user.tab();

        expect(screen.getByText('Částka musí být v Kč.')).toBeInTheDocument();
    });

    it('takes the CZK-only message of the field', async () => {
        const {input, user} = renderInput({czkOnly: true, czkOnlyMessage: 'Účet je veden v Kč.'});

        await user.type(input, '20 EUR');
        await user.tab();

        expect(screen.getByText('Účet je veden v Kč.')).toBeInTheDocument();
    });

    it('hides the error once a valid amount is typed', async () => {
        const {input, user} = renderInput();
        await user.type(input, 'abc');
        await user.tab();

        await user.clear(input);
        await user.type(input, '5');

        expect(screen.queryByText(/Neplatná částka/)).not.toBeInTheDocument();
    });

    it('shows the error given by the caller', () => {
        renderInput({error: 'Chyba ze serveru'});

        expect(screen.getByText('Chyba ze serveru')).toBeInTheDocument();
    });

    it('reflects a value changed from outside', async () => {
        const {input, user} = renderInput({loadedValue: '100 CZK'});
        await user.type(input, '7');

        await user.click(screen.getByRole('button', {name: 'load'}));

        expect(input).toHaveValue('100 Kč');
    });

    it('passes name, required, disabled and aria-label to the input', () => {
        render(<MoneyInput name="fee" ariaLabel="Startovné" required disabled value="" onChange={vi.fn()}/>);

        const input = screen.getByRole('textbox', {name: 'Startovné'});
        expect(input).toHaveAttribute('name', 'fee');
        expect(input).toBeRequired();
        expect(input).toBeDisabled();
        expect(input).toHaveAttribute('placeholder', 'např. 250 Kč');
    });
});

describe('MoneyInput appearance options', () => {
    it('is locked against typing when read-only', async () => {
        const onChange = vi.fn();
        render(<MoneyInput value="250 CZK" onChange={onChange} ariaLabel="Částka" readOnly/>);

        await userEvent.type(screen.getByRole('textbox', {name: 'Částka'}), '1');

        expect(screen.getByRole('textbox', {name: 'Částka'})).toHaveAttribute('readonly');
        expect(screen.getByTestId('money-input-lock')).toBeInTheDocument();
        expect(onChange).not.toHaveBeenCalled();
    });

    it('gives way to the error look when the amount is invalid', () => {
        render(<MoneyInput value="250 CZK" onChange={vi.fn()} ariaLabel="Částka" tone="success" error="Chyba"/>);

        const input = screen.getByRole('textbox', {name: 'Částka'});
        expect(input).toHaveClass('border-danger');
        expect(input).not.toHaveClass('border-success', 'bg-success-subtle', 'text-success');
    });

    it('shows the sign beside the field without making it part of the value', () => {
        render(<MoneyInput value="250 CZK" onChange={vi.fn()} ariaLabel="Částka" tone="danger" sign="−"/>);

        expect(screen.getByText('−').closest('[aria-hidden="true"]')).not.toBeNull();
        expect(screen.getByRole('textbox', {name: 'Částka'})).toHaveValue('250 Kč');
    });
});
