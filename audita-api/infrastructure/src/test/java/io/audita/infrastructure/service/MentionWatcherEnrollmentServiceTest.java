package io.audita.infrastructure.service;

import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import io.audita.infrastructure.persistence.entity.RoleEntity;
import io.audita.infrastructure.persistence.entity.UserEntity;
import io.audita.infrastructure.persistence.repository.CrApproverRepository;
import io.audita.infrastructure.persistence.repository.CrWatcherRepository;
import io.audita.infrastructure.persistence.repository.UserRepository;
import org.junit.jupiter.api.Nested;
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
import static org.mockito.ArgumentMatchers.eq;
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

    @Nested
    class MentionNotifierDataIdResolution {

        @Mock
        UserRepository userRepository;
        @Mock
        NotificationService notificationService;
        @Mock
        EmailService emailService;

        @InjectMocks
        MentionNotifier mentionNotifier;

        @Test
        void resolvesMentionSpanByDataIdAndSendsNotifications() {
            UUID commenterId = UUID.randomUUID();
            UUID mentionedId = UUID.randomUUID();

            UserEntity commenter = new UserEntity("author@example.com", "Author One");
            ReflectionTestUtils.setField(commenter, "id", commenterId);
            UserEntity mentioned = new UserEntity("bob@example.com", "Bob Two");
            ReflectionTestUtils.setField(mentioned, "id", mentionedId);

            when(userRepository.findById(commenterId)).thenReturn(Optional.of(commenter));
            when(userRepository.findById(mentionedId)).thenReturn(Optional.of(mentioned));

            String body = "<p>Hi <span data-type=\"mention\" class=\"mention\" data-id=\"" + mentionedId
                    + "\" data-label=\"Bob Two\">@Bob Two</span></p>";

            Set<UserEntity> result = mentionNotifier.processMentions(
                    body, commenterId, "Redis upgrade", "/change-requests/abc");

            assertThat(result).containsExactly(mentioned);
            verify(notificationService).createAndPush(
                    eq(mentionedId), eq("MENTION"), eq("Author One mentioned you"),
                    eq("In: Redis upgrade"), eq("/change-requests/abc"));
            verify(emailService).sendMentionEmail(
                    eq("bob@example.com"), eq("Bob Two"), eq("Redis upgrade"), eq("/change-requests/abc"));
        }

        @Test
        void resolvesEmailMentionFallbackAndDeduplicates() {
            UUID commenterId = UUID.randomUUID();

            UserEntity commenter = new UserEntity("author@example.com", "Author One");
            ReflectionTestUtils.setField(commenter, "id", commenterId);
            UserEntity mentioned = new UserEntity("bob@example.com", "Bob Two");
            ReflectionTestUtils.setField(mentioned, "id", UUID.randomUUID());

            when(userRepository.findById(commenterId)).thenReturn(Optional.of(commenter));
            when(userRepository.findByEmailIgnoreCase("bob@example.com"))
                    .thenReturn(Optional.of(mentioned));

            String body = "<p>ping @bob@example.com</p>";

            Set<UserEntity> result = mentionNotifier.processMentions(
                    body, commenterId, "CR title", "/change-requests/abc");

            assertThat(result).containsExactly(mentioned);
            verify(notificationService).createAndPush(
                    eq(mentioned.getId()), eq("MENTION"), eq("Author One mentioned you"),
                    eq("In: CR title"), eq("/change-requests/abc"));
        }
    }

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
