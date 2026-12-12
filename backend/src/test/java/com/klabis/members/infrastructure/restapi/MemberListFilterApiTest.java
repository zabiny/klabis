package com.klabis.members.infrastructure.restapi;

import com.jayway.jsonpath.JsonPath;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import com.klabis.members.MembersWebMvcTest;
import com.klabis.members.application.MemberListQuery;
import com.klabis.members.domain.MemberFilter;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.MediaTypes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("GET /api/members — filter params")
@MembersWebMvcTest
class MemberListFilterApiTest extends MemberApiTestBase {

    private MemberListQuery queryOf(String queryString) throws Exception {
        when(memberViewPort.listMembers(any(MemberListQuery.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/members" + queryString).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        ArgumentCaptor<MemberListQuery> query = ArgumentCaptor.forClass(MemberListQuery.class);
        verify(memberViewPort).listMembers(query.capture(), any(Pageable.class));
        return query.getValue();
    }

    static Stream<Arguments> fulltextQueries() {
        return Stream.of(arguments("?q=novak", "novak"), arguments("", null));
    }

    @ParameterizedTest(name = "{0} is passed as text={1} in the query")
    @MethodSource("fulltextQueries")
    @WithKlabisMockUser(username = MEMBER_USERNAME, authorities = {Authority.MEMBERS_READ})
    void shouldPassQParamAsText(String queryString, String expected) throws Exception {
        assertThat(queryOf(queryString).text()).isEqualTo(expected);
    }

    static Stream<Arguments> statuses() {
        return Stream.of(
                arguments("", null),
                arguments("?status=ACTIVE", MemberFilter.StatusFilter.ACTIVE),
                arguments("?status=inactive", MemberFilter.StatusFilter.INACTIVE),
                arguments("?status=ALL", MemberFilter.StatusFilter.ALL));
    }

    @ParameterizedTest(name = "{0} is passed as status={1} in the query")
    @MethodSource("statuses")
    @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE})
    void requestedStatusReachesService(String queryString, MemberFilter.StatusFilter expected) throws Exception {
        assertThat(queryOf(queryString).status()).isEqualTo(expected);
    }

    static Stream<Arguments> selfLinkQueries() {
        return Stream.of(
                arguments(Named.of("status and q", "status=ACTIVE&q=novak"), List.of("status=ACTIVE", "q=novak")),
                arguments(Named.of("only status", "status=ACTIVE"), List.of("status=ACTIVE")),
                arguments(Named.of("only q", "q=novak"), List.of("q=novak")),
                arguments(Named.of("incomplete", "incomplete=true"), List.of("incomplete=true")));
    }

    @ParameterizedTest(name = "self link keeps applied filter params as a concrete URL: {0}")
    @MethodSource("selfLinkQueries")
    @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE})
    void selfLinkIsConcreteUrlWithAppliedFilterParams(String query, List<String> expectedParams) throws Exception {
        when(memberViewPort.listMembers(any(MemberListQuery.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var response = mockMvc.perform(get("/api/members?" + query).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String selfHref = JsonPath.read(response, "$._links.self.href");
        assertThat(selfHref).contains(expectedParams).doesNotContain("{", "}", "%7B", "%7D");
    }

    @Test
    @DisplayName("3.3 — unrecognized status value returns 400")
    @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE})
    void shouldReturn400ForUnrecognizedStatusValue() throws Exception {
        mockMvc.perform(get("/api/members")
                .param("status", "INVALID_VALUE")
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isBadRequest());
    }

    static Stream<Arguments> incompleteParams() {
        return Stream.of(arguments("?incomplete=true", true), arguments("?incomplete=false", false),
                arguments("", false));
    }

    @ParameterizedTest(name = "{0} is passed as incomplete={1} in the query")
    @MethodSource("incompleteParams")
    @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE})
    void incompleteReachesService(String queryString, boolean expected) throws Exception {
        assertThat(queryOf(queryString).incomplete()).isEqualTo(expected);
    }

    @Test
    @DisplayName("effective contact is requested only from callers who may read the column")
    @WithKlabisMockUser(username = MEMBER_USERNAME, authorities = {Authority.MEMBERS_READ})
    void contactNotRequestedForRegularCaller() throws Exception {
        assertThat(queryOf("").includeContact()).isFalse();
    }

    @Test
    @DisplayName("effective contact is requested for callers who may read the column")
    @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE})
    void contactRequestedForManager() throws Exception {
        assertThat(queryOf("").includeContact()).isTrue();
    }
}
