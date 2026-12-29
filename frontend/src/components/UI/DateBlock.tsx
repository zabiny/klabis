import type {ReactElement} from 'react';

const month = new Intl.DateTimeFormat('cs-CZ', {month: 'short'});

/** Calendar leaf of a list row. Decorative: the row text carries the full date. */
export const DateBlock = ({date}: {date: string}): ReactElement => {
    const [year, monthNumber, day] = date.split('-').map(part => parseInt(part, 10));
    return (
        <span aria-hidden="true" className="w-12 flex-none overflow-hidden rounded-md border border-border bg-surface text-center">
            <span className="block bg-primary text-[11px] font-semibold uppercase leading-[18px] tracking-wide text-on-primary">
                {month.format(new Date(year, monthNumber - 1, 1))}
            </span>
            <span className="num block text-lg font-semibold leading-[26px] text-text">{day}</span>
        </span>
    );
};
