import {useRootResource} from './useRootNavigation';

export function useIsAdmin() {
    const {data: isAdmin = false, isLoading} = useRootResource(root => !!root._links?.admin);

    return {
        isAdmin,
        isLoading,
    };
}
