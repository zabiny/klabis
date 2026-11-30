package com.klabis.members;

import java.util.UUID;

public record LegalGuardianContactDto(UUID userId, String firstName, String lastName, String email) {
}
