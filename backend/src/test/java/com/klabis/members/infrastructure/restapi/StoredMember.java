package com.klabis.members.infrastructure.restapi;

import com.klabis.members.application.ManagementPort;
import com.klabis.members.domain.Member;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

final class StoredMember {

    private StoredMember() {
    }

    /**
     * Makes the mocked service apply the change to the given member, as the real one does to the member it loads.
     *
     * @return the commands which would be saved; stays empty when the change throws
     */
    static List<Member.UpdateMember> givenStored(ManagementPort service, Member stored) {
        var saved = new ArrayList<Member.UpdateMember>();
        doAnswer(invocation -> {
            Function<Member, Member.UpdateMember> change = invocation.getArgument(1);
            saved.add(change.apply(stored));
            return stored;
        }).when(service).updateMember(eq(stored.getId()), any());
        return saved;
    }
}
