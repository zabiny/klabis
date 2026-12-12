package com.klabis.finance.application;

import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface AccountOpeningPort {

    /**
     * Opens the finance account of a newly registered member, with a zero balance.
     */
    void openAccountFor(MemberId memberId);
}
