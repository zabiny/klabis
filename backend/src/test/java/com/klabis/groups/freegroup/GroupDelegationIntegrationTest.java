package com.klabis.groups.freegroup;

import com.klabis.common.security.KlabisApiAudience;
import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.security.JwtKeysConfiguration;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.common.users.domain.User;
import com.klabis.common.users.domain.UserRepository;
import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.InvitationId;
import com.klabis.members.MemberId;
import com.klabis.members.application.RegistrationPort;
import com.klabis.members.domain.Address;
import com.klabis.members.domain.Nationality;
import com.klabis.members.domain.Country;
import com.klabis.members.domain.BirthNumber;
import com.klabis.members.domain.EmailAddress;
import com.klabis.members.domain.Gender;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.PersonalInformation;
import com.klabis.members.domain.PhoneNumber;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("Group owners edit the profiles of members only through what their group delegates (integration)")
class GroupDelegationIntegrationTest {

    private static final String PHONE = "+420777123456";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RegistrationPort registrationPort;
    @Autowired
    private FreeGroupManagementPort groupPort;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtEncoder jwtEncoder;

    @Value(JwtKeysConfiguration.ISSUER_PROPERTY)
    private String issuer;

    private record Person(Member member, String token) {
        MemberId id() {
            return member.getId();
        }
    }

    private Person owner;
    private Person member;
    private Person otherMember;

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    @BeforeEach
    void registerPeople() {
        owner = registerAdult("Vlastník", 30);
        member = registerAdult("Člen", 31);
        otherMember = registerAdult("Druhý", 32);
    }

    private Person registerAdult(String lastName, int age) {
        LocalDate dateOfBirth = LocalDate.now().minusYears(age);
        String birthNumber = dateOfBirth.format(DateTimeFormatter.ofPattern("yyMMdd")) + "/1234";
        Member registered = registrationPort.registerMember(new RegistrationPort.RegisterNewMember(
                PersonalInformation.of("Jan", lastName + unique(), dateOfBirth, Nationality.of("CZ"), Gender.MALE),
                Address.of("Hlavní 1", "Brno", "60200", Country.of("CZ")),
                EmailAddress.of("jan." + unique() + "@example.com"), PhoneNumber.of("+420777000111"),
                BirthNumber.of(birthNumber), null, null));
        UserId userId = registered.getId().toUserId();
        User user = userRepository.findById(userId).orElseThrow();
        userRepository.save(user.activateWithPassword("{noop}unused"));
        String username = userRepository.findById(userId).orElseThrow().getUsername();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(username)
                .audience(List.of(KlabisApiAudience.API_AUDIENCE))
                .claim("user_id", userId.uuid().toString())
                .claim("member_id", registered.getId().uuid().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        return new Person(registered, token);
    }

    private FreeGroup groupWithMembers(Set<Authority> delegated, Person... members) {
        FreeGroup group = groupPort.createGroup("Přátelé", owner.id(), delegated);
        for (Person person : members) {
            groupPort.inviteMembers(group.getId(), owner.id(), Set.of(person.id()));
            InvitationId invitation = groupPort.getGroup(group.getId()).getPendingInvitations().stream()
                    .filter(inv -> inv.isForMember(person.id()))
                    .findFirst().orElseThrow().getId();
            groupPort.acceptInvitation(group.getId(), invitation, person.id());
        }
        return group;
    }

    private ResultActions getMember(Person viewer, Person target) throws Exception {
        return mockMvc.perform(get("/api/members/{id}", target.id().uuid())
                .header("Authorization", "Bearer " + viewer.token())
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private ResultActions patchPhone(Person editor, Person target) throws Exception {
        String etag = getMember(editor, target).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mockMvc.perform(patch("/api/members/{id}", target.id().uuid())
                .header("Authorization", "Bearer " + editor.token())
                .header(HttpHeaders.IF_MATCH, etag == null ? "\"0\"" : etag)
                .contentType("application/json")
                .content("{\"phone\": \"" + PHONE + "\"}"));
    }

    @Test
    @DisplayName("owner of a group delegating profile editing opens a member's detail with the edit action and saves a change")
    void ownerEditsMember() throws Exception {
        groupWithMembers(Set.of(Authority.MEMBERS_EDIT_PROFILE), member);

        getMember(owner, member)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.birthNumber").exists())
                .andExpect(jsonPath("$._templates.updateMember.method").value("PATCH"))
                .andExpect(jsonPath("$._templates.updateMember.properties[?(@.name=='birthNumber')].readOnly")
                        .value(true))
                .andExpect(jsonPath("$._templates.suspendMember").doesNotExist());

        patchPhone(owner, member).andExpect(status().isNoContent());
        getMember(owner, member).andExpect(jsonPath("$.phone").value(PHONE));
    }

    @Test
    @DisplayName("owner loses the permission as soon as the member leaves the group")
    void ownerLosesPermissionWhenMemberLeaves() throws Exception {
        FreeGroup group = groupWithMembers(Set.of(Authority.MEMBERS_EDIT_PROFILE), member);
        patchPhone(owner, member).andExpect(status().isNoContent());

        groupPort.removeMember(group.getId(), member.id(), member.id(), null);

        patchPhone(owner, member).andExpect(status().isForbidden());
        getMember(owner, member).andExpect(jsonPath("$._templates.updateMember").doesNotExist());
    }

    private ResultActions invite(Person inviter, FreeGroup group, Person invitee) throws Exception {
        return mockMvc.perform(post("/api/groups/{id}/invitations", group.getId().uuid())
                .header("Authorization", "Bearer " + inviter.token())
                .contentType("application/json")
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                .content("{\"memberIds\": [\"" + invitee.id().uuid() + "\"]}"));
    }

    private ResultActions groupDetail(Person viewer, FreeGroup group) throws Exception {
        return mockMvc.perform(get("/api/groups/{id}", group.getId().uuid())
                .header("Authorization", "Bearer " + viewer.token())
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private static final Set<Authority> INVITATIONS = Set.of(Authority.GROUPS_INVITATIONS);

    @Test
    @DisplayName("member of a group delegating inviting invites someone, who then sees the invitation")
    void memberInvitesWhenDelegated() throws Exception {
        FreeGroup group = groupWithMembers(INVITATIONS, member);

        groupDetail(member, group)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.inviteMember.method").value("POST"));
        invite(member, group, otherMember).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/invitations/pending")
                        .header("Authorization", "Bearer " + otherMember.token())
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.pendingInvitationResponseList[0].groupId")
                        .value(group.getId().uuid().toString()));
    }
}
