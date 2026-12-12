package com.klabis.members.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface MemberAgeOutPort {

    /**
     * Re-evaluates completeness of members who turn 18 today (application date) and announces that they are no longer minors.
     */
    void processMembersComingOfAge();
}
