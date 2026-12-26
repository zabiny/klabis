import type {ReactElement, ReactNode} from 'react';
import {Skeleton} from '../../components/UI';
import {ErrorPage} from '../ErrorPage.tsx';
import type {EventSubresource} from '../../hooks/useEventSubresource.ts';

interface EventSubresourceGateProps {
    subresource: EventSubresource;
    isLoading: boolean;
    error: Error | null;
    children: () => ReactNode;
}

export const EventSubresourceGate = ({subresource, isLoading, error, children}: EventSubresourceGateProps): ReactElement => {
    if (subresource.isLoading || isLoading) {
        return <Skeleton/>;
    }

    const failure = subresource.error ?? error;
    if (failure) {
        return <ErrorPage error={failure}/>;
    }

    if (subresource.event && !subresource.url) {
        return <ErrorPage error={{status: 403}}/>;
    }

    return <>{children()}</>;
};
