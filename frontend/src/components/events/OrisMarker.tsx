import type {ReactElement} from 'react';
import {RefreshCw} from 'lucide-react';
import {Badge} from '../UI';
import {labels} from '../../localization';

/** Marks a value that ORIS owns. Keep it outside the field's <label>, so it stays out of the input's accessible name. */
export const OrisMarker = (): ReactElement => (
    <Badge variant="info" size="sm" className="!rounded-full border border-info !bg-info-bg !py-0.5 leading-4 whitespace-nowrap">
        <span className="inline-flex items-center gap-1">
            <RefreshCw className="w-3 h-3" aria-hidden="true"/>
            {labels.eventForm.orisMarker}
        </span>
    </Badge>
);
