package com.klabis.members.application.sync;

import com.klabis.members.application.ClubKeyNotSetException;
import com.klabis.members.application.MemberNotFoundException;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

/**
 * The ORIS club member list as seen by the application. The club key never crosses this port: the
 * implementation reads it itself, so callers can neither leak nor log it, and a missing key fails with
 * {@link ClubKeyNotSetException} before ORIS is contacted.
 */
@SecondaryPort
public interface OrisMemberSource {

    /**
     * @throws ClubKeyNotSetException when no club key is held
     */
    List<OrisClubMembership> listMemberships();

    /**
     * @throws ClubKeyNotSetException when no club key is held
     * @throws MemberNotFoundException when ORIS lists no club member with the given id
     */
    MemberProjection read(String externalId);
}
