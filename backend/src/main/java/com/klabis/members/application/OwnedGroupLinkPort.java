package com.klabis.members.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.net.URI;
import java.util.UUID;

/**
 * Secondary port owned by the members module. Resolves the URI of a group of one type, used by the
 * suspension-blocked problem response. Implemented by each group type next to its REST API
 * (dependency direction: groups → members).
 */
@SecondaryPort
public interface OwnedGroupLinkPort {

    /** Matches {@link com.klabis.members.OwnedGroup#groupType()}. */
    String groupType();

    URI groupLink(UUID groupId);
}
