package com.klabis.finance.application;

import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

/**
 * The finance accounts the acting user may view. The viewer is the acting (authenticated) user: the
 * {@code FINANCE:VIEW} grants and the "own account" check read the SecurityContext.
 */
@PrimaryPort
public interface ViewableAccountsPort {

    record ViewableAccount(MemberId memberId, String ownerName) {
    }

    /**
     * Accounts the viewer may view: their own first so that it is the default landing account, the rest
     * alphabetically by owner's last and first name.
     */
    List<ViewableAccount> viewableAccounts();

    /**
     * The account switcher shown while {@code displayed} is open: empty when the viewer may view fewer than two
     * accounts (a single account needs no switcher) or not the displayed one (a manager browsing a stranger's
     * account must not see their own family's), otherwise {@link #viewableAccounts()}.
     */
    List<ViewableAccount> switcherFor(MemberId displayed);
}
