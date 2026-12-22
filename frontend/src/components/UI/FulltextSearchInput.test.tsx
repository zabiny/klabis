import '@testing-library/jest-dom';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { FulltextSearchInput } from './FulltextSearchInput';

const renderInput = ({
    value = '',
    onChange = vi.fn(),
    minChars,
    debounceMs,
}: {
    value?: string;
    onChange?: ReturnType<typeof vi.fn>;
    minChars?: number;
    debounceMs?: number;
} = {}) => {
    const utils = render(
        <FulltextSearchInput
            value={value}
            onChange={onChange}
            placeholder="Hledat..."
            ariaLabel="Fulltext hledání"
            minChars={minChars}
            debounceMs={debounceMs}
        />,
    );
    return { ...utils, onChange };
};

const typeInto = (input: HTMLElement, value: string) => {
    fireEvent.change(input, { target: { value } });
};

describe('FulltextSearchInput', () => {
    describe('initial render', () => {
        it('renders input with placeholder', () => {
            renderInput();
            expect(screen.getByPlaceholderText('Hledat...')).toBeInTheDocument();
        });

        it('renders with correct aria-label', () => {
            renderInput();
            expect(screen.getByRole('textbox', { name: 'Fulltext hledání' })).toBeInTheDocument();
        });

        it('shows empty input when value prop is empty', () => {
            renderInput({ value: '' });
            expect(screen.getByRole('textbox')).toHaveValue('');
        });

        it('shows initial value from value prop', () => {
            renderInput({ value: 'abc' });
            expect(screen.getByRole('textbox')).toHaveValue('abc');
        });
    });

    describe('debounce', () => {
        beforeEach(() => {
            vi.useFakeTimers();
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        it('does not call onChange before 250ms', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'abc');

            act(() => {
                vi.advanceTimersByTime(100);
            });

            expect(onChange).not.toHaveBeenCalled();
        });

        it('calls onChange after 250ms debounce with >= 2 chars', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'abc');

            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledOnce();
            expect(onChange).toHaveBeenCalledWith('abc');
        });

        it('resets debounce on each change — single onChange call at end', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'ab');
            act(() => {
                vi.advanceTimersByTime(100);
            });
            expect(onChange).not.toHaveBeenCalled();

            typeInto(input, 'abc');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledOnce();
            expect(onChange).toHaveBeenCalledWith('abc');
        });
    });

    describe('min-chars gate', () => {
        beforeEach(() => {
            vi.useFakeTimers();
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        it('emits "" when input has 1 char (below min-chars)', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'a');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('');
        });

        it('emits "" for whitespace-only input', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, '  ');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('');
        });

        it('emits trimmed value when input has exactly 2 chars', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'ab');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('ab');
        });

        it('emits "" when input falls below min chars after a valid emit', () => {
            const onChange = vi.fn();
            renderInput({ value: 'abc', onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'a');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('');
        });

        it('emits trimmed value', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, ' ab ');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('ab');
        });

        it('clears the input and emits ""', () => {
            const onChange = vi.fn();
            renderInput({ value: 'abc', onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, '');
            act(() => {
                vi.advanceTimersByTime(300);
            });

            expect(onChange).toHaveBeenCalledWith('');
        });
    });

    describe('no-op guard', () => {
        beforeEach(() => {
            vi.useFakeTimers();
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        it('does not call onChange a second time when effective value is unchanged', () => {
            const onChange = vi.fn();
            renderInput({ onChange });
            const input = screen.getByRole('textbox');

            typeInto(input, 'abc');
            act(() => {
                vi.advanceTimersByTime(300);
            });
            expect(onChange).toHaveBeenCalledOnce();

            typeInto(input, 'abc');
            act(() => {
                vi.advanceTimersByTime(300);
            });
            expect(onChange).toHaveBeenCalledOnce();
        });
    });

    describe('external value prop sync', () => {
        it('updates visible input when value prop changes externally', () => {
            const { rerender } = renderInput({ value: 'abc' });
            expect(screen.getByRole('textbox')).toHaveValue('abc');

            rerender(
                <FulltextSearchInput
                    value="xyz"
                    onChange={vi.fn()}
                    placeholder="Hledat..."
                    ariaLabel="Fulltext hledání"
                />,
            );

            expect(screen.getByRole('textbox')).toHaveValue('xyz');
        });

        it('emits again when the same text is retyped after the value was reset externally', () => {
            vi.useFakeTimers();
            try {
                const onChange = vi.fn();
                const props = {onChange, placeholder: 'Hledat...', ariaLabel: 'Fulltext hledání'};
                const { rerender } = render(<FulltextSearchInput value="" {...props} />);
                const input = screen.getByRole('textbox');

                typeInto(input, 'abc');
                act(() => { vi.advanceTimersByTime(300); });
                expect(onChange).toHaveBeenCalledTimes(1);

                rerender(<FulltextSearchInput value="abc" {...props} />);
                rerender(<FulltextSearchInput value="" {...props} />);
                expect(input).toHaveValue('');

                typeInto(input, 'abc');
                act(() => { vi.advanceTimersByTime(300); });
                expect(onChange).toHaveBeenCalledTimes(2);
            } finally {
                vi.useRealTimers();
            }
        });

        it('clears visible input when value prop is reset to empty', () => {
            const { rerender } = renderInput({ value: 'hello' });

            rerender(
                <FulltextSearchInput
                    value=""
                    onChange={vi.fn()}
                    placeholder="Hledat..."
                    ariaLabel="Fulltext hledání"
                />,
            );

            expect(screen.getByRole('textbox')).toHaveValue('');
        });
    });

    describe('echo of the emitted value', () => {
        const props = {placeholder: 'Hledat...', ariaLabel: 'Fulltext hledání'};

        beforeEach(() => {
            vi.useFakeTimers();
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        const pause = () => act(() => { vi.advanceTimersByTime(300); });

        const renderControlled = (initialValue = '') => {
            const onChange = vi.fn();
            const view = render(<FulltextSearchInput value={initialValue} onChange={onChange} {...props} />);
            const setValue = (value: string) =>
                view.rerender(<FulltextSearchInput value={value} onChange={onChange} {...props} />);
            return {onChange, setValue, input: screen.getByRole('textbox')};
        };

        it('keeps the typed trailing space', () => {
            const {onChange, setValue, input} = renderControlled();

            typeInto(input, 'podzim ');
            pause();
            setValue(onChange.mock.lastCall?.[0]);

            expect(input).toHaveValue('podzim ');
        });

        it('keeps the single remaining character after deleting below min-chars', () => {
            const {onChange, setValue, input} = renderControlled('nov');

            typeInto(input, 'n');
            pause();
            setValue(onChange.mock.lastCall?.[0]);

            expect(input).toHaveValue('n');
        });

        it('emits again when earlier text is retyped after an external change to another value', () => {
            const {onChange, setValue, input} = renderControlled();
            typeInto(input, 'abc');
            pause();
            setValue('abc');

            setValue('xyz');
            typeInto(input, 'abc');
            pause();

            expect(onChange).toHaveBeenCalledTimes(2);
            expect(onChange).toHaveBeenLastCalledWith('abc');
        });

        it('drops the pending text when the value is reset externally', () => {
            const {onChange, setValue, input} = renderControlled('abc');

            typeInto(input, 'abcd');
            setValue('');
            pause();

            expect(input).toHaveValue('');
            expect(onChange).not.toHaveBeenCalled();
        });
    });
});
