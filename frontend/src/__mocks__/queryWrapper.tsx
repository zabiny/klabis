import type {ReactElement, ReactNode} from 'react';
import {useState} from 'react';
import {QueryClientProvider} from '@tanstack/react-query';
import {createTestQueryClient} from './halDialogTest.tsx';

// Render wrapper for components whose own hooks query the API; `rerender` keeps the same client.
export const QueryWrapper = ({children}: {children: ReactNode}): ReactElement => {
    const [client] = useState(createTestQueryClient);
    return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
};
