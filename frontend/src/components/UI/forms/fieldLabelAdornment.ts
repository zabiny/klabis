import {createContext, type ReactNode} from 'react';

/**
 * Shown directly after a field's label. It is rendered beside the <label>, not inside it, so it stays
 * out of the input's accessible name.
 */
export const FieldLabelAdornmentContext = createContext<ReactNode>(null);
