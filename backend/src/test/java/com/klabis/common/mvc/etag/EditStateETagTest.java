package com.klabis.common.mvc.etag;

import com.klabis.common.CommonInfrastructureWebMvcSetup;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.mvc.MvcComponent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EditStateETagTest.TaggedController.class)
@DisplayName("ETag of the data of an edit form")
@CommonInfrastructureWebMvcSetup
class EditStateETagTest {

    @Autowired
    private MockMvc mockMvc;

    record Response(String value) {}

    @MvcComponent
    @RestController
    static class TaggedController {

        private final EditStateETag editStateETag;

        TaggedController(EditStateETag editStateETag) {
            this.editStateETag = editStateETag;
        }

        @GetMapping("/api/etag-test/tagged")
        ResponseEntity<Response> tagged() {
            editStateETag.send(EntityTag.of(3));
            return ResponseEntity.ok(new Response("tagged"));
        }

        @GetMapping("/api/etag-test/untagged")
        ResponseEntity<Response> untagged() {
            return ResponseEntity.ok(new Response("untagged"));
        }
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("is sent with the response of the request which set it")
    void tagIsSent() throws Exception {
        mockMvc.perform(get("/api/etag-test/tagged"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"3\""));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"If-None-Match | '\"3\"'", "If-Match | '\"999\"'"})
    @WithKlabisMockUser
    @DisplayName("does not make a conditional header on reading replace the response by 304 or 412")
    void conditionalReadIsAnsweredWithTheBody(String header, String value) throws Exception {
        mockMvc.perform(get("/api/etag-test/tagged").header(header, value))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("tagged"));
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("is not sent when none was set, also right after a request which set one")
    void tagIsNotKeptForTheNextRequest() throws Exception {
        mockMvc.perform(get("/api/etag-test/tagged"))
                .andExpect(header().exists(HttpHeaders.ETAG));

        mockMvc.perform(get("/api/etag-test/untagged"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));
    }
}
