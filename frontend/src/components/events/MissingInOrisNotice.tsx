import {Badge} from '../UI';
import {labels} from '../../localization';

export function MissingInOrisNotice() {
    return (
        <div data-testid="missing-in-oris-notice">
            <Badge variant="warning">{labels.events.missingInOris}</Badge>
        </div>
    );
}
