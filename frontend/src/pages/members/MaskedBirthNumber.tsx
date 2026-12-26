import {useState} from 'react';
import {labels} from '../../localization';

export const MaskedBirthNumber = ({value}: { value: string }) => {
    const [revealed, setRevealed] = useState(false);
    const formatted = value.includes('/')
        ? value
        : (value.length >= 7 ? `${value.substring(0, 6)}/${value.substring(6)}` : value);
    return (
        <span className="inline-flex items-center gap-2">
            {revealed ? formatted : '••••••/••••'}
            <button
                type="button"
                className="text-xs text-primary hover:text-primary-light underline"
                onClick={() => setRevealed(!revealed)}
            >
                {revealed ? labels.ui.hide : labels.ui.reveal}
            </button>
        </span>
    );
};
