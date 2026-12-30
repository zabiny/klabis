import {useToast} from '../contexts/toastContext';
import {useAuthorizedMutation, useAuthorizedQuery} from './useAuthorizedFetch';
import {ApiError} from '../api/apiError';
import {toHref} from '../api/hateoas';
import {halResource} from '../api/halResource';
import type {GetUserPermissionsResource} from '../api';
import {describeError, labels} from '../localization';

export interface UsePermissionsEditorResult {
    permissions: string[] | undefined;
    assignableAuthorities: string[];
    isLoading: boolean;
    loadError: Error | null | undefined;
    onSave: (authorities: string[]) => void;
    isSaving: boolean;
    error: Error | null | undefined;
}

function extractAssignableAuthorities(resource: GetUserPermissionsResource | undefined): string[] {
    const authoritiesProperty = halResource(resource).template('updatePermissions')?.template.properties
        ?.find(property => property.name === 'authorities');
    return authoritiesProperty?.options?.inline?.map(String) ?? [];
}

export interface UsePermissionsEditorOptions {
    /** Skipped when the editor was closed before the save finished. */
    onSaved?: () => void;
}

const PERMISSION_ERROR_TYPES = new Set<string>([
    '/errors/cannot-remove-last-permission-manager',
    '/errors/admin-lockout',
    '/errors/invalid-authority',
]);

export function resolvePermissionErrorMessage(error: Error): string {
    if (error instanceof ApiError && error.type !== undefined && PERMISSION_ERROR_TYPES.has(error.type)) {
        return describeError(error);
    }
    return labels.errors.savePermissionsFailed;
}

export function usePermissionsEditor(
    permissionsUrl: string,
    options?: UsePermissionsEditorOptions,
): UsePermissionsEditorResult {
    const {addToast} = useToast();

    const {data, isLoading, error: loadError} = useAuthorizedQuery<GetUserPermissionsResource>(permissionsUrl, {
        staleTime: 60_000,
    });

    const putUrl = (data?._links?.self && toHref(data._links.self)) ?? permissionsUrl;

    const {mutate, isPending, error: mutationError} = useAuthorizedMutation({
        method: 'PUT',
        onResponse: () => addToast(labels.ui.permissionsSaved, 'success'),
    });

    const onSave = (authorities: string[]) => {
        // Saving before the permissions are loaded would replace them with a selection made from nothing.
        if (!data || isPending) return;
        mutate({url: putUrl, data: {authorities}}, {onSuccess: () => options?.onSaved?.()});
    };

    return {
        permissions: data && (data.authorities ?? []),
        assignableAuthorities: extractAssignableAuthorities(data),
        isLoading,
        loadError,
        onSave,
        isSaving: isPending,
        error: mutationError,
    };
}
