import {type ReactElement} from "react";
import {useHalPageData} from "../../hooks/useHalPageData.ts";
import {MemberDisplay} from "../../components/members/MemberDisplay.tsx";

export const AccountOwnerHeader = (): ReactElement | null => {
    const {resourceData} = useHalPageData();
    const accountOwnerLink = resourceData?._links?.accountOwner;

    if (!accountOwnerLink) {
        return null;
    }

    return (
        <div data-testid="account-owner-header">
            <MemberDisplay link={accountOwnerLink} variant="fullNameWithRegNumber" />
        </div>
    );
};
