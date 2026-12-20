package com.klabis.members.application;

import com.klabis.common.users.UserId;

/**
 * Name and contact details of a user, wherever the user's data live: a member's own details or the profile of a
 * non-member legal guardian. A member may have no e-mail or phone.
 */
public record UserContact(UserId userId, String firstName, String lastName, String email, String phone) {
}
