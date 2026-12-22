package com.klabis.events.domain;

import com.klabis.common.exceptions.InvalidDataException;
import com.klabis.common.exceptions.UserFacingError;

/**
 * The chosen ranking short name matches no ORIS level, or the ORIS levels cannot be read — the two are not told
 * apart, because the user can do the same about both.
 */
public class RankingNotVerifiedException extends InvalidDataException implements UserFacingError {

    public RankingNotVerifiedException(String shortName) {
        super("Ranking '%s' cannot be verified against the ORIS levels".formatted(shortName));
    }

    @Override
    public String field() {
        return "ranking";
    }
}
