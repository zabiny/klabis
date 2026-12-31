package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationDeviceTestDataBuilder;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationDeliveryPort;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationSettingsPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import com.klabis.notifications.domain.PushEndpoint;
import com.klabis.notifications.domain.PushKeys;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("NotificationController API tests")
@NotificationsWebMvcTest
class NotificationControllerTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationDevicesPort devicesPort;

    @Autowired
    private NotificationDeliveryPort deliveryPort;

    @Autowired
    private NotificationSettingsPort settingsPort;

    @BeforeEach
    void stubSettings() {
        when(settingsPort.settingsOf(any())).thenReturn(NotificationSettingsViews.of(List.of()));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET /api/notifications returns VAPID key, own devices and self link")
    void returnsOwnDevices() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        var device = NotificationDeviceTestDataBuilder.aDevice()
                .withOwner(currentUser)
                .withEndpoint("https://push.example.org/send/own")
                .withDescription("Chrome · Android")
                .build();
        when(settingsPort.settingsOf(currentUser)).thenReturn(NotificationSettingsViews.of(List.of(device)));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vapidPublicKey").value("BTestPublicKey"))
                .andExpect(jsonPath("$.devices", hasSize(1)))
                .andExpect(jsonPath("$.devices[0].id").value(device.getId().value().toString()))
                .andExpect(jsonPath("$.devices[0].description").value("Chrome · Android"))
                .andExpect(jsonPath("$.devices[0].endpoint").value("https://push.example.org/send/own"))
                .andExpect(jsonPath("$.devices[0].enabledAt").exists())
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications")));

        verify(settingsPort).settingsOf(eq(currentUser));
    }

    static Stream<Arguments> endpoints() {
        return Stream.of(
                Arguments.of("GET settings", get("/api/notifications")),
                Arguments.of("POST device", post("/api/notifications/devices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://push.example.org/1", "pk", "au"))),
                Arguments.of("POST test notification", post("/api/notifications/test")),
                Arguments.of("DELETE device", delete("/api/notifications/devices/" + UUID.randomUUID())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endpoints")
    @DisplayName("is not available to anonymous callers")
    void requiresAuthentication(String ignored, MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(settingsPort, devicesPort, deliveryPort);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET /api/notifications offers the registerNotificationDevice template")
    void offersRegisterTemplate() throws Exception {
        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates", hasKey("registerNotificationDevice")))
                .andExpect(jsonPath("$._templates.registerNotificationDevice.method").value("POST"))
                .andExpect(jsonPath("$._templates.registerNotificationDevice.target", endsWith("/api/notifications/devices")));
    }

    private static final String CHROME_UA = "Mozilla/5.0 (Linux; Android 14) Chrome/120.0.0.0 Mobile Safari/537.36";

    private static String body(String endpoint, String p256dh, String auth) {
        return """
                {"endpoint": %s, "p256dh": %s, "auth": %s}
                """.formatted(quote(endpoint), quote(p256dh), quote(auth));
    }

    private static String quote(String v) {
        return v == null ? "null" : "\"" + v + "\"";
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST /api/notifications/devices registers the device and returns 201 with Location")
    void registersDevice() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        var device = NotificationDeviceTestDataBuilder.aDevice().withOwner(currentUser).build();
        when(devicesPort.registerDevice(any())).thenReturn(device);

        mockMvc.perform(post("/api/notifications/devices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .header("User-Agent", CHROME_UA)
                        .content(body("https://push.example.org/send/1", "pk", "au")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/notifications/devices/" + device.getId().value())));

        verify(devicesPort).registerDevice(new NotificationDevicesPort.RegisterDeviceCommand(
                currentUser, new PushEndpoint("https://push.example.org/send/1"), new PushKeys("pk", "au"), CHROME_UA));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://push.example.org/send/1",
            "not a uri",
    })
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST /api/notifications/devices rejects non-https endpoint")
    void rejectsNonHttps(String endpoint) throws Exception {
        mockMvc.perform(post("/api/notifications/devices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body(endpoint, "pk", "au")))
                .andExpect(status().isBadRequest());

        verify(devicesPort, never()).registerDevice(any());
    }

    static Stream<Arguments> invalidDevices() {
        String endpoint = "https://push.example.org/1";
        return Stream.of(
                Arguments.of("endpoint too long", body("https://push.example.org/" + "a".repeat(1000), "pk", "au"), "endpoint"),
                Arguments.of("p256dh too long", body(endpoint, "p".repeat(201), "au"), "p256dh"),
                Arguments.of("auth too long", body(endpoint, "pk", "a".repeat(101)), "auth"),
                Arguments.of("endpoint missing", body(null, "pk", "au"), "endpoint"),
                Arguments.of("p256dh missing", body(endpoint, null, "au"), "p256dh"),
                Arguments.of("auth missing", body(endpoint, "pk", null), "auth"),
                Arguments.of("empty object", "{}", "endpoint"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidDevices")
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST /api/notifications/devices rejects an invalid value and names the field")
    void rejectsInvalidDevice(String ignored, String payload, String field) throws Exception {
        mockMvc.perform(post("/api/notifications/devices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors." + field).exists());

        verify(devicesPort, never()).registerDevice(any());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET /api/notifications offers sendTestNotification only when the user has a device")
    void offersTestTemplateOnlyWithDevice() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        when(settingsPort.settingsOf(currentUser)).thenReturn(NotificationSettingsViews.of(List.of(
                NotificationDeviceTestDataBuilder.aDevice().withOwner(currentUser).build())));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates", hasKey("sendTestNotification")))
                .andExpect(jsonPath("$._templates.sendTestNotification.method").value("POST"))
                .andExpect(jsonPath("$._templates.sendTestNotification.target", endsWith("/api/notifications/test")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET /api/notifications hides sendTestNotification when the user has no device")
    void hidesTestTemplateWithoutDevice() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        when(settingsPort.settingsOf(currentUser)).thenReturn(NotificationSettingsViews.of(List.of()));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates", not(hasKey("sendTestNotification"))));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST /api/notifications/test sends the test notification to the current user")
    void sendsTestNotification() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));

        mockMvc.perform(post("/api/notifications/test").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNoContent());

        verify(deliveryPort).sendTestPush(eq(currentUser));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("DELETE /api/notifications/devices/{id} removes the own device and answers 204")
    void removesDevice() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        var id = UUID.randomUUID();

        mockMvc.perform(delete("/api/notifications/devices/" + id).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNoContent());

        verify(devicesPort).removeDevice(currentUser,
                new com.klabis.notifications.domain.NotificationDeviceId(id));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("DELETE /api/notifications/devices/{id} answers 404 for a foreign or unknown device")
    void removeForeignDeviceIsNotFound() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        var id = new com.klabis.notifications.domain.NotificationDeviceId(UUID.randomUUID());
        org.mockito.Mockito.doThrow(new com.klabis.notifications.application.NotificationDeviceNotFoundException(id))
                .when(devicesPort).removeDevice(currentUser, id);

        mockMvc.perform(delete("/api/notifications/devices/" + id.value()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/errors/notification-device-not-found"));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET /api/notifications gives each device a self link and the removeNotificationDevice template")
    void deviceItemsCarryLinkAndTemplate() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        var device = NotificationDeviceTestDataBuilder.aDevice().withOwner(currentUser).build();
        when(settingsPort.settingsOf(currentUser)).thenReturn(NotificationSettingsViews.of(List.of(device)));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devices[0]._links.self.href",
                        endsWith("/api/notifications/devices/" + device.getId().value())))
                .andExpect(jsonPath("$.devices[0]._templates", hasKey("removeNotificationDevice")))
                .andExpect(jsonPath("$.devices[0]._templates.removeNotificationDevice.method").value("DELETE"))
                .andExpect(jsonPath("$.devices[0]._templates.removeNotificationDevice.target").doesNotExist());
    }
}
