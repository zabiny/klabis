import {Inbox} from 'lucide-react'

export const TableEmpty = ({message}: {message: string}) => (
    <div className="flex flex-col items-center gap-3 px-6 py-10 text-center text-sm text-text-muted">
        <span className="grid place-items-center w-14 h-14 rounded-full bg-surface-sunken">
            <Inbox className="w-6 h-6" aria-hidden="true"/>
        </span>
        {message}
    </div>
)
