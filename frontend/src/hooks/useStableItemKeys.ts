import {useRef} from 'react';

let lastKey = 0;

/**
 * Keys of list rows that have no identity of their own. They follow the rows when `removeKey` is called
 * together with the removal, so a row keeps its local state (unlike with the index as a key).
 */
export const useStableItemKeys = (length: number) => {
    const keysRef = useRef<number[]>([]);
    while (keysRef.current.length < length) {
        keysRef.current.push(++lastKey);
    }

    const removeKey = (index: number) => {
        keysRef.current.splice(index, 1);
    };

    return {keys: keysRef.current, removeKey};
};
