package com.klabis.members;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.users.Authority;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@KlabisModuleTest(extraIncludes = "sync")
@AutoConfigureMockMvc
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Saving a member edit form opened before the member changed")
class OutdatedMemberFormIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private MeterRegistry meterRegistry;

    private Member member;
    private RequestPostProcessor owner;

    @BeforeEach
    void setUp() {
        member = fixture.adult("Upravovany");
        owner = fixture.tokenFor(member, Authority.MEMBERS_READ);
    }

    private ResultActions getDetail(HttpHeaders headers) throws Exception {
        return mockMvc.perform(get("/api/members/{id}", member.getId().uuid()).with(owner)
                .headers(headers)
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private String etagOfDetail() throws Exception {
        return getDetail(new HttpHeaders()).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    private ResultActions patchPhone(String phone, String ifMatch) throws Exception {
        var request = patch("/api/members/{id}", member.getId().uuid()).with(owner)
                .contentType("application/json")
                .content("{\"phone\": \"" + phone + "\"}");
        if (ifMatch != null) {
            request.header(HttpHeaders.IF_MATCH, ifMatch);
        }
        return mockMvc.perform(request);
    }

    private Member stored() {
        return memberRepository.findById(member.getId()).orElseThrow();
    }

    private double outdatedMemberForms() {
        return meterRegistry.get(ConcurrencyConflicts.METRIC_NAME)
                .tag("area", "member").tag("kind", "outdated-form")
                .counter().count();
    }

    @Test
    @DisplayName("the detail carries the version in ETag and is not cached")
    void detailCarriesVersion() throws Exception {
        getDetail(new HttpHeaders())
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + stored().getVersion() + "\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    @DisplayName("a browser on another origin may read the ETag")
    void etagIsExposedToTheFrontendOrigin() throws Exception {
        var origin = new HttpHeaders();
        origin.set(HttpHeaders.ORIGIN, "http://localhost:3000");

        getDetail(origin)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("ETag")));
    }

    @Test
    @DisplayName("conditional headers on reading do not replace the detail by 304 or 412")
    void conditionalReadIsAnsweredWithTheDetail() throws Exception {
        String etag = etagOfDetail();

        var ifNoneMatch = new HttpHeaders();
        ifNoneMatch.set(HttpHeaders.IF_NONE_MATCH, etag);
        getDetail(ifNoneMatch).andExpect(status().isOk()).andExpect(jsonPath("$.firstName").exists());

        var ifMatch = new HttpHeaders();
        ifMatch.set(HttpHeaders.IF_MATCH, "\"999\"");
        getDetail(ifMatch).andExpect(status().isOk()).andExpect(jsonPath("$.firstName").exists());
    }

    @Test
    @DisplayName("the current version is accepted and the next form gets a new one")
    void currentVersionIsAccepted() throws Exception {
        String opened = etagOfDetail();

        patchPhone("+420777000001", opened).andExpect(status().isNoContent());

        assertThat(stored().getPhone().value()).isEqualTo("+420777000001");
        assertThat(etagOfDetail()).isNotEqualTo(opened);
    }

    @Test
    @DisplayName("the current version is accepted when a proxy made it weak")
    void weakVersionIsAccepted() throws Exception {
        patchPhone("+420777000002", "W/" + etagOfDetail()).andExpect(status().isNoContent());

        assertThat(stored().getPhone().value()).isEqualTo("+420777000002");
    }

    @Test
    @DisplayName("an outdated form is refused with 412, changes nothing and is counted once")
    void outdatedFormIsRefused() throws Exception {
        String opened = etagOfDetail();
        patchPhone("+420777000003", opened).andExpect(status().isNoContent());
        Long version = stored().getVersion();
        double counted = outdatedMemberForms();

        patchPhone("+420777000004", opened)
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.type").value("/errors/concurrent-update"));

        assertThat(stored().getPhone().value()).isEqualTo("+420777000003");
        assertThat(stored().getVersion()).isEqualTo(version);
        assertThat(outdatedMemberForms()).isEqualTo(counted + 1);
    }

    @Test
    @DisplayName("an outdated form is refused as outdated even when a value of it is invalid")
    void outdatedFormWinsOverInvalidValue() throws Exception {
        String opened = etagOfDetail();
        patchPhone("+420777000003", opened).andExpect(status().isNoContent());
        double counted = outdatedMemberForms();

        patchPhone("123", opened).andExpect(status().isPreconditionFailed());

        assertThat(outdatedMemberForms()).isEqualTo(counted + 1);
        patchPhone("123", etagOfDetail()).andExpect(status().isBadRequest());
    }

    @ParameterizedTest(name = "If-Match: {0}")
    @ValueSource(strings = {"*", "{version}", "\"999\", {etag}", "\"", "W/"})
    @DisplayName("only one quoted version is understood, anything else is refused as outdated")
    void unsupportedIfMatchIsRefused(String template) throws Exception {
        String ifMatch = template
                .replace("{version}", String.valueOf(stored().getVersion()))
                .replace("{etag}", etagOfDetail());

        patchPhone("+420777000005", ifMatch).andExpect(status().isPreconditionFailed());

        assertThat(stored().getPhone().value()).isEqualTo("+420777111222");
    }

    @Test
    @DisplayName("an edit without If-Match is refused with 428, changes nothing and is no conflict")
    void missingIfMatchIsRefused() throws Exception {
        double counted = outdatedMemberForms();

        patchPhone("+420777000006", null)
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.type").value("/errors/invalid-request"));

        assertThat(stored().getPhone().value()).isEqualTo("+420777111222");
        assertThat(outdatedMemberForms()).isEqualTo(counted);
    }
}
