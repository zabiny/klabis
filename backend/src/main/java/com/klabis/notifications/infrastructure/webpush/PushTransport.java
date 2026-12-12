package com.klabis.notifications.infrastructure.webpush;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.io.IOException;
import java.net.http.HttpRequest;

@SecondaryPort
interface PushTransport {

    int post(HttpRequest request) throws IOException, InterruptedException;
}
