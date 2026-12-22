package com.klabis.common.domain;

public class InvalidMoneyTextException extends IllegalArgumentException {

    InvalidMoneyTextException(String text) {
        super("Not an amount of money: \"" + text + "\"");
    }
}
