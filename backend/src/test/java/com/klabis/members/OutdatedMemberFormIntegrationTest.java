package com.klabis.members;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.users.Authority;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
        return mockMvc.perform(patch("/api/members/{id}", member.getId().uuid()).with(owner)
                .header(HttpHeaders.IF_MATCH, ifMatch)
                .contentType("application/json")
                .content("{\"phone\": \"" + phone + "\"}"));
    }

    private Member stored() {
        return memberRepository.findById(member.getId()).orElseThrow();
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
    @DisplayName("the current version is accepted and the next form gets a new one")
    void currentVersionIsAccepted() throws Exception {
        String opened = etagOfDetail();

        patchPhone("+420777000001", opened).andExpect(status().isNoContent());

        assertThat(stored().getPhone().value()).isEqualTo("+420777000001");
        assertThat(etagOfDetail()).isNotEqualTo(opened);
    }
}
