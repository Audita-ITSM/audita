package io.audita.infrastructure.service;

import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import io.audita.infrastructure.persistence.entity.RoleEntity;
import io.audita.infrastructure.persistence.entity.UserEntity;
import io.audita.infrastructure.persistence.repository.CrApproverRepository;
import io.audita.infrastructure.persistence.repository.CrWatcherRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class MentionWatcherEnrollmentServiceTest {

    @Mock
    CrWatcherRepository crWatcherRepository;
    @Mock
    CrApproverRepository crApproverRepository;

    @InjectMocks
    MentionWatcherEnrollmentService mentionWatcherEnrollmentService;

    @Test
    void addsMentionedUserAsWatcherWhenNotAlreadyParticipant() {
        UUID requestId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID mentionedId = UUID.randomUUID();

        ChangeRequestEntity request = new ChangeRequestEntity();
        ReflectionTestUtils.setField(request, "id", requestId);
        UserEntity mentioned = new UserEntity("mentioned@example.com", "Mentioned User");
        ReflectionTestUtils.setField(mentioned, "id", mentionedId);

        when(crApproverRepository.findByChangeRequestIdAndUserId(requestId, mentionedId)).thenReturn(Optional.empty());
        when(crWatcherRepository.existsByChangeRequestIdAndUserId(requestId, mentionedId)).thenReturn(false);

        int added = mentionWatcherEnrollmentService.ensureMentionedUsersCanViewRequest(
                request,
                authorId,
                Set.of(mentioned));

        assertThat(added).isEqualTo(1);
        verify(crWatcherRepository).save(any());
    }

    @Test
    void skipsAuthorAuditorsAndExistingParticipants() {
        UUID requestId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID approverId = UUID.randomUUID();
        UUID watcherId = UUID.randomUUID();
        UUID auditorId = UUID.randomUUID();

        ChangeRequestEntity request = new ChangeRequestEntity();
        ReflectionTestUtils.setField(request, "id", requestId);

        UserEntity author = new UserEntity("author@example.com", "Author");
        ReflectionTestUtils.setField(author, "id", authorId);

        UserEntity approver = new UserEntity("approver@example.com", "Approver");
        ReflectionTestUtils.setField(approver, "id", approverId);

        UserEntity watcher = new UserEntity("watcher@example.com", "Watcher");
        ReflectionTestUtils.setField(watcher, "id", watcherId);

        UserEntity auditor = new UserEntity("auditor@example.com", "Auditor");
        ReflectionTestUtils.setField(auditor, "id", auditorId);
        auditor.setRoles(Set.of(new RoleEntity("AUDITOR", "Auditor")));

        when(crApproverRepository.findByChangeRequestIdAndUserId(requestId, approverId))
                .thenReturn(Optional.of(mock(io.audita.infrastructure.persistence.entity.CrApproverEntity.class)));
        when(crApproverRepository.findByChangeRequestIdAndUserId(requestId, watcherId)).thenReturn(Optional.empty());
        when(crWatcherRepository.existsByChangeRequestIdAndUserId(requestId, watcherId)).thenReturn(true);

        int added = mentionWatcherEnrollmentService.ensureMentionedUsersCanViewRequest(
                request,
                authorId,
                Set.of(author, approver, watcher, auditor));

        assertThat(added).isZero();
        verify(crWatcherRepository, never()).save(any());
    }
}
