package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.common.groups.infrastructure.restapi.DelegatedAuthority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DelegatedAuthorities wire mapping")
class DelegatedAuthoritiesTest {

    @Test
    @DisplayName("the API enum offers exactly the authorities a founder may delegate")
    void apiEnumMatchesDelegatableAuthorities() {
        Set<String> wireValues = Arrays.stream(DelegatedAuthority.values())
                .map(DelegatedAuthority::getValue)
                .collect(Collectors.toSet());
        Set<String> domainValues = FreeGroup.delegatableAuthorities().stream()
                .map(Authority::getValue)
                .collect(Collectors.toSet());

        assertThat(wireValues).isEqualTo(domainValues);
    }
}
