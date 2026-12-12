package com.klabis.common.users.application;

import com.klabis.common.users.domain.GeneratedTokenResult;
import com.klabis.common.users.domain.PasswordSetupToken;
import com.klabis.common.users.domain.User;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface PasswordSetupService {

    record SetupPasswordCommand(String token, String password, String passwordConfirmation) {
    }

    GeneratedTokenResult generateToken(User user);

    void sendPasswordSetupEmail(String firstName, String email, String plainToken);

    void sendPasswordSetupEmailWithUsername(String username, String email, String plainToken);

    PasswordSetupToken validateToken(String plainToken);

    User completePasswordSetup(SetupPasswordCommand command, String ipAddress);

    void requestNewToken(String registrationNumber, String email);

    /**
     * Removes expired password setup tokens.
     *
     * @return the number of deleted tokens, 0 when the cleanup failed
     */
    int cleanupExpiredTokens();
}
