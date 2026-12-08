package com.klabis.common.tagging.application;

import com.klabis.common.tagging.TagId;
import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Set;

@SecondaryPort
public interface TagFollowerSource {

    Set<TagId> tagsFollowedBy(UserId user);
}
