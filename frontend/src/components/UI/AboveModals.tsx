import {type ReactNode, useLayoutEffect, useState} from 'react'
import {createPortal} from 'react-dom'
import {useTopModalDialog} from './topLayer.ts'

/** Keeps its children above, and usable with, whatever modal dialog is open. */
export const AboveModals = ({children}: {children: ReactNode}) => {
    // One node that is moved around: a portal to a changing target would remount the children.
    const [host] = useState(() => document.createElement('div'))
    const dialog = useTopModalDialog()

    useLayoutEffect(() => {
        (dialog ?? document.body).appendChild(host)
    }, [dialog, host])

    useLayoutEffect(() => () => host.remove(), [host])

    return createPortal(children, host)
}
