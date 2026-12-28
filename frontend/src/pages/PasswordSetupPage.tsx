import {useEffect, useState} from 'react';
import {useNavigate, useSearchParams} from 'react-router-dom';
import {Alert, Button, Card, Spinner} from '../components/UI';
import {AuthLayout} from '../components/auth/AuthLayout';
import {PasswordSetupForm} from '../components/auth/PasswordSetupForm';
import {validateToken} from '../api/passwordSetup';
import {describeError} from '../localization';
import {usePasswordSetup} from '../hooks/usePasswordSetup';

/**
 * PasswordSetupPage - Public page for setting up password via token from email
 * Route: /password-setup?token=XYZ
 */
const PasswordSetupPage = () => {
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const token = searchParams.get('token');

    const [isValidating, setIsValidating] = useState(true);
    const [isValid, setIsValid] = useState(false);
    const [validationError, setValidationError] = useState<string | null>(null);

    useEffect(() => {
        if (!token) {
            setValidationError('Token nebyl nalezen. Prosím použijte odkaz z emailu.');
            setIsValidating(false);
            return;
        }

        const validateTokenAsync = async () => {
            try {
                await validateToken(token);
                setIsValid(true);
            } catch (error) {
                setValidationError(describeError(error));
            } finally {
                setIsValidating(false);
            }
        };

        validateTokenAsync();
    }, [token]);

    const handleSuccess = () => {
        navigate('/login', {
            state: {
                message: 'Účet byl úspěšně aktivován. Nyní se můžete přihlásit.',
            },
        });
    };

    const passwordSetup = usePasswordSetup(
        token ?? '',
        {onSuccess: handleSuccess},
    );

    const handleRequestNewToken = () => {
        navigate('/password-setup/request');
    };

    if (isValidating) {
        return (
            <AuthLayout>
                <div className="text-center">
                    <Spinner size="lg" />
                    <p className="mx-auto mt-4">Ověřuji token...</p>
                </div>
            </AuthLayout>
        );
    }

    if (validationError || !isValid) {
        return (
            <AuthLayout>
                <Alert severity="error">
                    {validationError || 'Token je neplatný.'}
                </Alert>

                <Card className="p-6">
                    <h2 className="mb-2 text-lg font-semibold text-text lg:text-lg">
                        Potřebujete nový token?
                    </h2>
                    <p className="mb-4 text-sm">
                        Pokud platnost vašeho tokenu vypršela nebo jste ho již použili,
                        můžete si vyžádat nový pomocí registračního čísla a emailu.
                    </p>
                    <Button
                        onClick={handleRequestNewToken}
                        variant="primary"
                        fullWidth
                    >
                        Vyžádat nový token
                    </Button>
                </Card>
            </AuthLayout>
        );
    }

    return (
        <AuthLayout>
            <PasswordSetupForm {...passwordSetup} />
        </AuthLayout>
    );
};

export default PasswordSetupPage;
