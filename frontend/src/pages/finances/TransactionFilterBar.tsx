import {type ReactElement} from 'react';
import {labels} from '../../localization';
import {PillGroup} from '../../components/UI';
import {TextField} from '../../components/UI/forms';

export type TransactionTypeFilter = 'DEPOSIT' | 'OTHER' | '';

export type TransactionFilterValue = {
    type: TransactionTypeFilter | string;
    dateFrom: string;
    dateTo: string;
};

export interface TransactionFilterBarProps {
    value: TransactionFilterValue;
    onChange: (next: TransactionFilterValue) => void;
}

const TYPE_OPTIONS: {value: TransactionTypeFilter; label: string}[] = [
    {value: '', label: labels.finance.filterTypeAll},
    {value: 'DEPOSIT', label: labels.finance.typeDeposit},
    {value: 'OTHER', label: labels.finance.typeCharge},
];

export function TransactionFilterBar({value, onChange}: TransactionFilterBarProps): ReactElement {
    return (
        <div className="grid grid-cols-2 gap-3 rounded-lg border border-border bg-surface p-3 sm:flex sm:flex-wrap sm:items-end">
            <div className="sm:w-44">
                <TextField
                    compact
                    type="date"
                    label={labels.finance.filterDateFrom}
                    value={value.dateFrom}
                    onChange={(e) => onChange({...value, dateFrom: e.target.value})}
                />
            </div>
            <div className="sm:w-44">
                <TextField
                    compact
                    type="date"
                    label={labels.finance.filterDateTo}
                    value={value.dateTo}
                    onChange={(e) => onChange({...value, dateTo: e.target.value})}
                />
            </div>

            <div className="col-span-2 flex flex-col gap-1.5">
                <span className="text-sm font-medium text-text">
                    {labels.finance.filterType}
                </span>
                <PillGroup<string>
                    className="self-start"
                    options={TYPE_OPTIONS}
                    selectedValue={value.type}
                    onChange={(type) => onChange({...value, type: type as TransactionTypeFilter})}
                    ariaLabel={labels.finance.filterType}
                />
            </div>
        </div>
    );
}
