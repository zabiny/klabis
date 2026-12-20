package com.klabis.members.application;

import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Collection;
import java.util.List;

@PrimaryPort
public interface UserContacts {

    /**
     * Contacts of members of any age and of non-member legal guardians; unknown users are omitted from the result.
     */
    List<UserContact> resolve(Collection<UserId> userIds);
}
