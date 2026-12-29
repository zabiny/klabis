import {House} from 'lucide-react';
import {Button} from '../components/UI';
import {StatusScreen} from '../components/UI/StatusScreen';
import {Link as RouterLink} from 'react-router-dom';

const NotFoundPage = () => {
    return (
        <StatusScreen>
            <h1 className="text-5xl font-bold text-text lg:text-5xl">
                404
            </h1>
            <h2 className="text-xl font-semibold text-text lg:text-xl">
                Stránka nenalezena
            </h2>
            <p className="text-sm">
                Omlouváme se, ale stránka, kterou hledáte, neexistuje nebo byla přesunuta.
            </p>
            <RouterLink to="/">
                <Button startIcon={<House className="h-4 w-4" aria-hidden="true"/>}>
                    Zpět na úvodní stránku
                </Button>
            </RouterLink>
        </StatusScreen>
    );
};

export default NotFoundPage;
