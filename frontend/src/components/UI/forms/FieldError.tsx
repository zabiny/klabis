import {CircleAlert} from 'lucide-react'

export const FieldError = ({children}: {children: string}) => (
    <p className="m-0 mt-1.5 flex items-start gap-1.5 text-[13px] leading-[18px] text-danger animate-fade-in">
        <CircleAlert className="mt-px h-[15px] w-[15px] flex-shrink-0" aria-hidden="true"/>
        {children}
    </p>
)
