import {type ReactElement} from 'react';
import {getEnumLabel} from '../../localization';
import {Badge} from '../UI';

export const CoParticipationRuleTypeBadge = ({ruleType}: {ruleType: 'PERCENTAGE' | 'FIXED_AMOUNT'}): ReactElement => (
    <Badge variant={ruleType === 'PERCENTAGE' ? 'primary' : 'success'} size="sm">
        {getEnumLabel('coParticipationRuleType', ruleType)}
    </Badge>
);
