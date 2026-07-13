package io.audita.infrastructure.service;

import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import io.audita.infrastructure.persistence.entity.CrWatcherEntity;
import io.audita.infrastructure.persistence.entity.UserEntity;
import io.audita.infrastructure.persistence.repository.CrApproverRepository;
import io.audita.infrastructure.persistence.repository.CrWatcherRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class MentionWatcherEnrollmentService {

    private final CrWatcherRepository crWatcherRepository;
    private final CrApproverRepository crApproverRepository;

    public MentionWatcherEnrollmentService(CrWatcherRepository crWatcherRepository,
            CrApproverRepository crApproverRepository) {
        this.crWatcherRepository = crWatcherRepository;
        this.crApproverRepository = crApproverRepository;
    }

    public int ensureMentionedUsersCanViewRequest(ChangeRequestEntity changeRequest,
            UUID authorId,
            Set<UserEntity> mentionedUsers) {
        if (changeRequest == null || changeRequest.getId() == null) {
            return 0;
        }

        Set<UserEntity> safeMentionedUsers = mentionedUsers == null ? Collections.emptySet() : mentionedUsers;
        if (safeMentionedUsers.isEmpty()) {
            return 0;
        }

        int added = 0;
        UUID requestId = changeRequest.getId();
        for (UserEntity mentionedUser : safeMentionedUsers) {
            if (mentionedUser == null || mentionedUser.getId() == null) {
                continue;
            }

            UUID mentionedUserId = mentionedUser.getId();
            if (authorId != null && authorId.equals(mentionedUserId)) {
                continue;
            }
            if (isAuditor(mentionedUser)) {
                continue;
            }
            if (crApproverRepository.findByChangeRequestIdAndUserId(requestId, mentionedUserId).isPresent()) {
                continue;
            }
            if (crWatcherRepository.existsByChangeRequestIdAndUserId(requestId, mentionedUserId)) {
                continue;
            }

            crWatcherRepository.save(new CrWatcherEntity(changeRequest, mentionedUser));
            added++;
        }

        return added;
    }

    private boolean isAuditor(UserEntity user) {
        return user.getRoles().stream()
                .anyMatch(role -> "AUDITOR".equalsIgnoreCase(role.getName()));
    }
}
