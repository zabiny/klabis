package com.klabis.notifications.application;

import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationService implements NotificationPort {

    private final NotificationRepository notificationRepository;
    private final Members members;
    private final LegalGuardians legalGuardians;

    NotificationService(NotificationRepository notificationRepository, Members members,
                        LegalGuardians legalGuardians) {
        this.notificationRepository = notificationRepository;
        this.members = members;
        this.legalGuardians = legalGuardians;
    }

    @Transactional
    @Override
    public void notify(Notification notification) {
        notificationRepository.save(notification);
        MemberId addressee = MemberId.fromUserId(notification.addressee());
        if (members.isMinor(addressee)) {
            legalGuardians.guardiansOf(addressee).stream()
                    .map(LegalGuardianContactDto::userId)
                    .map(notification::copyFor)
                    .forEach(notificationRepository::save);
        }
    }
}
