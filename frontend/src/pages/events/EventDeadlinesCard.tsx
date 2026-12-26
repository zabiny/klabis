import type {ReactElement} from 'react';
import {Card} from '../../components/UI';
import {useTodayIso} from '../../hooks/useNow.ts';
import {formatDate, getRelevantDeadlineIndex} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';

export const EventDeadlinesCard = ({deadlines}: {deadlines: string[]}): ReactElement => {
    const todayIso = useTodayIso();
    const relevantIndex = getRelevantDeadlineIndex(deadlines, todayIso);

    return (
        <Card className="p-6">
            <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.deadlines}</h3>
            <ul className="space-y-1">
                {deadlines.map((deadline, index) => {
                    const isRelevant = index === relevantIndex;
                    return (
                        <li key={deadline} className="flex items-center gap-2 text-text-primary">
                            <span className="text-text-secondary">{labels.ui.deadlineOrdinal(index + 1)}</span>
                            <span className={isRelevant ? 'font-bold text-primary' : undefined}>{formatDate(deadline)}</span>
                            {isRelevant && (
                                <span className="text-xs font-medium text-primary">{labels.ui.currentDeadline}</span>
                            )}
                        </li>
                    );
                })}
            </ul>
        </Card>
    );
};
