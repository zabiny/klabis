import type {ReactElement, ReactNode} from 'react';
import {BackLink} from '../navigation/BackLink.tsx';
import {PageHeader} from '../UI';

interface GroupDetailHeaderProps {
    parent: {path: string; title: string};
    actions: ReactNode;
    title: ReactNode;
    /** Whatever describes the group, below its name. */
    meta?: ReactNode;
}

export const GroupDetailHeader = ({parent, actions, title, meta}: GroupDetailHeaderProps): ReactElement => (
    <PageHeader breadcrumbs={<BackLink parent={parent}/>} title={title} meta={meta} actions={actions}/>
);
