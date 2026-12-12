package com.klabis.members.application;

/**
 * @param externalId ORIS id of the club member
 * @param valid      the member's ORIS club membership is in force
 */
public record OrisClubMembership(String externalId, boolean valid) {
}
