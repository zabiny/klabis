package com.klabis.members.infrastructure.restapi;

import com.jayway.jsonpath.JsonPath;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.MembersWebMvcTest;
import com.klabis.members.MemberViewStubs;
import com.klabis.members.application.MemberViewAccess;
import com.klabis.members.application.MemberViewPort;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Detail visibility, edit action and birth number audit per viewer (API)")
@MembersWebMvcTest
class BirthNumberAuditMatchesSerializationApiTest {

    private static final String VIEWER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String MEMBER_ID = "22222222-2222-2222-2222-222222222222";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberViewPort memberViewPort;

    private static final LocalDate ADULT = LocalDate.of(1990, 1, 1);

    private static LocalDate minor() {
        return LocalDate.now().minusYears(10);
    }

    private static RequestPostProcessor viewer(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("ZBM0102", UUID.fromString(VIEWER_ID))
                        .withMemberId(UUID.fromString(VIEWER_ID))
                        .withAuthorities(overAll.toArray(Authority[]::new)),
                TestSnapshots.of(overAll, overTargets)));
    }

    private static RequestPostProcessor viewerWithTargetGrant(UUID target) {
        return viewer(Set.of(Authority.MEMBERS_READ),
                Map.of(Authority.MEMBERS_EDIT_PROFILE, Set.of(TargetRef.member(target))));
    }

    private static RequestPostProcessor viewerWithSelfGrants(boolean minor) {
        UUID self = UUID.fromString(MEMBER_ID);
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("ZBM0102", self).withMemberId(self).withAuthorities(Authority.MEMBERS_READ),
                TestSnapshots.of(Set.of(Authority.MEMBERS_READ), TestSnapshots.selfGrants(self, true, minor))));
    }

    static Stream<Arguments> viewers() {
        UUID member = UUID.fromString(MEMBER_ID);
        return Stream.of(
                argumentSet("administrator",
                        viewer(Set.of(Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE), Map.of()),
                        ADULT, true, new MemberViewAccess(true, true), true),
                argumentSet("holder of the delegated permission over the member",
                        viewerWithTargetGrant(member),
                        ADULT, true, new MemberViewAccess(true, true), true),
                argumentSet("holder of the delegated permission over a suspended minor",
                        viewerWithTargetGrant(member),
                        minor(), false, new MemberViewAccess(true, true), true),
                argumentSet("holder of the permission over somebody else",
                        viewerWithTargetGrant(UUID.fromString(VIEWER_ID)),
                        ADULT, true, new MemberViewAccess(false, false), false),
                argumentSet("the member themself",
                        viewerWithSelfGrants(false),
                        ADULT, true, new MemberViewAccess(true, true), true),
                argumentSet("the minor themself",
                        viewerWithSelfGrants(true),
                        minor(), true, new MemberViewAccess(false, true), false),
                argumentSet("another club member",
                        viewer(Set.of(Authority.MEMBERS_READ), Map.of()),
                        ADULT, true, new MemberViewAccess(false, false), false));
    }

    @ParameterizedTest
    @MethodSource("viewers")
    @DisplayName("detail visibility, edit action and birth number audit per viewer")
    void viewerSeesDetailAccordingToRelationship(RequestPostProcessor viewer, LocalDate dateOfBirth,
                                                 boolean memberActive, MemberViewAccess expectedAccess,
                                                 boolean expectedCanEdit) throws Exception {
        MemberId memberId = new MemberId(UUID.fromString(MEMBER_ID));
        Member member = MemberTestDataBuilder.aMemberWithId(memberId.uuid())
                .withDateOfBirth(dateOfBirth)
                .withNationality("CZ")
                .withBirthNumber("900101/1234")
                .withActive(memberActive)
                .build();
        when(memberViewPort.getMemberDetail(eq(memberId), any(UserId.class), any(MemberViewAccess.class)))
                .thenReturn(MemberViewStubs.detailOf(member));

        String body = mockMvc.perform(get("/api/members/{id}", MEMBER_ID)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .with(viewer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        ArgumentCaptor<MemberViewAccess> access = ArgumentCaptor.forClass(MemberViewAccess.class);
        verify(memberViewPort).getMemberDetail(eq(memberId), any(UserId.class), access.capture());
        Map<?, ?> json = JsonPath.read(body, "$");
        boolean serialized = json.containsKey("birthNumber");
        assertThat(access.getValue()).isEqualTo(expectedAccess);
        assertThat(serialized)
                .as("audit decision vs birthNumber serialized")
                .isEqualTo(access.getValue().birthNumberVisible());
        boolean canEdit = json.get("_templates") instanceof Map<?, ?> templates && templates.containsKey("updateMember");
        assertThat(canEdit).as("edit action offered").isEqualTo(expectedCanEdit);
    }
}
