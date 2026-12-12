package com.klabis.members.application;

/**
 * Runs an ORIS member discovery pass. The only implementation is profile-gated to {@code oris}
 * ({@code @OrisIntegrationComponent}), so callers hold it as {@code Optional}.
 */
@org.jmolecules.architecture.hexagonal.PrimaryPort
public interface MemberDiscoveryPort {

    /**
     * Enrols for synchronisation every valid ORIS club member Klabis has never paired yet.
     */
    void discoverNewMembers();
}
