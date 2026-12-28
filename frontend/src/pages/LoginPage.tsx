import {useEffect} from 'react';
import {Link, useLocation, useNavigate, useSearchParams} from 'react-router-dom';
import {Hash, Lock, LogIn} from 'lucide-react';
import {useAuth} from '../contexts/authContext';
import {Alert} from '../components/UI/Alert';
import {Button} from '../components/UI/Button';
import {TextField} from '../components/UI/forms/TextField';
import {AuthLayout} from '../components/auth/AuthLayout';
import {labels} from '../localization/labels';

const LoginPage = () => {
    const {isAuthenticated, isLoading} = useAuth();
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const successMessage = (useLocation().state as {message?: string} | null)?.message;

    let loginError: string | null = null;
    if (searchParams.has('error')) {
        const errorParam = searchParams.get('error');
        if (!errorParam) {
            loginError = labels.errors.invalidCredentials;
        } else {
            loginError = labels.errors.configurationError;
        }
    }

    useEffect(() => {
        if (isAuthenticated) {
            navigate('/');
        }
    }, [isAuthenticated, navigate]);

    if (isLoading || isAuthenticated) {
        return null;
    }

    return (
        <AuthLayout>
            <div>
                <h1 className="text-[28px] leading-tight font-bold text-text">Klabis</h1>
                <p className="mt-1 text-sm">{labels.login.subtitle}</p>
            </div>

            {successMessage && !loginError && <Alert severity="success">{successMessage}</Alert>}
            {loginError && <Alert severity="error">{loginError}</Alert>}

            {/* Form POSTs directly to Spring Security's /login endpoint */}
            <form method="post" action="/login" className="flex w-full flex-col gap-4">
                <TextField
                    name="username"
                    label={labels.fields.registrationNumber}
                    placeholder={labels.login.registrationNumberPlaceholder}
                    autoComplete="username"
                    autoFocus
                    startAdornment={<Hash className="h-4 w-4 text-text-muted"/>}
                />

                <TextField
                    name="password"
                    type="password"
                    label={labels.login.password}
                    placeholder="••••••••"
                    autoComplete="current-password"
                    startAdornment={<Lock className="h-4 w-4 text-text-muted"/>}
                />

                <Button type="submit" size="lg" fullWidth startIcon={<LogIn className="h-[18px] w-[18px]"/>}>
                    {labels.login.submit}
                </Button>
            </form>

            <Link to="/password-setup/request" className="text-center text-sm text-link hover:text-primary-hover">
                {labels.buttons.activateAccount}
            </Link>
        </AuthLayout>
    );
};

export default LoginPage;
