package com.klabis.common.concurrency;

public class OutdatedFormException extends RuntimeException {

    public OutdatedFormException() {
        super("The data changed after the edit form was opened");
    }
}
