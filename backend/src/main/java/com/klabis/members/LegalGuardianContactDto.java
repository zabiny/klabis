package com.klabis.members;

import com.klabis.common.users.UserId;

public record LegalGuardianContactDto(UserId userId, String firstName, String lastName, String email) {
}
