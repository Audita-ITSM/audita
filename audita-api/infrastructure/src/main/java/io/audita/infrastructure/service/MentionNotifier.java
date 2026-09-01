package io.audita.infrastructure.service;

import io.audita.infrastructure.persistence.entity.NotificationEntity;
import io.audita.infrastructure.persistence.entity.UserEntity;
import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import io.audita.infrastructure.persistence.repository.CrWatcherRepository;
import io.audita.infrastructure.persistence.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MentionNotifier {

    private static final Pattern EMAIL_MENTION_PATTERN = Pattern.compile(
            "@([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})");

    /**
     * Matches the HTML the TipTap Mention extension serialises, e.g.
     * {@code <span data-type="mention" data-id="<user-uuid>" data-label=
     * "Full Name">@Full Name</span>}.
     * Captures the data-id attribute (the user UUID); the data-type="mention"
     * check is done in Java to keep the regex linear.
     */
    private static final Pattern MENTION_SPAN_ID_PATTERN = Pattern.compile(
            "<span\\b[^>]*?\\sdata-id=\"([0-9a-fA-F-]{36})\"[^>]*>");

    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final CrWatcherRepository crWatcherRepository;

    public MentionNotifier(UserRepository userRepository,
            NotificationService notificationService,
            EmailService emailService,
            CrWatcherRepository crWatcherRepository) {
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.crWatcherRepository = crWatcherRepository;
    }

    /**
     * Extracts @email mentions from comment HTML, resolves users, and sends
     * in-app notifications + emails to each mentioned user.
     *
     * @param body          the comment HTML body
     * @param commenterId   the UUID of the user who wrote the comment
     * @param resourceTitle the title of the resource (CR/UAT/Deployment)
     * @param resourceLink  the frontend link to the resource with comment anchor
     * @return set of resolved UserEntity objects (for mention persistence)
     */
    public Set<UserEntity> processMentions(String body, UUID commenterId,
            String resourceTitle, String resourceLink) {
        if (body == null || body.isBlank()) {
            return Collections.emptySet();
        }

        UserEntity commenter = userRepository.findById(commenterId).orElse(null);
        String commenterName = commenter != null ? commenter.getFullName() : "Someone";

        Set<UserEntity> mentioned = new HashSet<>();

        // Primary: resolve mention spans by their data-id (user UUID) attribute.
        Matcher spanMatcher = MENTION_SPAN_ID_PATTERN.matcher(body);
        while (spanMatcher.find()) {
            UUID mentionedUserId = resolveMentionSpanUserId(spanMatcher.group());
            if (mentionedUserId != null) {
                userRepository.findById(mentionedUserId).ifPresent(
                        user -> notifyMentionedUserIfNew(mentioned, user, commenterName, resourceTitle, resourceLink));
            }
        }

        // Fallback: plain-text @email mentions (legacy comments, sample data,
        // hand-typed emails).
        Matcher matcher = EMAIL_MENTION_PATTERN.matcher(body);
        while (matcher.find()) {
            String email = matcher.group(1).toLowerCase();
            userRepository.findByEmailIgnoreCase(email).ifPresent(
                    user -> notifyMentionedUserIfNew(mentioned, user, commenterName, resourceTitle, resourceLink));
        }
        return mentioned;
    }

    private void notifyMentionedUserIfNew(Set<UserEntity> mentioned, UserEntity user,
            String commenterName, String resourceTitle, String resourceLink) {
        if (mentioned.contains(user)) {
            return;
        }
        mentioned.add(user);

        notificationService.createAndPush(
                user.getId(),
                "MENTION",
                commenterName + " mentioned you",
                "In: " + resourceTitle,
                resourceLink);

        emailService.sendMentionEmail(
                user.getEmail(),
                user.getFullName(),
                resourceTitle,
                resourceLink);
    }

    private UUID resolveMentionSpanUserId(String spanTag) {
        if (spanTag == null || !spanTag.contains("data-type=\"mention\"")) {
            return null;
        }
        Matcher idMatcher = MENTION_SPAN_ID_PATTERN.matcher(spanTag);
        if (!idMatcher.find()) {
            return null;
        }
        return parseUuid(idMatcher.group(1));
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public void notifyUnmentionedParticipants(ChangeRequestEntity request, UUID authorId,
            Set<UserEntity> mentionedUsers, String resourceLink) {
        Set<UUID> mentionedIds = mentionedUsers.stream()
                .map(UserEntity::getId)
                .collect(Collectors.toSet());
        Set<UUID> recipients = new HashSet<>();
        request.getApprovers().forEach(approver -> recipients.add(approver.getUser().getId()));
        crWatcherRepository.findByChangeRequestId(request.getId())
                .forEach(watcher -> recipients.add(watcher.getUser().getId()));
        recipients.remove(authorId);
        recipients.removeAll(mentionedIds);
        recipients.forEach(recipient -> notificationService.createAndPush(
                recipient,
                "COMMENT_ADDED",
                "New comment on: " + request.getTitle(),
                "A participant added a comment.",
                resourceLink));
    }
}
