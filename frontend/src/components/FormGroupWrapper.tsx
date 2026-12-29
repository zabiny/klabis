import React, {type ReactElement} from 'react';

export const FormGroupWrapper: React.FC<{ label: string; children: ReactElement | ReactElement[] }> = ({label, children}) => (
    <div className="flex flex-col gap-3 py-2" data-full-width>
        <label className="block text-base font-semibold text-text">{label}</label>
        <div className="[container-type:inline-size]">
            <div className="grid grid-cols-1 gap-x-5 gap-y-4 [@container(min-width:36rem)]:grid-cols-2">{children}</div>
        </div>
    </div>
);
