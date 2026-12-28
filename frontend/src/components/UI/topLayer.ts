import {useSyncExternalStore} from 'react'

// Open modal dialogs, bottom to top. A modal dialog sits in the browser's top layer and makes everything
// outside it inert, so what must stay visible and clickable above it has to live inside it.
let dialogs: HTMLDialogElement[] = []
const listeners = new Set<() => void>()

const setDialogs = (next: HTMLDialogElement[]) => {
    dialogs = next
    listeners.forEach(listener => listener())
}

const subscribe = (listener: () => void) => {
    listeners.add(listener)
    return () => {
        listeners.delete(listener)
    }
}

/** Announces an opened modal dialog; the returned function withdraws it. */
export const registerModalDialog = (dialog: HTMLDialogElement): () => void => {
    setDialogs([...dialogs, dialog])
    return () => setDialogs(dialogs.filter(other => other !== dialog))
}

export const useTopModalDialog = (): HTMLDialogElement | null =>
    useSyncExternalStore(subscribe, () => dialogs.at(-1) ?? null)
