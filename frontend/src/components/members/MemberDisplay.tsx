import type {ReactElement} from 'react';
import {Link} from 'react-router-dom';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {toRoutePath} from '../../api/apiPath';
import {toHref} from '../../api/hateoas.ts';
import type {HalResourceLinks} from '../../api';
import {formatPersonName, type PersonName, type PersonNameVariant} from './formatPersonName.ts';

interface MemberDisplayProps {
    /** Already known data. When given, nothing is loaded and `link` serves only as the link target. */
    member?: PersonName;
    link?: HalResourceLinks;
    variant?: PersonNameVariant;
    linkToDetail?: boolean;
}

interface MemberTextProps {
    member: PersonName | undefined;
    variant: PersonNameVariant;
    detailLink: HalResourceLinks | undefined;
}

const MemberText = ({member, variant, detailLink}: MemberTextProps): ReactElement => {
    const text = formatPersonName(member, variant);
    return detailLink ? (
        <Link to={toRoutePath(toHref(detailLink))}
              className="text-primary hover:text-primary-light hover:underline"
              onClick={(e) => e.stopPropagation()}
              onKeyDown={(e) => e.stopPropagation()}>
            {text}
        </Link>
    ) : (
        <span className="text-text-primary">{text}</span>
    );
};

const LoadedMemberText = ({variant, detailLink}: Omit<MemberTextProps, 'member'>): ReactElement => {
    const {resourceData, error} = useHalRoute();
    const member = error ? undefined : (resourceData as PersonName | null) ?? undefined;
    // no detail link until the member is loaded: the user may not be allowed to read it
    return <MemberText member={member} variant={variant} detailLink={member && detailLink}/>;
};

export const MemberDisplay = ({member, link, variant = 'fullName', linkToDetail = false}: MemberDisplayProps): ReactElement => {
    const detailLink = linkToDetail ? link : undefined;

    if (!member && link) {
        return (
            <HalRouteProvider routeLink={link}>
                <LoadedMemberText variant={variant} detailLink={detailLink}/>
            </HalRouteProvider>
        );
    }
    return <MemberText member={member} variant={variant} detailLink={detailLink}/>;
};
