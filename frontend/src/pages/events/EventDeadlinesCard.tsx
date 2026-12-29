import type {ReactElement} from 'react';
import {Badge, SectionCard} from '../../components/UI';
import {useTodayIso} from '../../hooks/useNow.ts';
import {formatDate, getRelevantDeadlineIndex} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';

export const EventDeadlinesCard = ({deadlines}: {deadlines: string[]}): ReactElement => {
    const todayIso = useTodayIso();
    const relevantIndex = getRelevantDeadlineIndex(deadlines, todayIso);

    return (
        <SectionCard title={labels.sections.deadlines} caption>
            <ul className="space-y-1">
                {deadlines.map((deadline, index) => {
                    const isRelevant = index === relevantIndex;
                    return (
                        <li key={deadline} className="flex items-center gap-2 text-text">
                            <span className="text-text-muted">{labels.ui.deadlineOrdinal(index + 1)}</span>
                            <span className={isRelevant ? 'num font-bold text-text' : 'num'}>{formatDate(deadline)}</span>
                            {isRelevant && (
                                <Badge variant="primary">{labels.ui.currentDeadline}</Badge>
                            )}
                        </li>
                    );
                })}
            </ul>
        </SectionCard>
    );
};
