import {createContext} from 'react';

/** Milliseconds the application time runs ahead of the browser clock. */
export const ApplicationTimeOffsetContext = createContext<number>(0);
