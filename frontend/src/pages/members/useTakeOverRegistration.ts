import {useEffect, useRef} from 'react';
import {useLocation, useNavigate} from 'react-router-dom';
import type {InlineCreate} from '../../hooks/useInlineCreate.tsx';
import {renderRegistrationForm} from './RegistrationForm.tsx';

export interface TakeOverState {
    takeOverLegalGuardianId?: string;
    returnTo?: string;
}

export const useTakeOverRegistration = (create: InlineCreate): void => {
    const location = useLocation();
    const navigate = useNavigate();
    const takeOverHandled = useRef(false);

    useEffect(() => {
        const {takeOverLegalGuardianId, returnTo} = (location.state ?? {}) as TakeOverState;
        if (takeOverHandled.current || !takeOverLegalGuardianId || !create.action) return;
        takeOverHandled.current = true;
        create.open({
            layout: renderRegistrationForm(takeOverLegalGuardianId),
            onCancel: returnTo ? () => navigate(returnTo, {replace: true}) : undefined,
        });
        navigate(location.pathname + location.search, {replace: true, state: null});
        // Consumed once (takeOverHandled); re-running on every render's new callbacks would only be noise.
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [location.state, create.action?.template]);
};
