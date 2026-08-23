package io.audita.infrastructure.service;

import io.audita.domain.exception.DomainNotPermittedException;
import io.audita.domain.exception.InvalidRequestException;
import io.audita.domain.exception.InvalidStateTransitionException;
import io.audita.domain.exception.NotFoundException;
import io.audita.domain.model.ApproverStatus;
import io.audita.domain.model.ChangeRequestStatus;
import io.audita.domain.model.CompletionStatus;
import io.audita.domain.model.Priority;
import io.audita.domain.model.UserStatus;
import io.audita.infrastructure.persistence.entity.ActivityStreamEntity;
import io.audita.infrastructure.persistence.entity.AttachmentEntity;
import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import io.audita.infrastructure.persistence.entity.ChangeRequestCustomFieldEntity;
import io.audita.infrastructure.persistence.entity.CustomFieldDefinitionEntity;
import io.audita.infrastructure.persistence.entity.CrApproverEntity;
import io.audita.infrastructure.persistence.entity.CrApproverGroupEntity;
import io.audita.infrastructure.persistence.entity.CrWatcherEntity;
import io.audita.infrastructure.persistence.entity.CrWatcherGroupEntity;
import io.audita.infrastructure.persistence.entity.GroupEntity;
import io.audita.infrastructure.persistence.entity.OrgSettingEntity;
import io.audita.infrastructure.persistence.entity.UserEntity;
import io.audita.infrastructure.persistence.repository.ActivityStreamRepository;
import io.audita.infrastructure.persistence.repository.AttachmentRepository;
import io.audita.infrastructure.persistence.repository.ChangeRequestCustomFieldRepository;
import io.audita.infrastructure.persistence.repository.ChangeRequestRepository;
import io.audita.infrastructure.persistence.repository.CustomFieldDefinitionRepository;
import io.audita.infrastructure.persistence.repository.CrApproverGroupRepository;
import io.audita.infrastructure.persistence.repository.CrApproverRepository;
import io.audita.infrastructure.persistence.repository.CrWatcherGroupRepository;
import io.audita.infrastructure.persistence.repository.CrWatcherRepository;
import io.audita.infrastructure.persistence.repository.GroupRepository;
import io.audita.infrastructure.persistence.repository.GroupMemberRepository;
import io.audita.infrastructure.persistence.repository.OrgSettingRepository;
import io.audita.infrastructure.persistence.repository.UserRepository;
import io.audita.infrastructure.security.HtmlSanitizer;
import io.audita.infrastructure.tenant.RequestContext;
import io.audita.infrastructure.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;

@Service
@Transactional
public class ChangeRequestService {

    private static final Logger log = LoggerFactory.getLogger(ChangeRequestService.class);
    private static final Set<String> ELEVATED_ROLES = Set.of("ADMIN", "SUPER_ADMIN");
    private static final String ROLE_AUDITOR = "AUDITOR";
    private static final Set<String> GLOBAL_VIEW_ROLES = Set.of("ADMIN", "SUPER_ADMIN", ROLE_AUDITOR);
    private static final String ERROR_NOT_FOUND = "NOT_FOUND";
    private static final String PAYLOAD_STATUS = "status";
    private static final String PAYLOAD_COUNT = "count";
    private static final String ENTITY_CHANGE_REQUEST = "change_request";
    private static final String PAYLOAD_APPROVER_ID = "approverId";
    private static final String PAYLOAD_USER_ID = "userId";
    private static final String PAYLOAD_WATCHER_USER_ID = "watcherUserId";
    private static final String PAYLOAD_WATCHER_EMAIL = "watcherEmail";
    private static final String PAYLOAD_GROUP_ID = "groupId";
    private static final String PAYLOAD_GROUP_NAME = "groupName";
    private static final String PAYLOAD_NEW_POSITION = "newPosition";
    private static final String CR_LINK_PREFIX = "/change-requests/";
    private static final String ACTIVITY_CR_CANCELLED = "CR_CANCELLED";
    private static final String ACTIVITY_CR_COMPLETED = "CR_COMPLETED";
    private static final String ACTIVITY_CR_WATCHER_ADDED = "CR_WATCHER_ADDED";
    private static final String ACTIVITY_CR_APPROVER_GROUP_ADDED = "CR_APPROVER_GROUP_ADDED";
    private static final String ACTIVITY_CR_WATCHER_GROUP_ADDED = "CR_WATCHER_GROUP_ADDED";
    private static final String ACTIVITY_CR_MODIFIED_WHILE_PENDING = "CR_MODIFIED_WHILE_PENDING";
    private static final String NOTIFICATION_APPROVAL_REQUESTED = "APPROVAL_REQUESTED";
    private static final String NOTIFICATION_APPROVER_ADDED = "APPROVER_ADDED";
    private static final String NOTIFICATION_CR_WATCHER_ADDED = "CR_WATCHER_ADDED";
    private static final String NOTIFICATION_CR_CANCELLED = "CR_CANCELLED";
    private static final String NOTIFICATION_CR_COMPLETED = "CR_COMPLETED";
    private static final String NOTIFICATION_CR_MODIFIED = "CR_MODIFIED";
    private static final String NOTIFICATION_APPROVAL_DECIDED = "APPROVAL_DECIDED";
    private static final String PERMISSION_CR_VIEW_ALL = "cr.view.all";
    private static final String ERROR_USER_NOT_FOUND = "User not found.";
    private static final String WORKFLOW_DEFAULT_APPROVER_USER_IDS_KEY = "workflow.default_approver_user_ids";
    private static final String WORKFLOW_DEFAULT_APPROVER_GROUP_IDS_KEY = "workflow.default_approver_group_ids";
    private static final String WORKFLOW_DEFAULT_WATCHER_USER_IDS_KEY = "workflow.default_watcher_user_ids";
    private static final String WORKFLOW_DEFAULT_WATCHER_GROUP_IDS_KEY = "workflow.default_watcher_group_ids";
    private static final String REQUEST_ID_PREFIX_KEY = "request.id_prefix";
    private static final String REQUEST_ID_SEQUENCE_KEY = "request.id_sequence";

    private final ChangeRequestRepository changeRequestRepository;
    private final CrApproverRepository crApproverRepository;
    private final CrWatcherRepository crWatcherRepository;
    private final CrApproverGroupRepository crApproverGroupRepository;
    private final CrWatcherGroupRepository crWatcherGroupRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChangeRequestCustomFieldRepository customFieldRepository;
    private final ActivityStreamRepository activityStreamRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final OrgSettingRepository orgSettingRepository;
    private final AuditLogService auditLogService;
    private final HtmlSanitizer htmlSanitizer;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final CustomFieldDefinitionRepository customFieldDefinitionRepository;
    private final CrMetricsService metrics;

    @Value("${audita.storage.local.base-path:/tmp/uploads}")
    private String storageBasePath;

    @Value("${audita.upload.max-size-bytes:10485760}")
    private long maxUploadSizeBytes;

    @Value("${audita.upload.allowed-mime-types:application/pdf,image/png,image/jpeg,application/vnd.openxmlformats-officedocument.wordprocessingml.document,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet}")
    private String allowedMimeTypes;

    public ChangeRequestService(ChangeRequestRepository changeRequestRepository,
            CrApproverRepository crApproverRepository,
            CrWatcherRepository crWatcherRepository,
            CrApproverGroupRepository crApproverGroupRepository,
            CrWatcherGroupRepository crWatcherGroupRepository,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            ChangeRequestCustomFieldRepository customFieldRepository,
            CustomFieldDefinitionRepository customFieldDefinitionRepository,
            ActivityStreamRepository activityStreamRepository,
            AttachmentRepository attachmentRepository,
            UserRepository userRepository,
            OrgSettingRepository orgSettingRepository,
            AuditLogService auditLogService,
            HtmlSanitizer htmlSanitizer,
            NotificationService notificationService,
            EmailService emailService,
            CrMetricsService metrics) {
        this.changeRequestRepository = changeRequestRepository;
        this.crApproverRepository = crApproverRepository;
        this.crWatcherRepository = crWatcherRepository;
        this.crApproverGroupRepository = crApproverGroupRepository;
        this.crWatcherGroupRepository = crWatcherGroupRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.customFieldRepository = customFieldRepository;
        this.customFieldDefinitionRepository = customFieldDefinitionRepository;
        this.activityStreamRepository = activityStreamRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.orgSettingRepository = orgSettingRepository;
        this.auditLogService = auditLogService;
        this.htmlSanitizer = htmlSanitizer;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.metrics = metrics;
    }

    public ChangeRequestEntity create(CreateRequest request) {
        log.debug("create: title={}, actor={}", request.title(), request.createdById());
        UserEntity createdBy = userRepository.findById(request.createdById())
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, ERROR_USER_NOT_FOUND));

        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setTitle(request.title());
        changeRequest.setDescription(sanitizeRichText(request.description()));
        changeRequest.setPriority(request.priority() != null ? request.priority() : Priority.LOW);
        changeRequest.setScheduledStart(request.scheduledStart());
        changeRequest.setScheduledEnd(request.scheduledEnd());
        changeRequest.setCreatedBy(createdBy);
        changeRequest.setAffectedSystems(normalizeAffectedSystems(request.affectedSystems()));
        changeRequest.setDisplayId(generateDisplayId());
        changeRequest.setRequestDepartmentId(request.requestDepartmentId());
        changeRequest.setDestinationDepartmentId(request.destinationDepartmentId());
        changeRequest.setRequestGroupId(request.requestGroupId());
        changeRequest.setDestinationGroupId(request.destinationGroupId());
        ChangeRequestEntity created = changeRequestRepository.save(changeRequest);
        ensureDefaultApprovers(created);
        ensureDefaultWatchers(created);
        logActivity(created, createdBy, "CR_CREATED", Map.of(PAYLOAD_STATUS, created.getStatus().name()));
        auditLogService.log("CR_CREATED", ENTITY_CHANGE_REQUEST, created.getId(),
                createdBy.getId(), createdBy.getEmail(),
                Map.of("title", created.getTitle(), "priority", created.getPriority().name()),
                RequestContext.getCurrentIp());
        initializeCreator(created);
        return created;
    }

    public ChangeRequestEntity update(UpdateRequest request) {
        ChangeRequestEntity current = getById(request.id());
        assertCanMutate(current, request.actorUserId(), request.actorRole());

        ChangeRequestStatus status = current.getStatus();
        if (status == ChangeRequestStatus.DRAFT) {
            applyDraftUpdate(current, request);
        } else if (status == ChangeRequestStatus.PENDING_APPROVAL) {
            applyPendingUpdate(current, request);
        } else {
            throw new InvalidStateTransitionException("CR_NOT_EDITABLE",
                    "Change request can only be edited while in DRAFT or PENDING_APPROVAL status.");
        }

        ChangeRequestEntity updated = changeRequestRepository.save(current);
        logActivity(updated, updated.getCreatedBy(), "CR_UPDATED", Map.of(PAYLOAD_STATUS, updated.getStatus().name()));
        initializeCreator(updated);
        return updated;
    }

    private void applyDraftUpdate(ChangeRequestEntity current, UpdateRequest request) {
        if (request.title() != null) {
            current.setTitle(request.title());
        }
        if (request.description() != null) {
            current.setDescription(sanitizeRichText(request.description()));
        }
        if (request.priority() != null) {
            current.setPriority(request.priority());
        }
        if (request.scheduledStartProvided()) {
            current.setScheduledStart(request.scheduledStart());
        }
        if (request.scheduledEndProvided()) {
            current.setScheduledEnd(request.scheduledEnd());
        }
        if (request.affectedSystems() != null) {
            current.setAffectedSystems(normalizeAffectedSystems(request.affectedSystems()));
        }
        if (request.requestDepartmentId() != null) {
            current.setRequestDepartmentId(request.requestDepartmentId());
        }
        if (request.destinationDepartmentId() != null) {
            current.setDestinationDepartmentId(request.destinationDepartmentId());
        }
        if (request.requestGroupId() != null) {
            current.setRequestGroupId(request.requestGroupId());
        }
        if (request.destinationGroupId() != null) {
            current.setDestinationGroupId(request.destinationGroupId());
        }
    }

    private void applyPendingUpdate(ChangeRequestEntity current, UpdateRequest request) {
        if (request.title() != null && !request.title().equals(current.getTitle())) {
            throw new InvalidStateTransitionException("TITLE_LOCKED",
                    "Title cannot be changed after submission.");
        }
        if (request.description() != null) {
            current.setDescription(sanitizeRichText(request.description()));
        }
        if (request.scheduledStartProvided()) {
            current.setScheduledStart(request.scheduledStart());
        }
        if (request.scheduledEndProvided()) {
            current.setScheduledEnd(request.scheduledEnd());
        }
        if (request.affectedSystems() != null) {
            current.setAffectedSystems(normalizeAffectedSystems(request.affectedSystems()));
        }
        notifyApproversOfModification(current);
        logActivity(current, current.getCreatedBy(), ACTIVITY_CR_MODIFIED_WHILE_PENDING,
                Map.of(PAYLOAD_STATUS, current.getStatus().name()));
        auditLogService.log(ACTIVITY_CR_MODIFIED_WHILE_PENDING, ENTITY_CHANGE_REQUEST, current.getId(),
                request.actorUserId(), resolveActorEmail(request.actorUserId()),
                Map.of(PAYLOAD_STATUS, current.getStatus().name()),
                RequestContext.getCurrentIp());
    }

    private void notifyApproversOfModification(ChangeRequestEntity current) {
        List<CrApproverEntity> existingApprovers = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(current.getId());
        for (CrApproverEntity approver : existingApprovers) {
            notificationService.createAndPush(approver.getUser().getId(), NOTIFICATION_CR_MODIFIED,
                    "Request modified: " + current.getTitle(),
                    "A change request you are reviewing has been updated.",
                    CR_LINK_PREFIX + current.getId());
        }
    }

    public ChangeRequestEntity submit(UUID id, UUID actorUserId, String actorRole) {
        log.info("CR submit: id={}, actor={}", id, actorUserId);
        ChangeRequestEntity changeRequest = getById(id);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertNotCompleted(changeRequest);
        ensureDefaultApprovers(changeRequest);
        ensureDefaultWatchers(changeRequest);
        if (crApproverRepository.countByChangeRequestId(changeRequest.getId()) < 1) {
            throw new InvalidStateTransitionException("APPROVERS_REQUIRED",
                    "Add at least one approver before submitting this change request.");
        }
        changeRequest.submit();
        // Set date defaults: start = now if blank, end = start + 14 days if blank
        if (changeRequest.getScheduledStart() == null) {
            changeRequest.setScheduledStart(OffsetDateTime.now(ZoneOffset.UTC));
        }
        if (changeRequest.getScheduledEnd() == null) {
            changeRequest.setScheduledEnd(changeRequest.getScheduledStart().plusDays(14));
        }
        changeRequest.setSlaDeadline(changeRequest.getScheduledEnd());
        ChangeRequestEntity submitted = changeRequestRepository.save(changeRequest);
        metrics.increment("cr.submitted");
        logActivity(submitted, submitted.getCreatedBy(), "CR_SUBMITTED",
                Map.of(PAYLOAD_STATUS, submitted.getStatus().name()));
        auditLogService.log("CR_SUBMITTED", ENTITY_CHANGE_REQUEST, submitted.getId(),
                actorUserId, submitted.getCreatedBy() != null ? submitted.getCreatedBy().getEmail() : null,
                Map.of(PAYLOAD_STATUS, "PENDING_APPROVAL"), RequestContext.getCurrentIp());
        List<CrApproverEntity> submitApprovers = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(submitted.getId());
        for (CrApproverEntity approver : submitApprovers) {
            notificationService.createAndPush(approver.getUser().getId(), NOTIFICATION_APPROVAL_REQUESTED,
                    "Approval needed: " + submitted.getTitle(),
                    "Your review is needed for this change request.",
                    CR_LINK_PREFIX + submitted.getId());
            emailService.sendApprovalRequestEmail(approver.getUser().getEmail(),
                    approver.getUser().getFullName(), submitted.getTitle(), submitted.getId().toString());
        }
        initializeCreator(submitted);
        return submitted;
    }

    public void cancel(UUID id, UUID actorUserId, String actorRole) {
        cancel(id, actorUserId, actorRole, null);
    }

    public void cancel(UUID id, UUID actorUserId, String actorRole, String comment) {
        log.info("CR cancel: id={}, actor={}", id, actorUserId);
        ChangeRequestEntity changeRequest = getById(id);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertNotCompleted(changeRequest);
        changeRequest.cancel();
        ChangeRequestEntity cancelled = changeRequestRepository.save(changeRequest);
        Map<String, Object> cancellationPayload = new HashMap<>();
        cancellationPayload.put(PAYLOAD_STATUS, cancelled.getStatus().name());
        if (comment != null && !comment.isBlank()) {
            cancellationPayload.put("comment", comment.trim());
        }
        logActivity(cancelled, cancelled.getCreatedBy(), ACTIVITY_CR_CANCELLED, cancellationPayload);
        auditLogService.log(ACTIVITY_CR_CANCELLED, ENTITY_CHANGE_REQUEST, cancelled.getId(),
                actorUserId, cancelled.getCreatedBy() != null ? cancelled.getCreatedBy().getEmail() : null,
                Map.of(PAYLOAD_STATUS, "CANCELLED"), RequestContext.getCurrentIp());
        List<CrApproverEntity> cancelApprovers = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(cancelled.getId());
        for (CrApproverEntity approver : cancelApprovers) {
            notificationService.createAndPush(approver.getUser().getId(), NOTIFICATION_CR_CANCELLED,
                    "Request cancelled: " + cancelled.getTitle(),
                    "This change request has been cancelled.",
                    CR_LINK_PREFIX + cancelled.getId());
            emailService.sendCrCancelledEmail(approver.getUser().getEmail(),
                    approver.getUser().getFullName(), cancelled.getTitle(),
                    cancelled.getId().toString(),
                    cancelled.getCreatedBy() != null ? cancelled.getCreatedBy().getFullName() : "Someone");
        }
    }

    public ChangeRequestEntity completeRequest(UUID requestId, UUID actorUserId, String actorRole) {
        log.info("CR completeRequest: id={}, actor={}", requestId, actorUserId);
        ChangeRequestEntity cr = getById(requestId);
        assertCanMutate(cr, actorUserId, actorRole);

        if (cr.getStatus() != ChangeRequestStatus.APPROVED) {
            throw new InvalidStateTransitionException("CR_NOT_APPROVED",
                    "Requests must be approved before completion.");
        }

        cr.setStatus(ChangeRequestStatus.COMPLETED);
        cr.setCompletionStatus(CompletionStatus.COMPLETED);
        ChangeRequestEntity updated = changeRequestRepository.save(cr);
        metrics.increment("cr.completed");
        logActivity(updated, updated.getCreatedBy(), ACTIVITY_CR_COMPLETED,
                Map.of(PAYLOAD_STATUS, "COMPLETED"));
        auditLogService.log(ACTIVITY_CR_COMPLETED, ENTITY_CHANGE_REQUEST, updated.getId(),
                actorUserId, resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_STATUS, "COMPLETED"),
                RequestContext.getCurrentIp());
        List<CrApproverEntity> completeApprovers = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(updated.getId());
        for (CrApproverEntity approver : completeApprovers) {
            notificationService.createAndPush(approver.getUser().getId(), NOTIFICATION_CR_COMPLETED,
                    "Request completed: " + updated.getTitle(),
                    "This change request has been completed.",
                    CR_LINK_PREFIX + updated.getId());
            emailService.sendCrCompletedEmail(approver.getUser().getEmail(),
                    approver.getUser().getFullName(), updated.getTitle(), updated.getId().toString());
        }
        initializeCreator(updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public Page<ChangeRequestEntity> list(ChangeRequestStatus status,
            Priority priority,
            UUID createdBy,
            UUID viewerId,
            String viewerRole,
            Pageable pageable) {
        boolean viewerHasGlobalAccess = hasGlobalViewAccess(viewerRole);
        return changeRequestRepository.findAllFiltered(
                status,
                priority,
                createdBy,
                viewerId,
                viewerHasGlobalAccess,
                ChangeRequestStatus.DRAFT,
                pageable)
                .map(changeRequest -> {
                    initializeCreator(changeRequest);
                    return changeRequest;
                });
    }

    @Transactional(readOnly = true)
    public ChangeRequestEntity getById(UUID id, UUID viewerId, String viewerRole) {
        ChangeRequestEntity changeRequest = getById(id);
        boolean globalAccess = hasGlobalViewAccess(viewerRole);
        if (!globalAccess && !isViewerAllowed(changeRequest, viewerId)) {
            throw new DomainNotPermittedException(ERROR_NOT_FOUND, "Change request not found.");
        }
        // Draft CRs are private to their creator, except for users with global
        // view access (e.g. auditors, admins) who need full visibility.
        if (!globalAccess && changeRequest.getStatus() == ChangeRequestStatus.DRAFT &&
                (changeRequest.getCreatedBy() == null || !changeRequest.getCreatedBy().getId().equals(viewerId))) {
            throw new DomainNotPermittedException(ERROR_NOT_FOUND, "Change request not found.");
        }
        return changeRequest;
    }

    @Transactional(readOnly = true)
    public ChangeRequestEntity getById(UUID id, UUID viewerId, Set<String> viewerPermissions) {
        ChangeRequestEntity changeRequest = getById(id);
        boolean globalAccess = hasGlobalViewAccess(viewerPermissions);
        if (!globalAccess && !isViewerAllowed(changeRequest, viewerId)) {
            throw new DomainNotPermittedException(ERROR_NOT_FOUND, "Change request not found.");
        }
        if (!globalAccess && changeRequest.getStatus() == ChangeRequestStatus.DRAFT &&
                (changeRequest.getCreatedBy() == null || !changeRequest.getCreatedBy().getId().equals(viewerId))) {
            throw new DomainNotPermittedException(ERROR_NOT_FOUND, "Change request not found.");
        }
        return changeRequest;
    }

    // Internal lookup — skips draft-visibility check. Only call from within service
    // methods that already enforce mutation authorization (assertCanMutate).
    private ChangeRequestEntity getById(UUID id) {
        ChangeRequestEntity changeRequest = changeRequestRepository.findById(id)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Change request not found."));
        initializeCreator(changeRequest);
        return changeRequest;
    }

    @Transactional(readOnly = true)
    public List<CrApproverEntity> listApprovers(UUID changeRequestId) {
        getById(changeRequestId);
        return crApproverRepository.findByChangeRequestIdOrderByPositionAsc(changeRequestId);
    }

    @Transactional(readOnly = true)
    public List<CrWatcherEntity> listWatchers(UUID crId) {
        getById(crId);
        return crWatcherRepository.findByChangeRequestId(crId);
    }

    @Transactional
    public List<CrWatcherEntity> addWatchers(UUID crId,
            List<UUID> userIds,
            List<UUID> groupIds,
            UUID actorUserId,
            Set<String> actorPermissions) {
        if ((userIds == null || userIds.isEmpty()) && (groupIds == null || groupIds.isEmpty())) {
            return List.of();
        }
        int totalCandidates = (userIds == null ? 0 : userIds.size()) + (groupIds == null ? 0 : groupIds.size());
        log.debug("addWatchers: crId={}, count={}, actor={}", crId, totalCandidates, actorUserId);
        ChangeRequestEntity cr = getById(crId, actorUserId, actorPermissions);
        assertCanMutate(cr, actorUserId, actorPermissions);
        assertWatcherManagementAllowed(cr);

        List<CrWatcherEntity> added = new ArrayList<>();
        addIndividualWatchers(cr, crId, userIds, actorUserId, added);
        addWatcherGroups(cr, crId, groupIds, actorUserId);

        log.info("Added {} watchers to CR {}", added.size(), crId);
        return added;
    }

    private void addIndividualWatchers(ChangeRequestEntity cr, UUID crId, List<UUID> userIds,
            UUID actorUserId, List<CrWatcherEntity> added) {
        List<UUID> safeUserIds = userIds == null ? List.of() : userIds;
        for (UUID userId : safeUserIds) {
            if (crWatcherRepository.existsByChangeRequestIdAndUserId(crId, userId)) {
                continue;
            }
            UserEntity user = userRepository.findById(userId)
                    .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, ERROR_USER_NOT_FOUND));
            if (isAuditor(user)) {
                throw new DomainNotPermittedException("FORBIDDEN",
                        "Auditors cannot be added as watchers.");
            }
            CrWatcherEntity watcher = new CrWatcherEntity(cr, user);
            crWatcherRepository.save(watcher);
            added.add(watcher);

            auditLogService.log(ACTIVITY_CR_WATCHER_ADDED, ENTITY_CHANGE_REQUEST, crId, actorUserId,
                    resolveActorEmail(actorUserId),
                    Map.of(PAYLOAD_WATCHER_USER_ID, userId, PAYLOAD_WATCHER_EMAIL, user.getEmail()),
                    RequestContext.getCurrentIp());
            logActivity(cr, cr.getCreatedBy(), ACTIVITY_CR_WATCHER_ADDED,
                    Map.of(PAYLOAD_WATCHER_USER_ID, userId, PAYLOAD_WATCHER_EMAIL, user.getEmail()));
            if (cr.getStatus() != ChangeRequestStatus.DRAFT) {
                notificationService.createAndPush(userId, NOTIFICATION_CR_WATCHER_ADDED,
                        "Added as Watcher", "You have been added as a watcher to: " + cr.getTitle(),
                        CR_LINK_PREFIX + crId);
            }
        }
    }

    private void addWatcherGroups(ChangeRequestEntity cr, UUID crId, List<UUID> groupIds, UUID actorUserId) {
        List<UUID> safeGroupIds = groupIds == null ? List.of() : groupIds;
        for (UUID groupId : safeGroupIds) {
            if (crWatcherGroupRepository.existsByChangeRequestIdAndGroupId(crId, groupId)) {
                continue;
            }
            GroupEntity group = groupRepository.findById(groupId)
                    .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Group not found."));
            CrWatcherGroupEntity watcherGroup = new CrWatcherGroupEntity(cr, group);
            crWatcherGroupRepository.save(watcherGroup);

            auditLogService.log(ACTIVITY_CR_WATCHER_GROUP_ADDED, ENTITY_CHANGE_REQUEST, crId, actorUserId,
                    resolveActorEmail(actorUserId),
                    Map.of(PAYLOAD_GROUP_ID, groupId.toString(), PAYLOAD_GROUP_NAME, group.getName()),
                    RequestContext.getCurrentIp());
            logActivity(cr, cr.getCreatedBy(), ACTIVITY_CR_WATCHER_GROUP_ADDED,
                    Map.of(PAYLOAD_GROUP_ID, groupId.toString(), PAYLOAD_GROUP_NAME, group.getName()));
            if (cr.getStatus() != ChangeRequestStatus.DRAFT) {
                notifyGroupMembersOfWatcherAddition(cr, crId, groupId);
            }
        }
    }

    private void notifyGroupMembersOfWatcherAddition(ChangeRequestEntity cr, UUID crId, UUID groupId) {
        List<UserEntity> groupMembers = groupMemberRepository
                .findDistinctUsersByGroupIdInAndUserStatus(List.of(groupId), UserStatus.ACTIVE);
        for (UserEntity member : groupMembers) {
            notificationService.createAndPush(member.getId(), NOTIFICATION_CR_WATCHER_ADDED,
                    "Added as Watcher via group", "You have been added as a watcher to: " + cr.getTitle(),
                    CR_LINK_PREFIX + crId);
        }
    }

    @Transactional
    public void removeWatcher(UUID crId, UUID userId, UUID actorUserId, Set<String> actorPermissions) {
        log.debug("removeWatcher: crId={}, userId={}, actor={}", crId, userId, actorUserId);
        ChangeRequestEntity cr = getById(crId, actorUserId, actorPermissions);
        assertCanMutate(cr, actorUserId, actorPermissions);
        assertWatcherManagementAllowed(cr);
        CrWatcherEntity watcher = crWatcherRepository.findByCrIdAndUserId(crId, userId)
                .orElseThrow(() -> new NotFoundException("WATCHER_NOT_FOUND", "Watcher not found"));
        crWatcherRepository.delete(watcher);
        auditLogService.log("CR_WATCHER_REMOVED", ENTITY_CHANGE_REQUEST, crId, actorUserId,
                resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_WATCHER_USER_ID, userId),
                RequestContext.getCurrentIp());
        logActivity(cr, cr.getCreatedBy(), "CR_WATCHER_REMOVED",
                Map.of(PAYLOAD_WATCHER_USER_ID, userId));
        log.info("Removed watcher {} from CR {}", userId, crId);
    }

    @Transactional
    public void moveWatcherToApprover(UUID crId, UUID userId, UUID actorUserId, Set<String> actorPermissions) {
        log.debug("moveWatcherToApprover: crId={}, userId={}, actor={}", crId, userId, actorUserId);
        ChangeRequestEntity cr = getById(crId, actorUserId, actorPermissions);
        assertCanMutate(cr, actorUserId, actorPermissions);
        assertApproverManagementAllowed(cr);
        CrWatcherEntity watcher = crWatcherRepository.findByCrIdAndUserId(crId, userId)
                .orElseThrow(() -> new NotFoundException("WATCHER_NOT_FOUND", "Watcher not found"));
        UserEntity promotedUser = watcher.getUser();
        crWatcherRepository.delete(watcher);

        int nextPosition = cr.getApprovers().stream()
                .mapToInt(CrApproverEntity::getPosition)
                .max()
                .orElse(0) + 1;
        CrApproverEntity approver = new CrApproverEntity(cr, promotedUser, nextPosition);
        approver.setStatus(ApproverStatus.PENDING);
        crApproverRepository.save(approver);

        auditLogService.log("CR_WATCHER_PROMOTED", ENTITY_CHANGE_REQUEST, crId, actorUserId,
                resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_USER_ID, userId, PAYLOAD_NEW_POSITION, nextPosition),
                RequestContext.getCurrentIp());
        logActivity(cr, cr.getCreatedBy(), "CR_WATCHER_PROMOTED",
                Map.of(PAYLOAD_USER_ID, userId, PAYLOAD_NEW_POSITION, nextPosition));
        log.info("Moved watcher {} to approver on CR {}", userId, crId);
    }

    @Transactional
    public void moveApproverToWatcher(UUID crId, UUID approverId, UUID actorUserId, Set<String> actorPermissions) {
        log.debug("moveApproverToWatcher: crId={}, approverId={}, actor={}", crId, approverId, actorUserId);
        ChangeRequestEntity cr = getById(crId, actorUserId, actorPermissions);
        assertCanMutate(cr, actorUserId, actorPermissions);
        assertApproverManagementAllowed(cr);
        CrApproverEntity approver = cr.getApprovers().stream()
                .filter(a -> a.getId().equals(approverId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("APPROVER_NOT_FOUND", "Approver not found"));

        if (approver.getStatus() != ApproverStatus.PENDING) {
            throw new InvalidStateTransitionException("APPROVER_ALREADY_VOTED",
                    "Cannot move an approver who has already voted.");
        }
        if (cr.getStatus() == ChangeRequestStatus.PENDING_APPROVAL && cr.getApprovers().size() == 1) {
            throw new InvalidStateTransitionException("LAST_APPROVER_LOCKED",
                    "Cannot remove the last remaining approver from a pending request.");
        }

        UserEntity movedUser = approver.getUser();
        UUID movedUserId = movedUser.getId();
        cr.getApprovers().remove(approver);
        crApproverRepository.delete(approver);
        evaluateApprovalClosureWithGroups(cr);

        CrWatcherEntity watcher = new CrWatcherEntity(cr, movedUser);
        crWatcherRepository.save(watcher);

        auditLogService.log("CR_APPROVER_DEMOTED", ENTITY_CHANGE_REQUEST, crId, actorUserId,
                resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_USER_ID, movedUserId),
                RequestContext.getCurrentIp());
        logActivity(cr, cr.getCreatedBy(), "CR_APPROVER_DEMOTED",
                Map.of(PAYLOAD_USER_ID, movedUserId));
        log.info("Moved approver {} to watcher on CR {}", approverId, crId);
    }

    public CrApproverEntity addApprover(UUID changeRequestId,
            UUID userId,
            UUID actorUserId,
            String actorRole) {
        log.debug("addApprover: crId={}, userId={}, actor={}", changeRequestId, userId, actorUserId);
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertApproverManagementAllowed(changeRequest);

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, ERROR_USER_NOT_FOUND));

        if (user.getRoles().stream().anyMatch(r -> ROLE_AUDITOR.equalsIgnoreCase(r.getName()))) {
            throw new DomainNotPermittedException("FORBIDDEN",
                    "Users with the Auditor role cannot be added as approvers.");
        }

        if (crApproverRepository.findByChangeRequestIdAndUserId(changeRequestId, userId).isPresent()) {
            throw new DomainNotPermittedException("DUPLICATE_APPROVER", "User is already an approver on this CR.");
        }

        CrWatcherEntity existingWatcher = crWatcherRepository.findByCrIdAndUserId(changeRequestId, userId).orElse(null);
        if (existingWatcher != null) {
            crWatcherRepository.delete(existingWatcher);
        }

        int position = crApproverRepository.countByChangeRequestId(changeRequestId) + 1;
        CrApproverEntity approver = new CrApproverEntity(changeRequest, user, position);
        CrApproverEntity created = crApproverRepository.save(approver);
        logActivity(changeRequest, changeRequest.getCreatedBy(), "CR_APPROVER_ADDED",
                Map.of(PAYLOAD_APPROVER_ID, created.getId().toString(), PAYLOAD_USER_ID, userId.toString()));
        auditLogService.log("CR_APPROVER_ADDED", ENTITY_CHANGE_REQUEST, changeRequestId,
                actorUserId, resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_APPROVER_ID, created.getId().toString(), PAYLOAD_USER_ID, userId.toString()),
                RequestContext.getCurrentIp());
        if (changeRequest.getStatus() != ChangeRequestStatus.DRAFT) {
            notificationService.createAndPush(user.getId(), NOTIFICATION_APPROVER_ADDED,
                    "Added as approver: " + changeRequest.getTitle(),
                    "You have been added as an approver.",
                    CR_LINK_PREFIX + changeRequestId);
            emailService.sendApprovalRequestEmail(user.getEmail(), user.getFullName(),
                    changeRequest.getTitle(), changeRequestId.toString());
        }
        return crApproverRepository.findWithUserAndRolesById(created.getId())
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Approver not found."));
    }

    public CrApproverGroupEntity addApproverGroup(UUID changeRequestId,
            UUID groupId,
            UUID actorUserId,
            String actorRole) {
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertApproverManagementAllowed(changeRequest);

        GroupEntity group = groupRepository.findById(groupId)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Group not found."));

        // Duplicate check: group already an approver
        if (crApproverGroupRepository.existsByChangeRequestIdAndGroupId(changeRequestId, groupId)) {
            throw new DomainNotPermittedException("DUPLICATE_APPROVER_GROUP",
                    "This group is already an approver on this change request.");
        }

        CrApproverGroupEntity approverGroup = new CrApproverGroupEntity(changeRequest, group);
        CrApproverGroupEntity saved = crApproverGroupRepository.save(approverGroup);

        logActivity(changeRequest, changeRequest.getCreatedBy(), ACTIVITY_CR_APPROVER_GROUP_ADDED,
                Map.of(PAYLOAD_GROUP_ID, groupId.toString(), PAYLOAD_GROUP_NAME, group.getName()));
        auditLogService.log(ACTIVITY_CR_APPROVER_GROUP_ADDED, ENTITY_CHANGE_REQUEST, changeRequestId,
                actorUserId, resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_GROUP_ID, groupId.toString(), PAYLOAD_GROUP_NAME, group.getName()),
                RequestContext.getCurrentIp());

        // Notify group members if not in DRAFT
        if (changeRequest.getStatus() != ChangeRequestStatus.DRAFT) {
            List<UserEntity> groupMembers = groupMemberRepository
                    .findDistinctUsersByGroupIdInAndUserStatus(List.of(groupId), UserStatus.ACTIVE);
            for (UserEntity member : groupMembers) {
                notificationService.createAndPush(member.getId(), NOTIFICATION_APPROVER_ADDED,
                        "Added as approver via group: " + changeRequest.getTitle(),
                        "You have been added as an approver via group '" + group.getName() + "'.",
                        CR_LINK_PREFIX + changeRequestId);
                emailService.sendApprovalRequestEmail(member.getEmail(), member.getFullName(),
                        changeRequest.getTitle(), changeRequestId.toString());
            }
        }
        return saved;
    }

    public void removeApprover(UUID changeRequestId, UUID approverId, UUID actorUserId, String actorRole) {
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertApproverManagementAllowed(changeRequest);

        CrApproverEntity approver = crApproverRepository.findById(approverId)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Approver not found."));
        if (!approver.getChangeRequest().getId().equals(changeRequestId)) {
            throw new DomainNotPermittedException(ERROR_NOT_FOUND, "Approver not found on this change request.");
        }
        if (approver.getStatus() != ApproverStatus.PENDING && approver.getStatus() != ApproverStatus.REJECTED) {
            throw new InvalidStateTransitionException("APPROVER_DECISION_LOCKED",
                    "Only a pending or rejected approver can be removed.");
        }
        if (changeRequest.getApprovers().size() == 1) {
            throw new InvalidStateTransitionException("LAST_APPROVER_LOCKED",
                    "Cannot remove the last remaining approver. Cancel the request instead.");
        }

        changeRequest.getApprovers().remove(approver);
        crApproverRepository.delete(approver);
        logActivity(changeRequest, changeRequest.getCreatedBy(), "CR_APPROVER_REMOVED",
                Map.of(PAYLOAD_APPROVER_ID, approverId.toString()));
        auditLogService.log("CR_APPROVER_REMOVED", ENTITY_CHANGE_REQUEST, changeRequestId,
                actorUserId, resolveActorEmail(actorUserId),
                Map.of(PAYLOAD_APPROVER_ID, approverId.toString()), RequestContext.getCurrentIp());
        evaluateApprovalClosureWithGroups(changeRequest);
    }

    @Transactional(readOnly = true)
    public List<ApproverCandidate> searchApproverCandidates(String query, int limit) {
        String trimmed = query == null ? "" : query.trim();
        int cappedLimit = Math.max(1, Math.min(limit, 25));

        List<UserEntity> userMatches;
        List<io.audita.infrastructure.persistence.entity.GroupEntity> groupMatches;
        if (trimmed.isEmpty()) {
            userMatches = userRepository.findByStatus(UserStatus.ACTIVE, PageRequest.of(0, cappedLimit)).getContent();
            groupMatches = groupRepository.findAll(PageRequest.of(0, cappedLimit)).getContent();
        } else {
            userMatches = userRepository
                    .findByStatusAndFullNameContainingIgnoreCaseOrStatusAndEmailContainingIgnoreCaseOrderByFullNameAsc(
                            UserStatus.ACTIVE,
                            trimmed,
                            UserStatus.ACTIVE,
                            trimmed)
                    .stream()
                    .limit(cappedLimit)
                    .toList();
            groupMatches = groupRepository.findByNameContainingIgnoreCase(trimmed, PageRequest.of(0, cappedLimit))
                    .getContent();
        }

        List<ApproverCandidate> candidates = new java.util.ArrayList<>();
        userMatches.forEach(user -> {
            Set<String> roleNames = user.getRoles().stream()
                    .map(io.audita.infrastructure.persistence.entity.RoleEntity::getName)
                    .collect(Collectors.toSet());
            if (roleNames.stream().anyMatch(r -> ROLE_AUDITOR.equalsIgnoreCase(r))) {
                return;
            }
            String displayRole = roleNames.stream().findFirst().orElse(null);
            candidates.add(new ApproverCandidate(
                    user.getId(),
                    "USER",
                    user.getFullName(),
                    user.getEmail(),
                    displayRole));
        });
        groupMatches.forEach(group -> candidates.add(new ApproverCandidate(
                group.getId(),
                "GROUP",
                group.getName(),
                group.getDescription(),
                null)));
        return candidates;
    }

    public ChangeRequestEntity approve(UUID changeRequestId, UUID actorUserId) {
        return approve(changeRequestId, actorUserId, null);
    }

    public ChangeRequestEntity approve(UUID changeRequestId, UUID actorUserId, String comment) {
        log.info("CR approve: id={}, approver={}", changeRequestId, actorUserId);
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        ensurePendingApproval(changeRequest);

        CrApproverEntity approver = crApproverRepository.findByChangeRequestIdAndUserId(changeRequestId, actorUserId)
                .orElseThrow(() -> new DomainNotPermittedException("NOT_APPROVER",
                        "You are not an approver on this change request."));
        UserEntity actor = approver.getUser();
        assertCreatorSelfApprovalRule(changeRequest, actorUserId, actor);

        approver.approve(comment);
        evaluateApprovalClosureWithGroups(changeRequest);
        crApproverRepository.save(approver);
        ChangeRequestEntity updated = changeRequestRepository.save(changeRequest);
        metrics.increment("cr.approved");
        Map<String, Object> approvalPayload = new HashMap<>();
        approvalPayload.put(PAYLOAD_APPROVER_ID, approver.getId().toString());
        approvalPayload.put(PAYLOAD_STATUS, updated.getStatus().name());
        if (comment != null && !comment.isBlank()) {
            approvalPayload.put("comment", comment.trim());
        }
        logActivity(updated, actor, "CR_APPROVED", approvalPayload);
        auditLogService.log("CR_APPROVED", ENTITY_CHANGE_REQUEST, updated.getId(),
                actorUserId, actor.getEmail(),
                Map.of(PAYLOAD_APPROVER_ID, approver.getId().toString(), PAYLOAD_STATUS, updated.getStatus().name()),
                RequestContext.getCurrentIp());
        if (updated.getCreatedBy() != null) {
            notificationService.createAndPush(updated.getCreatedBy().getId(), NOTIFICATION_APPROVAL_DECIDED,
                    actor.getFullName() + " approved " + updated.getTitle(),
                    "The change request has been approved.",
                    CR_LINK_PREFIX + updated.getId());
            emailService.sendApprovalDecisionEmail(updated.getCreatedBy().getEmail(),
                    updated.getCreatedBy().getFullName(), updated.getTitle(),
                    updated.getId().toString(), "approved", actor.getFullName());
        }
        initializeCreator(updated);
        return updated;
    }

    public ChangeRequestEntity reject(UUID changeRequestId, UUID actorUserId, String reason) {
        log.info("CR reject: id={}, approver={}", changeRequestId, actorUserId);
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        ensurePendingApproval(changeRequest);

        CrApproverEntity approver = crApproverRepository.findByChangeRequestIdAndUserId(changeRequestId, actorUserId)
                .orElseThrow(() -> new DomainNotPermittedException("NOT_APPROVER",
                        "You are not an approver on this change request."));
        UserEntity actor = approver.getUser();
        assertCreatorSelfApprovalRule(changeRequest, actorUserId, actor);

        approver.reject(reason);
        evaluateApprovalClosureWithGroups(changeRequest);
        crApproverRepository.save(approver);
        ChangeRequestEntity updated = changeRequestRepository.save(changeRequest);
        metrics.increment("cr.rejected");
        Map<String, Object> rejectionPayload = new HashMap<>();
        rejectionPayload.put(PAYLOAD_APPROVER_ID, approver.getId().toString());
        rejectionPayload.put(PAYLOAD_STATUS, updated.getStatus().name());
        if (reason != null && !reason.isBlank()) {
            rejectionPayload.put("reason", reason.trim());
        }
        logActivity(updated, actor, "CR_REJECTED", rejectionPayload);
        auditLogService.log("CR_REJECTED", ENTITY_CHANGE_REQUEST, updated.getId(),
                actorUserId, actor.getEmail(),
                rejectionPayload,
                RequestContext.getCurrentIp());
        if (updated.getCreatedBy() != null) {
            notificationService.createAndPush(updated.getCreatedBy().getId(), NOTIFICATION_APPROVAL_DECIDED,
                    actor.getFullName() + " rejected " + updated.getTitle(),
                    "The change request has been rejected. Reason: " + (reason != null ? reason : "No reason provided"),
                    CR_LINK_PREFIX + updated.getId());
            emailService.sendApprovalDecisionEmail(updated.getCreatedBy().getEmail(),
                    updated.getCreatedBy().getFullName(), updated.getTitle(),
                    updated.getId().toString(), "rejected", actor.getFullName());
        }
        initializeCreator(updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public List<ActivityStreamEntity> listActivity(UUID changeRequestId) {
        getById(changeRequestId);
        List<ActivityStreamEntity> activityEntries = activityStreamRepository
                .findByChangeRequestIdOrderByCreatedAtDesc(changeRequestId);
        activityEntries.forEach(this::initializeActivityActor);
        return activityEntries;
    }

    @Transactional(readOnly = true)
    public List<AttachmentEntity> listAttachments(UUID changeRequestId) {
        getById(changeRequestId);
        List<AttachmentEntity> attachments = attachmentRepository
                .findByChangeRequestIdOrderByCreatedAtDesc(changeRequestId);
        attachments.forEach(this::initializeAttachmentUploader);
        return attachments;
    }

    @Transactional(readOnly = true)
    public AttachmentDownload downloadAttachment(UUID changeRequestId, UUID attachmentId) {
        // Confirm the CR exists (applies draft-visibility check via getById).
        getById(changeRequestId);
        AttachmentEntity attachment = attachmentRepository
                .findByIdAndChangeRequestId(attachmentId, changeRequestId)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Attachment not found."));

        Path filePath = Path.of(attachment.getStoragePath());
        if (!Files.exists(filePath)) {
            throw new DomainNotPermittedException("FILE_MISSING", "Attachment file is no longer available.");
        }

        try {
            return new AttachmentDownload(
                    Files.newInputStream(filePath),
                    attachment.getFileName(),
                    attachment.getMimeType() != null ? attachment.getMimeType() : "application/octet-stream",
                    attachment.getSizeBytes());
        } catch (IOException _) {
            throw new DomainNotPermittedException("DOWNLOAD_FAILED", "Could not read attachment file.");
        }
    }

    public AttachmentEntity uploadAttachment(UUID changeRequestId,
            UUID uploaderId,
            String uploaderRole,
            MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainNotPermittedException("EMPTY_FILE", "Attachment file is required.");
        }
        if (file.getSize() > maxUploadSizeBytes) {
            throw new DomainNotPermittedException("FILE_TOO_LARGE", "Attachment exceeds maximum allowed size.");
        }

        ChangeRequestEntity changeRequest = getById(changeRequestId, uploaderId, uploaderRole);
        assertNotCompleted(changeRequest);

        String mimeType = file.getContentType();
        if (!isAllowedMimeType(mimeType)) {
            throw new DomainNotPermittedException("INVALID_FILE_TYPE", "Attachment file type is not allowed.");
        }
        String originalName = file.getOriginalFilename();
        if (!isExtensionAllowed(originalName, mimeType)) {
            throw new DomainNotPermittedException("INVALID_FILE_TYPE",
                    "File extension does not match the declared content type.");
        }
        if (!isSignatureValid(file, mimeType)) {
            throw new DomainNotPermittedException("INVALID_FILE_CONTENT",
                    "Attachment content does not match file type.");
        }

        UserEntity uploader = userRepository.findById(uploaderId)
                .orElseThrow(() -> new DomainNotPermittedException(ERROR_NOT_FOUND, "Uploader not found."));

        String tenant = TenantContext.getCurrentTenant();
        String safeOriginalName = file.getOriginalFilename() == null ? "attachment.bin" : file.getOriginalFilename();
        // UUID prefix prevents collisions; normalizeFileName produces a lowercase,
        // hyphenated, filesystem-safe name.
        String storedName = UUID.randomUUID() + "-" + normalizeFileName(safeOriginalName);

        Path storageDir = Path.of(storageBasePath, tenant == null ? "public" : tenant, changeRequestId.toString())
                .toAbsolutePath().normalize();
        Path outputPath = storageDir.resolve(storedName).normalize();
        // Defense-in-depth: confirm the resolved path is still inside the storage
        // directory.
        if (!outputPath.startsWith(storageDir)) {
            throw new DomainNotPermittedException("INVALID_FILE_PATH", "Invalid file path.");
        }

        try {
            Files.createDirectories(storageDir);
            Files.copy(file.getInputStream(), outputPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Upload failed: {}", e.getMessage());
            throw new DomainNotPermittedException("UPLOAD_FAILED", "Could not persist uploaded file.");
        }

        AttachmentEntity attachment = new AttachmentEntity(
                changeRequest,
                uploader,
                safeOriginalName,
                mimeType,
                file.getSize(),
                outputPath.toString());
        AttachmentEntity saved = attachmentRepository.save(attachment);
        logActivity(changeRequest, uploader, "CR_ATTACHMENT_UPLOADED", Map.of(
                "attachmentId", saved.getId().toString(),
                "fileName", safeOriginalName));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ChangeRequestCustomFieldEntity> listCustomFields(UUID changeRequestId) {
        getById(changeRequestId);
        return customFieldRepository.findByIdChangeRequestId(changeRequestId);
    }

    public List<ChangeRequestCustomFieldEntity> upsertCustomFields(UUID changeRequestId,
            List<FieldValue> fields,
            UUID actorUserId,
            String actorRole) {
        ChangeRequestEntity changeRequest = getById(changeRequestId);
        assertCanMutate(changeRequest, actorUserId, actorRole);
        assertNotCompleted(changeRequest);

        for (FieldValue fv : fields) {
            CustomFieldDefinitionEntity def = customFieldDefinitionRepository.findById(fv.fieldId())
                    .orElseThrow(() -> new NotFoundException("Custom field definition", fv.fieldId()));

            String raw = fv.value();
            boolean blank = raw == null || raw.isBlank();

            if (def.isRequired() && blank) {
                throw new InvalidRequestException("INVALID_INPUT",
                        "'" + def.getLabel() + "' is required.");
            }

            if (blank) {
                continue;
            }

            if ("NUMBER".equalsIgnoreCase(def.getFieldType())) {
                validateNumberValue(def, raw);
            }
        }

        customFieldRepository.deleteByIdChangeRequestId(changeRequestId);

        List<ChangeRequestCustomFieldEntity> newRows = fields.stream()
                .map(f -> new ChangeRequestCustomFieldEntity(changeRequest, f.fieldId(), f.value()))
                .toList();
        List<ChangeRequestCustomFieldEntity> saved = customFieldRepository.saveAll(newRows);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put(PAYLOAD_COUNT, saved.size());
        logActivity(changeRequest, changeRequest.getCreatedBy(), "CR_CUSTOM_FIELDS_UPDATED", payload);
        return saved;
    }

    private void validateNumberValue(CustomFieldDefinitionEntity def, String raw) {
        BigDecimal value;
        try {
            value = new BigDecimal(raw);
        } catch (NumberFormatException e) {
            throw new InvalidRequestException("INVALID_INPUT",
                    "Value for '" + def.getLabel() + "' must be a valid number.");
        }

        if (value.stripTrailingZeros().scale() > 2) {
            throw new InvalidRequestException("INVALID_INPUT",
                    "Value for '" + def.getLabel() + "' must have at most 2 decimal places.");
        }

        if (def.getMinValue() != null && value.compareTo(def.getMinValue()) < 0) {
            throw new InvalidRequestException("INVALID_INPUT",
                    "Value for '" + def.getLabel() + "' must be at least "
                            + def.getMinValue().stripTrailingZeros().toPlainString() + ".");
        }

        if (def.getMaxValue() != null && value.compareTo(def.getMaxValue()) > 0) {
            throw new InvalidRequestException("INVALID_INPUT",
                    "Value for '" + def.getLabel() + "' must be at most "
                            + def.getMaxValue().stripTrailingZeros().toPlainString() + ".");
        }
    }

    public record FieldValue(UUID fieldId, String value) {
    }

    public record CreateRequest(String title,
            String description,
            Priority priority,
            OffsetDateTime scheduledStart,
            OffsetDateTime scheduledEnd,
            List<String> affectedSystems,
            UUID createdById,
            UUID requestDepartmentId,
            UUID destinationDepartmentId,
            UUID requestGroupId,
            UUID destinationGroupId) {
    }

    public record UpdateRequest(UUID id,
            String title,
            String description,
            Priority priority,
            OffsetDateTime scheduledStart,
            OffsetDateTime scheduledEnd,
            boolean scheduledStartProvided,
            boolean scheduledEndProvided,
            List<String> affectedSystems,
            UUID actorUserId,
            String actorRole,
            UUID requestDepartmentId,
            UUID destinationDepartmentId,
            UUID requestGroupId,
            UUID destinationGroupId) {
    }

    private void ensurePendingApproval(ChangeRequestEntity changeRequest) {
        if (changeRequest.getStatus() != ChangeRequestStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "Approver actions are allowed only in PENDING_APPROVAL state.");
        }
    }

    private void ensureDefaultApprovers(ChangeRequestEntity changeRequest) {
        UUID changeRequestId = changeRequest.getId();
        List<UUID> configuredUserIds = resolveUuidListSetting(WORKFLOW_DEFAULT_APPROVER_USER_IDS_KEY);
        List<UUID> configuredGroupIds = resolveUuidListSetting(WORKFLOW_DEFAULT_APPROVER_GROUP_IDS_KEY);

        if (configuredUserIds.isEmpty() && configuredGroupIds.isEmpty()) {
            return;
        }

        List<CrApproverEntity> existingApprovers = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(changeRequestId);
        Map<UUID, CrApproverEntity> existingByUserId = existingApprovers.stream()
                .collect(java.util.stream.Collectors.toMap(
                        approver -> approver.getUser().getId(),
                        approver -> approver,
                        (left, ignored) -> left,
                        LinkedHashMap::new));

        List<UserEntity> usersFromSettings = configuredUserIds.isEmpty()
                ? List.of()
                : userRepository.findByIdInAndStatusOrderByFullNameAsc(configuredUserIds, UserStatus.ACTIVE);
        List<UserEntity> usersFromGroups = configuredGroupIds.isEmpty()
                ? List.of()
                : groupMemberRepository.findDistinctUsersByGroupIdInAndUserStatus(configuredGroupIds,
                        UserStatus.ACTIVE);

        Map<UUID, UserEntity> eligibleUsersById = new LinkedHashMap<>();
        usersFromSettings.forEach(user -> eligibleUsersById.put(user.getId(), user));
        usersFromGroups.forEach(user -> eligibleUsersById.put(user.getId(), user));
        List<UserEntity> eligibleUsers = eligibleUsersById.values().stream()
                .sorted(java.util.Comparator.comparing(UserEntity::getFullName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        int nextPosition = existingApprovers.size() + 1;
        List<CrApproverEntity> newApprovers = new java.util.ArrayList<>();
        for (UserEntity user : eligibleUsers) {
            if (existingByUserId.containsKey(user.getId())) {
                continue;
            }

            CrApproverEntity approver = new CrApproverEntity(
                    changeRequest,
                    user,
                    nextPosition++);
            newApprovers.add(approver);
        }

        if (newApprovers.isEmpty()) {
            return;
        }

        crApproverRepository.saveAll(newApprovers);
        logActivity(changeRequest, changeRequest.getCreatedBy(), "CR_APPROVERS_AUTO_ADDED", Map.of(
                PAYLOAD_COUNT, newApprovers.size(),
                PAYLOAD_STATUS, changeRequest.getStatus().name()));
    }

    private void ensureDefaultWatchers(ChangeRequestEntity changeRequest) {
        UUID changeRequestId = changeRequest.getId();
        List<UUID> configuredUserIds = resolveUuidListSetting(WORKFLOW_DEFAULT_WATCHER_USER_IDS_KEY);
        List<UUID> configuredGroupIds = resolveUuidListSetting(WORKFLOW_DEFAULT_WATCHER_GROUP_IDS_KEY);

        if (configuredUserIds.isEmpty() && configuredGroupIds.isEmpty()) {
            return;
        }

        Set<UUID> existingWatcherUserIds = crWatcherRepository.findByChangeRequestId(changeRequestId).stream()
                .map(watcher -> watcher.getUser().getId())
                .collect(Collectors.toSet());
        Set<UUID> existingApproverUserIds = crApproverRepository
                .findByChangeRequestIdOrderByPositionAsc(changeRequestId)
                .stream()
                .map(approver -> approver.getUser().getId())
                .collect(Collectors.toSet());

        List<UserEntity> requestedUsers = resolveActiveWatcherUsers(configuredUserIds, configuredGroupIds);

        List<CrWatcherEntity> newWatchers = new ArrayList<>();
        for (UserEntity user : requestedUsers) {
            UUID userId = user.getId();
            boolean shouldSkip = existingWatcherUserIds.contains(userId)
                    || existingApproverUserIds.contains(userId)
                    || isAuditor(user);
            if (shouldSkip) {
                continue;
            }

            newWatchers.add(new CrWatcherEntity(changeRequest, user));
        }

        if (newWatchers.isEmpty()) {
            return;
        }

        crWatcherRepository.saveAll(newWatchers);
        logActivity(changeRequest, changeRequest.getCreatedBy(), "CR_WATCHERS_AUTO_ADDED", Map.of(
                PAYLOAD_COUNT, newWatchers.size(),
                PAYLOAD_STATUS, changeRequest.getStatus().name()));
    }

    private List<UserEntity> resolveActiveWatcherUsers(List<UUID> userIds, List<UUID> groupIds) {
        List<UUID> safeUserIds = userIds == null ? List.of() : userIds;
        List<UUID> safeGroupIds = groupIds == null ? List.of() : groupIds;

        List<UserEntity> usersFromSettings = safeUserIds.isEmpty()
                ? List.of()
                : userRepository.findByIdInAndStatusOrderByFullNameAsc(safeUserIds, UserStatus.ACTIVE);
        List<UserEntity> usersFromGroups = safeGroupIds.isEmpty()
                ? List.of()
                : groupMemberRepository.findDistinctUsersByGroupIdInAndUserStatus(safeGroupIds, UserStatus.ACTIVE);

        Map<UUID, UserEntity> usersById = new LinkedHashMap<>();
        usersFromSettings.forEach(user -> usersById.put(user.getId(), user));
        usersFromGroups.forEach(user -> usersById.put(user.getId(), user));

        return usersById.values().stream()
                .sorted(Comparator.comparing(UserEntity::getFullName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private List<UUID> resolveUuidListSetting(String key) {
        return orgSettingRepository.findById(key)
                .map(setting -> setting.getValue() == null ? "" : setting.getValue())
                .stream()
                .flatMap(value -> java.util.Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(v -> !v.isEmpty())
                .map(UUID::fromString)
                .distinct()
                .toList();
    }

    public record ApproverCandidate(UUID id, String kind, String label, String secondary, String role) {
    }

    private void logActivity(ChangeRequestEntity changeRequest,
            UserEntity actor,
            String actionType,
            Map<String, Object> payload) {
        activityStreamRepository.save(new ActivityStreamEntity(changeRequest, actor, actionType, payload));
    }

    private void initializeCreator(ChangeRequestEntity changeRequest) {
        if (changeRequest.getCreatedBy() != null) {
            changeRequest.getCreatedBy().getEmail();
        }
    }

    /**
     * Evaluates approval closure with group-awareness.
     * A group is approved when ANY of its members has a direct APPROVED approver
     * row.
     * A group is rejected when ANY of its members has a direct REJECTED approver
     * row.
     */
    private void evaluateApprovalClosureWithGroups(ChangeRequestEntity changeRequest) {
        List<CrApproverGroupEntity> approverGroups = crApproverGroupRepository
                .findByChangeRequestId(changeRequest.getId());
        boolean allGroupsApproved = true;
        boolean anyGroupRejected = false;
        for (CrApproverGroupEntity ag : approverGroups) {
            GroupApprovalResult result = evaluateGroupApproval(changeRequest, ag);
            if (!result.approved()) {
                allGroupsApproved = false;
            }
            if (result.rejected()) {
                anyGroupRejected = true;
            }
        }
        changeRequest.evaluateApprovalClosure(allGroupsApproved, anyGroupRejected);
    }

    private GroupApprovalResult evaluateGroupApproval(ChangeRequestEntity changeRequest, CrApproverGroupEntity ag) {
        List<UserEntity> groupMembers = groupMemberRepository
                .findDistinctUsersByGroupIdInAndUserStatus(
                        List.of(ag.getGroup().getId()), UserStatus.ACTIVE);
        boolean groupHasApproval = false;
        boolean groupHasRejection = false;
        for (UserEntity member : groupMembers) {
            var directApprover = crApproverRepository.findByChangeRequestIdAndUserId(
                    changeRequest.getId(), member.getId());
            if (directApprover.isPresent()) {
                if (directApprover.get().getStatus() == ApproverStatus.APPROVED) {
                    groupHasApproval = true;
                }
                if (directApprover.get().getStatus() == ApproverStatus.REJECTED) {
                    groupHasRejection = true;
                }
            }
        }
        return new GroupApprovalResult(groupHasApproval, groupHasRejection);
    }

    private record GroupApprovalResult(boolean approved, boolean rejected) {
    }

    private void initializeActivityActor(ActivityStreamEntity activityStream) {
        UserEntity actor = activityStream.getActor();
        if (actor != null) {
            actor.getEmail();
            actor.getFullName();
        }
    }

    private void initializeAttachmentUploader(AttachmentEntity attachment) {
        UserEntity uploader = attachment.getUploader();
        if (uploader != null) {
            uploader.getId();
            uploader.getFullName();
        }
    }

    private void assertNotCompleted(ChangeRequestEntity changeRequest) {
        if (changeRequest.getCompletionStatus() == CompletionStatus.COMPLETED) {
            throw new InvalidStateTransitionException("REQUEST_COMPLETED",
                    "This request is completed and read-only.");
        }
    }

    private void assertCanMutate(ChangeRequestEntity changeRequest, UUID actorUserId, Set<String> actorPermissions) {
        if (actorPermissions != null && actorPermissions.contains(PERMISSION_CR_VIEW_ALL)) {
            return;
        }
        UserEntity createdBy = changeRequest.getCreatedBy();
        if (createdBy == null || !createdBy.getId().equals(actorUserId)) {
            log.warn("Permission denied: actor {} cannot mutate CR {} (owner={})",
                    actorUserId, changeRequest.getId(),
                    createdBy != null ? createdBy.getId() : null);
            throw new DomainNotPermittedException("FORBIDDEN", "You are not allowed to modify this change request.");
        }
    }

    private void assertCanMutate(ChangeRequestEntity changeRequest, UUID actorUserId, String actorRole) {
        Set<String> perms = new HashSet<>();
        if (actorRole != null && ELEVATED_ROLES.contains(actorRole.toUpperCase())) {
            perms.add(PERMISSION_CR_VIEW_ALL);
        }
        assertCanMutate(changeRequest, actorUserId, perms);
    }

    private void assertCreatorSelfApprovalRule(ChangeRequestEntity changeRequest, UUID actorUserId, UserEntity actor) {
        UserEntity createdBy = changeRequest.getCreatedBy();
        if (createdBy == null || !createdBy.getId().equals(actorUserId)) {
            return;
        }
        if (isElevatedActor(actor)) {
            return;
        }
        throw new DomainNotPermittedException("REQUESTER_SELF_APPROVAL_FORBIDDEN",
                "The request creator cannot approve or reject their own change request.");
    }

    private boolean isElevatedActor(UserEntity actor) {
        if (actor == null) {
            return false;
        }
        if (actor.getRole() != null && ELEVATED_ROLES.contains(actor.getRole().getName().toUpperCase())) {
            return true;
        }
        return actor.getRoles().stream()
                .map(role -> role.getName() == null ? "" : role.getName().toUpperCase())
                .anyMatch(ELEVATED_ROLES::contains);
    }

    private boolean hasGlobalViewAccess(Set<String> viewerPermissions) {
        return viewerPermissions != null && viewerPermissions.contains(PERMISSION_CR_VIEW_ALL);
    }

    private boolean hasGlobalViewAccess(String viewerRole) {
        String normalizedRole = viewerRole == null ? "" : viewerRole.toUpperCase();
        return GLOBAL_VIEW_ROLES.contains(normalizedRole);
    }

    private void assertApproverManagementAllowed(ChangeRequestEntity changeRequest) {
        ChangeRequestStatus status = changeRequest.getStatus();
        if (status != ChangeRequestStatus.DRAFT && status != ChangeRequestStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException("APPROVER_MUTATION_CLOSED",
                    "Approvers can only be modified while the change request is in DRAFT or PENDING_APPROVAL.");
        }
    }

    private void assertWatcherManagementAllowed(ChangeRequestEntity changeRequest) {
        ChangeRequestStatus status = changeRequest.getStatus();
        if (status == ChangeRequestStatus.REJECTED || status == ChangeRequestStatus.CANCELLED) {
            throw new InvalidStateTransitionException("WATCHER_MUTATION_CLOSED",
                    "Watchers cannot be modified on a rejected or cancelled request.");
        }
    }

    private String resolveActorEmail(UUID actorUserId) {
        if (actorUserId == null) {
            return null;
        }
        return userRepository.findById(actorUserId)
                .map(UserEntity::getEmail)
                .orElse(null);
    }

    private boolean isViewerAllowed(ChangeRequestEntity changeRequest, UUID viewerId) {
        UserEntity createdBy = changeRequest.getCreatedBy();
        if (createdBy != null && createdBy.getId().equals(viewerId)) {
            return true;
        }
        if (crApproverRepository.findByChangeRequestIdAndUserId(changeRequest.getId(), viewerId).isPresent()) {
            return true;
        }
        if (crWatcherRepository.existsByChangeRequestIdAndUserId(changeRequest.getId(), viewerId)) {
            return true;
        }
        // Check group-level participation: is the viewer a member of any approver or
        // watcher group?
        List<UUID> approverGroupIds = crApproverGroupRepository.findGroupIdsByChangeRequestId(changeRequest.getId());
        if (!approverGroupIds.isEmpty()
                && groupMemberRepository.existsByGroupIdInAndUserId(approverGroupIds, viewerId)) {
            return true;
        }
        List<UUID> watcherGroupIds = crWatcherGroupRepository.findGroupIdsByChangeRequestId(changeRequest.getId());
        return !watcherGroupIds.isEmpty()
                && groupMemberRepository.existsByGroupIdInAndUserId(watcherGroupIds, viewerId);
    }

    private boolean isAuditor(UserEntity user) {
        return user.getRoles().stream().anyMatch(r -> ROLE_AUDITOR.equalsIgnoreCase(r.getName()));
    }

    private boolean isAllowedMimeType(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return false;
        }
        return java.util.Arrays.stream(allowedMimeTypes.split(","))
                .map(String::trim)
                .anyMatch(allowed -> allowed.equalsIgnoreCase(mimeType));
    }

    /**
     * Cross-checks the file's extension against its declared MIME type.
     * Prevents spoofing a DOCX as a PDF, or embedding a script with a .png
     * extension.
     */
    private boolean isExtensionAllowed(String fileName, String mimeType) {
        if (fileName == null || mimeType == null) {
            return false;
        }
        String lower = fileName.toLowerCase();
        return switch (mimeType.toLowerCase()) {
            case "image/png" -> lower.endsWith(".png");
            case "image/jpeg" -> lower.endsWith(".jpg") || lower.endsWith(".jpeg");
            case "application/pdf" -> lower.endsWith(".pdf");
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> lower.endsWith(".docx");
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> lower.endsWith(".xlsx");
            default -> false;
        };
    }

    private boolean isSignatureValid(MultipartFile file, String mimeType) {
        if (mimeType == null) {
            return false;
        }
        try (InputStream inputStream = file.getInputStream()) {
            byte[] header = inputStream.readNBytes(8);
            if (mimeType.equalsIgnoreCase("application/pdf")) {
                // %PDF
                return startsWith(header, new byte[] { 0x25, 0x50, 0x44, 0x46 });
            }
            if (mimeType.equalsIgnoreCase("image/png")) {
                // \x89PNG
                return startsWith(header, new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47 });
            }
            if (mimeType.equalsIgnoreCase("image/jpeg")) {
                // FF D8 FF
                return startsWith(header, new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF });
            }
            // DOCX and XLSX are Office Open XML — both are ZIP archives (PK\x03\x04).
            // Extension + MIME type validation (above) distinguishes them from plain ZIPs.
            if (mimeType.equalsIgnoreCase("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                    || mimeType.equalsIgnoreCase("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) {
                return startsWith(header, new byte[] { 0x50, 0x4B, 0x03, 0x04 });
            }
            return false;
        } catch (IOException _) {
            return false;
        }
    }

    private boolean startsWith(byte[] data, byte[] signature) {
        if (data.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (data[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Produces a filesystem-safe, lowercase filename for on-disk storage.
     * The original name is preserved separately for display and download.
     * Rules: stem lowercased; any run of non-alphanumeric chars → single hyphen;
     * leading/trailing hyphens stripped; extension lowercased and preserved.
     * Example: "Network Diagram - Acme Inc.DOCX" → "network-diagram-acme-inc.docx"
     */
    private String normalizeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "attachment";
        }
        int dotIndex = originalName.lastIndexOf('.');
        String stem = dotIndex > 0 ? originalName.substring(0, dotIndex) : originalName;
        String ext = dotIndex > 0 ? originalName.substring(dotIndex).toLowerCase() : "";
        String normalizedStem = normalizeFileStem(stem);
        if (normalizedStem.isEmpty()) {
            normalizedStem = "attachment";
        }
        return normalizedStem + ext;
    }

    private String normalizeFileStem(String stem) {
        StringBuilder normalized = new StringBuilder(stem.length());
        boolean previousWasHyphen = false;

        for (int index = 0; index < stem.length(); index++) {
            char character = Character.toLowerCase(stem.charAt(index));
            if (character >= 'a' && character <= 'z' || character >= '0' && character <= '9') {
                normalized.append(character);
                previousWasHyphen = false;
            } else if (!previousWasHyphen && !normalized.isEmpty()) {
                normalized.append('-');
                previousWasHyphen = true;
            }
        }

        int length = normalized.length();
        if (length > 0 && normalized.charAt(length - 1) == '-') {
            normalized.setLength(length - 1);
        }

        return normalized.toString();
    }

    private String[] normalizeAffectedSystems(List<String> affectedSystems) {
        if (affectedSystems == null || affectedSystems.isEmpty()) {
            return new String[0];
        }
        return affectedSystems.stream()
                .filter(s -> s != null && !s.isBlank())
                .toArray(String[]::new);
    }

    private String sanitizeRichText(String html) {
        return htmlSanitizer.sanitize(html);
    }

    private String generateDisplayId() {
        String prefix = orgSettingRepository.findById(REQUEST_ID_PREFIX_KEY)
                .map(OrgSettingEntity::getValue)
                .orElse("RQ");
        long sequence = orgSettingRepository.findById(REQUEST_ID_SEQUENCE_KEY)
                .map(s -> {
                    String v = s.getValue();
                    if (v == null || v.isBlank())
                        return 0L;
                    try {
                        return Long.parseLong(v.trim());
                    } catch (NumberFormatException e) {
                        return 0L;
                    }
                })
                .orElse(0L);
        long next = sequence + 1;
        orgSettingRepository.save(new OrgSettingEntity(REQUEST_ID_SEQUENCE_KEY, Long.toString(next)));
        return prefix + "-" + String.format("%06d", next);
    }
}
