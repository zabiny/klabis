import {type ReactElement} from 'react';
import {StatusScreen} from '../components/UI/StatusScreen';
import NotFoundPage from './NotFoundPage';
import ForbiddenPage from './ForbiddenPage';
import {describeError} from '../localization';

interface ErrorWithStatus {
    status?: number;
}

interface ErrorPageProps {
    error: ErrorWithStatus | Error | null | undefined;
}

function extractStatus(error: ErrorWithStatus | Error): number | undefined {
    return 'status' in error && typeof error.status === 'number' ? error.status : undefined;
}

export function ErrorPage({error}: ErrorPageProps): ReactElement | null {
    if (!error) {
        return null;
    }

    const status = extractStatus(error);

    if (status === 404) {
        return <NotFoundPage/>;
    }

    if (status === 403 || status === 401) {
        return <ForbiddenPage/>;
    }

    return (
        <StatusScreen>
            <h1 className="text-2xl font-semibold text-text lg:text-2xl">
                Něco se pokazilo
            </h1>
            <p className="text-sm">
                {describeError(error)}
            </p>
        </StatusScreen>
    );
}
