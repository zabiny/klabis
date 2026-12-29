import {House} from 'lucide-react';
import {Button} from '../components/UI';
import {StatusScreen} from '../components/UI/StatusScreen';
import {Link as RouterLink} from 'react-router-dom';

const ForbiddenPage = () => {
    return (
        <StatusScreen>
            <h1 className="text-5xl font-bold text-text lg:text-5xl">
                403
            </h1>
            <h2 className="text-xl font-semibold text-text lg:text-xl">
                Přístup odepřen
            </h2>
            <p className="text-sm">
                Pro zobrazení této stránky nemáte potřebná oprávnění.
            </p>
            <RouterLink to="/">
                <Button startIcon={<House className="h-4 w-4" aria-hidden="true"/>}>
                    Zpět na úvodní stránku
                </Button>
            </RouterLink>
        </StatusScreen>
    );
};

export default ForbiddenPage;
