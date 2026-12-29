import { useNavigate } from 'react-router-dom';
import { RequestNewTokenForm } from '../components/auth/RequestNewTokenForm';
import { useRequestNewToken } from '../hooks/useRequestNewToken';
import {AuthLayout} from '../components/auth/AuthLayout';

const PasswordExpiredPage = () => {
    const navigate = useNavigate();

    const tokenRequest = useRequestNewToken({
        onSuccess: () => {
            navigate('/login', {
                state: {
                    message: 'Pokud je váš účet stále čekající na aktivaci, obdržíte email s novým odkazem.',
                },
            });
        },
    });

    return (
        <AuthLayout>
            <RequestNewTokenForm {...tokenRequest} />
        </AuthLayout>
    );
};

export default PasswordExpiredPage;
