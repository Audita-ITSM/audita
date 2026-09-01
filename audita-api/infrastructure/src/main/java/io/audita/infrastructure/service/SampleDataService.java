package io.audita.infrastructure.service;

import io.audita.application.port.SampleDataPort;
import io.audita.domain.model.*;
import io.audita.infrastructure.persistence.entity.*;
import io.audita.infrastructure.persistence.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@Transactional
public class SampleDataService implements SampleDataPort {

        private static final Logger log = LoggerFactory.getLogger(SampleDataService.class);
        private static final String SAMPLE_DATA_IMPORTED_KEY = "sample_data.imported";
        private static final String SAMPLE_DATA_DEFAULT_PASSWORD = "Password@2026";

        // --- User key constants ---
        private static final String KEY_SARAH_CHEN = "sarah_chen";
        private static final String KEY_JAMES_WILSON = "james_wilson";
        private static final String KEY_MARIA_GARCIA = "maria_garcia";
        private static final String KEY_DAVID_KIM = "david_kim";
        private static final String KEY_ROBERT_JOHNSON = "robert_johnson";
        private static final String KEY_LISA_PATEL = "lisa_patel";
        private static final String KEY_ALEX_THOMPSON = "alex_thompson";
        private static final String KEY_PRIYA_SHARMA = "priya_sharma";

        // --- Group key constants ---
        private static final String KEY_INFRASTRUCTURE = "infrastructure";
        private static final String KEY_SECURITY = "security";
        private static final String KEY_DEVELOPMENT = "development";

        // --- Affected system tag constants (shared with map keys above) ---
        private static final String KEY_PRODUCTION = "production";
        private static final String KEY_DATABASE = "database";
        private static final String KEY_NETWORKING = "networking";

        // --- Change request key constants ---
        private static final String KEY_PG_UPGRADE = "pg_upgrade";
        private static final String KEY_PAYMENT_V2 = "payment_v2";
        private static final String KEY_K8S_MIGRATION = "k8s_migration";
        private static final String KEY_KAFKA_UPGRADE = "kafka_upgrade";
        private static final String KEY_BLUE_GREEN = "blue_green";
        private static final String KEY_SPRING_CVE = "spring_cve";
        private static final String KEY_MONITORING = "monitoring";
        private static final String KEY_FIREWALL = "firewall";
        private static final String KEY_LB_UPGRADE = "lb_upgrade";
        private static final String KEY_ENCRYPTION_AT_REST = "encryption_at_rest";

        // --- Activity type constants ---
        private static final String ACT_CREATED = "created";
        private static final String ACT_SUBMITTED = "submitted";
        private static final String ACT_APPROVED = "approved";

        // --- Notification type constants ---
        private static final String NOTIF_APPROVAL_REQUEST = "APPROVAL_REQUEST";
        private static final String NOTIF_TITLE_APPROVAL = "Change Request Requires Your Approval";

        // --- Other constants ---
        private static final String CR_LINK_PREFIX = "/change-requests/";
        private static final String FIELD_PRODUCTION = "Production";
        private static final String VAL_FALSE = "false";
        private static final String VAL_TRUE = "true";
        private static final String PAYLOAD_TITLE = "title";

        private final UserRepository userRepository;
        private final RoleRepository roleRepository;
        private final GroupRepository groupRepository;
        private final GroupMemberRepository groupMemberRepository;
        private final CustomFieldDefinitionRepository customFieldDefinitionRepository;
        private final ChangeRequestRepository changeRequestRepository;
        private final CrApproverRepository crApproverRepository;
        private final CrWatcherRepository crWatcherRepository;
        private final CommentRepository commentRepository;
        private final CommentMentionRepository commentMentionRepository;
        private final ActivityStreamRepository activityStreamRepository;
        private final NotificationRepository notificationRepository;
        private final AttachmentRepository attachmentRepository;
        private final ChangeRequestCustomFieldRepository changeRequestCustomFieldRepository;
        private final OrgSettingRepository orgSettingRepository;
        private final PasswordEncoder passwordEncoder;

        public SampleDataService(UserRepository userRepository,
                        RoleRepository roleRepository,
                        GroupRepository groupRepository,
                        GroupMemberRepository groupMemberRepository,
                        CustomFieldDefinitionRepository customFieldDefinitionRepository,
                        ChangeRequestRepository changeRequestRepository,
                        CrApproverRepository crApproverRepository,
                        CrWatcherRepository crWatcherRepository,
                        CommentRepository commentRepository,
                        CommentMentionRepository commentMentionRepository,
                        ActivityStreamRepository activityStreamRepository,
                        NotificationRepository notificationRepository,
                        AttachmentRepository attachmentRepository,
                        ChangeRequestCustomFieldRepository changeRequestCustomFieldRepository,
                        OrgSettingRepository orgSettingRepository,
                        PasswordEncoder passwordEncoder) {
                this.userRepository = userRepository;
                this.roleRepository = roleRepository;
                this.groupRepository = groupRepository;
                this.groupMemberRepository = groupMemberRepository;
                this.customFieldDefinitionRepository = customFieldDefinitionRepository;
                this.changeRequestRepository = changeRequestRepository;
                this.crApproverRepository = crApproverRepository;
                this.crWatcherRepository = crWatcherRepository;
                this.commentRepository = commentRepository;
                this.commentMentionRepository = commentMentionRepository;
                this.activityStreamRepository = activityStreamRepository;
                this.notificationRepository = notificationRepository;
                this.attachmentRepository = attachmentRepository;
                this.changeRequestCustomFieldRepository = changeRequestCustomFieldRepository;
                this.orgSettingRepository = orgSettingRepository;
                this.passwordEncoder = passwordEncoder;
        }

        @Override
        @Transactional(readOnly = true)
        public boolean isSampleDataImported(String tenantSlug) {
                return orgSettingRepository.findById(SAMPLE_DATA_IMPORTED_KEY)
                                .map(e -> VAL_TRUE.equalsIgnoreCase(e.getValue()))
                                .orElse(false);
        }

        @Override
        public SampleDataSummary importSampleData(String tenantSlug) {
                if (isSampleDataImported(tenantSlug)) {
                        return currentSampleDataCounts("Sample data is already imported.");
                }

                String passwordHash = passwordEncoder.encode(SAMPLE_DATA_DEFAULT_PASSWORD);
                OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

                Map<String, UserEntity> sampleUsers = createSampleUsers(passwordHash);
                Map<String, GroupEntity> sampleGroups = createSampleGroups(sampleUsers);
                createSampleGroupMembers(sampleUsers, sampleGroups);
                Map<String, CustomFieldDefinitionEntity> sampleFields = createSampleCustomFields();
                Map<String, ChangeRequestEntity> sampleCRs = createSampleChangeRequests(sampleUsers, now);
                createSampleApprovers(sampleCRs, sampleUsers, now);
                createSampleWatchers(sampleCRs, sampleUsers);
                createSampleDeployments();
                createSampleCustomFieldValues(sampleCRs, sampleFields);
                createSampleComments(sampleCRs, sampleUsers);
                createSampleActivityStream(sampleCRs, sampleUsers);
                createSampleNotifications(sampleUsers, sampleCRs);
                createSampleAttachments(sampleCRs, sampleUsers);

                orgSettingRepository.save(new OrgSettingEntity(SAMPLE_DATA_IMPORTED_KEY, VAL_TRUE));

                log.info("Sample data imported for tenant: {}", tenantSlug);
                return new SampleDataSummary(
                                sampleUsers.size(),
                                sampleGroups.size(),
                                sampleCRs.size(),
                                (int) commentRepository.countByIsSampleTrue(),
                                sampleFields.size(),
                                "Sample data imported successfully. Default password for all users: Password@2026");
        }

        @Override
        public SampleDataSummary removeSampleData(String tenantSlug) {
                if (!isSampleDataImported(tenantSlug)) {
                        return new SampleDataSummary(0, 0, 0, 0, 0, "No sample data to remove.");
                }

                long usersCount = userRepository.countByIsSampleTrue();
                long groupsCount = groupRepository.countByIsSampleTrue();
                long crsCount = changeRequestRepository.countByIsSampleTrue();
                long commentsCount = commentRepository.countByIsSampleTrue();
                long cfCount = customFieldDefinitionRepository.countByIsSampleTrue();

                commentMentionRepository.deleteByIsSampleTrue();
                notificationRepository.deleteByIsSampleTrue();
                activityStreamRepository.deleteByIsSampleTrue();
                crApproverRepository.deleteByIsSampleTrue();
                crWatcherRepository.deleteByIsSampleTrue();
                changeRequestCustomFieldRepository.deleteByIsSampleTrue();
                commentRepository.deleteByIsSampleTrue();
                attachmentRepository.deleteByIsSampleTrue();
                changeRequestRepository.deleteByIsSampleTrue();
                customFieldDefinitionRepository.deleteByIsSampleTrue();
                groupMemberRepository.deleteByIsSampleTrue();
                groupRepository.deleteByIsSampleTrue();
                userRepository.deleteByIsSampleTrue();

                orgSettingRepository.deleteById(SAMPLE_DATA_IMPORTED_KEY);

                log.info("Sample data removed for tenant: {}", tenantSlug);
                return new SampleDataSummary(
                                (int) usersCount, (int) groupsCount, (int) crsCount,
                                (int) commentsCount, (int) cfCount,
                                "Sample data removed successfully.");
        }

        private SampleDataSummary currentSampleDataCounts(String message) {
                return new SampleDataSummary(
                                (int) userRepository.countByIsSampleTrue(),
                                (int) groupRepository.countByIsSampleTrue(),
                                (int) changeRequestRepository.countByIsSampleTrue(),
                                (int) commentRepository.countByIsSampleTrue(),
                                (int) customFieldDefinitionRepository.countByIsSampleTrue(),
                                message);
        }

        private Map<String, UserEntity> createSampleUsers(String passwordHash) {
                RoleEntity adminRole = roleRepository.findByName("Admin")
                                .orElseThrow(() -> new IllegalStateException("Admin role not found"));
                RoleEntity requesterRole = roleRepository.findByName("Requester")
                                .orElseThrow(() -> new IllegalStateException("Requester role not found"));
                RoleEntity auditorRole = roleRepository.findByName("Auditor")
                                .orElseThrow(() -> new IllegalStateException("Auditor role not found"));

                Map<String, UserEntity> users = new LinkedHashMap<>();
                users.put(KEY_SARAH_CHEN,
                                persistUser("support+sarahchen@upperloftcreations.com", "Sarah Chen", adminRole,
                                                passwordHash));
                users.put(KEY_JAMES_WILSON, persistUser("support+jameswilson@upperloftcreations.com", "James Wilson",
                                requesterRole, passwordHash));
                users.put(KEY_MARIA_GARCIA, persistUser("support+mariagarcia@upperloftcreations.com", "Maria Garcia",
                                requesterRole, passwordHash));
                users.put(KEY_DAVID_KIM, persistUser("support+davidkim@upperloftcreations.com", "David Kim",
                                requesterRole, passwordHash));
                users.put(KEY_ROBERT_JOHNSON, persistUser("support+robertjohnson@upperloftcreations.com",
                                "Robert Johnson", requesterRole, passwordHash));
                users.put(KEY_LISA_PATEL, persistUser("support+lisapatel@upperloftcreations.com", "Lisa Patel",
                                auditorRole, passwordHash));
                users.put(KEY_ALEX_THOMPSON, persistUser("support+alexthompson@upperloftcreations.com", "Alex Thompson",
                                requesterRole, passwordHash));
                users.put(KEY_PRIYA_SHARMA, persistUser("support+priyasharma@upperloftcreations.com", "Priya Sharma",
                                requesterRole, passwordHash));
                users.put("michael_nguyen", persistUser("support+michaelnguyen@upperloftcreations.com",
                                "Michael Nguyen", requesterRole, passwordHash));
                users.put("emily_lee", persistUser("support+emilylee@upperloftcreations.com", "Emily Lee",
                                requesterRole, passwordHash));
                users.put("john_doe", persistUser("support+johndoe@upperloftcreations.com", "John Doe", requesterRole,
                                passwordHash));
                users.put("jane_smith", persistUser("support+janesmith@upperloftcreations.com", "Jane Smith",
                                requesterRole, passwordHash));
                users.put("alice_johnson", persistUser("support+alicejohnson@upperloftcreations.com", "Alice Johnson",
                                requesterRole, passwordHash));
                users.put("bob_wilson", persistUser("support+bobwilson@upperloftcreations.com", "Bob Wilson",
                                requesterRole, passwordHash));
                users.put("charlie_brown", persistUser("support+charliebrown@upperloftcreations.com", "Charlie Brown",
                                requesterRole, passwordHash));
                users.put("diana_prince", persistUser("support+dianaprince@upperloftcreations.com", "Diana Prince",
                                requesterRole, passwordHash));
                users.put("evan_spencer", persistUser("support+evanspencer@upperloftcreations.com", "Evan Spencer",
                                requesterRole, passwordHash));
                return users;
        }

        private UserEntity persistUser(String email, String fullName, RoleEntity role, String passwordHash) {
                UserEntity user = new UserEntity(email, fullName);
                user.setRole(role);
                user.setRoles(new LinkedHashSet<>(List.of(role)));
                user.setPasswordHash(passwordHash);
                user.setStatus(UserStatus.ACTIVE);
                user.setSample(true);
                return userRepository.save(user);
        }

        private Map<String, GroupEntity> createSampleGroups(Map<String, UserEntity> users) {
                UserEntity sarah = users.get(KEY_SARAH_CHEN);
                Map<String, GroupEntity> groups = new LinkedHashMap<>();

                GroupEntity infraTeam = new GroupEntity("Infrastructure Team",
                                "Manages production infrastructure, deployments, and incident response", sarah);
                infraTeam.setSample(true);
                groups.put(KEY_INFRASTRUCTURE, groupRepository.save(infraTeam));

                GroupEntity securityBoard = new GroupEntity("Security Review Board",
                                "Reviews and approves security-related changes and policy updates", sarah);
                securityBoard.setSample(true);
                groups.put(KEY_SECURITY, groupRepository.save(securityBoard));

                GroupEntity devTeam = new GroupEntity("Development Team",
                                "Full-stack development team working on product features and bug fixes", sarah);
                devTeam.setSample(true);
                groups.put(KEY_DEVELOPMENT, groupRepository.save(devTeam));

                GroupEntity cab = new GroupEntity("Change Advisory Board",
                                "Cross-functional board overseeing all significant changes to production systems",
                                sarah);
                cab.setSample(true);
                groups.put("cab", groupRepository.save(cab));

                return groups;
        }

        private void createSampleGroupMembers(Map<String, UserEntity> users, Map<String, GroupEntity> groups) {
                addGroupMember(groups.get(KEY_INFRASTRUCTURE), users.get(KEY_DAVID_KIM));
                addGroupMember(groups.get(KEY_INFRASTRUCTURE), users.get(KEY_JAMES_WILSON));
                addGroupMember(groups.get(KEY_INFRASTRUCTURE), users.get(KEY_ALEX_THOMPSON));
                addGroupMember(groups.get(KEY_SECURITY), users.get(KEY_ROBERT_JOHNSON));
                addGroupMember(groups.get(KEY_SECURITY), users.get(KEY_LISA_PATEL));
                addGroupMember(groups.get(KEY_DEVELOPMENT), users.get(KEY_MARIA_GARCIA));
                addGroupMember(groups.get(KEY_DEVELOPMENT), users.get(KEY_ALEX_THOMPSON));
                addGroupMember(groups.get(KEY_DEVELOPMENT), users.get(KEY_PRIYA_SHARMA));
                addGroupMember(groups.get("cab"), users.get(KEY_SARAH_CHEN));
                addGroupMember(groups.get("cab"), users.get(KEY_DAVID_KIM));
                addGroupMember(groups.get("cab"), users.get(KEY_ROBERT_JOHNSON));
        }

        private void addGroupMember(GroupEntity group, UserEntity user) {
                GroupMemberEntity gm = new GroupMemberEntity(group, user);
                gm.setSample(true);
                groupMemberRepository.save(gm);
        }

        private Map<String, CustomFieldDefinitionEntity> createSampleCustomFields() {
                Map<String, CustomFieldDefinitionEntity> fields = new LinkedHashMap<>();
                int order = 1;

                CustomFieldDefinitionEntity f;
                f = new CustomFieldDefinitionEntity("Business Justification", "TEXT", List.of(), true, order++);
                f.setSample(true);
                fields.put("business_justification", customFieldDefinitionRepository.save(f));

                f = new CustomFieldDefinitionEntity("Risk Assessment Score", "NUMBER", List.of(),
                                false, order++, java.math.BigDecimal.ZERO, new java.math.BigDecimal("100"));
                f.setSample(true);
                fields.put("risk_score", customFieldDefinitionRepository.save(f));

                f = new CustomFieldDefinitionEntity("Target Implementation Date", "DATE", List.of(), false, order++);
                f.setSample(true);
                fields.put("target_date", customFieldDefinitionRepository.save(f));

                f = new CustomFieldDefinitionEntity("Deployment Environment", "DROPDOWN",
                                List.of(FIELD_PRODUCTION, "Staging", "Development", "QA"), false, order++);
                f.setSample(true);
                fields.put("deployment_env", customFieldDefinitionRepository.save(f));

                f = new CustomFieldDefinitionEntity("Requires Downtime", "CHECKBOX", List.of(), false, order);
                f.setSample(true);
                fields.put("requires_downtime", customFieldDefinitionRepository.save(f));

                return fields;
        }

        @SuppressWarnings("java:S2245")
        private Map<String, ChangeRequestEntity> createSampleChangeRequests(Map<String, UserEntity> users,
                        OffsetDateTime now) {
                UserEntity sarah = users.get(KEY_SARAH_CHEN);
                UserEntity james = users.get(KEY_JAMES_WILSON);
                UserEntity maria = users.get(KEY_MARIA_GARCIA);
                UserEntity david = users.get(KEY_DAVID_KIM);
                UserEntity robert = users.get(KEY_ROBERT_JOHNSON);
                UserEntity alex = users.get(KEY_ALEX_THOMPSON);
                UserEntity priya = users.get(KEY_PRIYA_SHARMA);
                UserEntity lisa = users.get(KEY_LISA_PATEL);

                Map<String, ChangeRequestEntity> crs = new LinkedHashMap<>();

                crs.put(KEY_PG_UPGRADE, createCR(
                                "Upgrade PostgreSQL to v17 in Production",
                                "PostgreSQL 17 brings significant performance improvements including improved query planning, faster WAL processing, and enhanced partition pruning. This upgrade will reduce query latency by an estimated 15-20% across all production databases.\n\n**Scope**: All primary and replica instances in us-east-1 and eu-west-1.\n**Impact**: Rolling upgrade with <5min downtime per instance.\n**Rollback**: PG 16 images on standby.",
                                Priority.HIGH, ChangeRequestStatus.APPROVED,
                                james,
                                new String[] { "postgresql", KEY_DATABASE, KEY_PRODUCTION },
                                new ScheduleWindow(now.plusDays(3), now.plusDays(5))));

                crs.put(KEY_PAYMENT_V2, createCR(
                                "Deploy Payment Service v2.5.0",
                                "Payment Service v2.5.0 introduces PCI-DSS v4.0 compliant tokenisation, revised fee calculation engine, and webhook retry with exponential backoff.\n\n**Scope**: All payment gateway endpoints.\n**Impact**: Zero-downtime blue-green deployment.\n**Rollback**: Revert traffic to v2.4.2 canary.",
                                Priority.CRITICAL, ChangeRequestStatus.PENDING_APPROVAL,
                                maria,
                                new String[] { "payment-service", "api", KEY_PRODUCTION },
                                new ScheduleWindow(now.plusDays(1), now.plusDays(3))));

                crs.put(KEY_K8S_MIGRATION, createCR(
                                "Migrate Auth Service to New Kubernetes Cluster",
                                "The current k8s cluster (prod-01) has reached 85% capacity. This change migrates the Auth Service to the new prod-02 cluster with improved node autoscaler policies.\n\n**Scope**: Auth Service + Redis session store.\n**Impact**: DNS cutover with <30s interruption.\n**Rollback**: Re-point DNS to prod-01.",
                                Priority.HIGH, ChangeRequestStatus.APPROVED,
                                james,
                                new String[] { "kubernetes", "auth-service", KEY_INFRASTRUCTURE },
                                new ScheduleWindow(now.plusDays(2), now.plusDays(4))));

                crs.put("ssl_renewal", createCR(
                                "Update SSL Certificates for *.upperloftcreations.com",
                                "Annual SSL certificate renewal for the wildcard domain. Current certificates expire in 14 days. New certificates have been provisioned via Let's Encrypt.\n\n**Scope**: All edge proxies and load balancers.\n**Impact**: Zero downtime — certs are hot-swapped.\n**Rollback**: Retain existing certs until expiry.",
                                Priority.MEDIUM, ChangeRequestStatus.APPROVED,
                                sarah,
                                new String[] { "ssl", KEY_SECURITY, KEY_NETWORKING },
                                new ScheduleWindow(now.plusDays(1), now.plusDays(2))));

                crs.put("network_switches", createCR(
                                "Replace Network Switches in Data Center B",
                                "End-of-life Cisco Catalyst 9300 switches in rack rows B1-B4 are causing intermittent link flapping. Replacement with Arista 7050X3 is approved by procurement.\n\n**Scope**: 12 switches across 4 rack rows.\n**Impact**: 15-minute maintenance window per rack row.\n**Rollback**: Re-seat existing switches if new units fail POST.",
                                Priority.CRITICAL, ChangeRequestStatus.APPROVED,
                                david,
                                new String[] { KEY_NETWORKING, "data-center", "hardware" },
                                new ScheduleWindow(now.plusDays(7), now.plusDays(9))));

                ChangeRequestEntity kafkaCR = createCR(
                                "Upgrade Kafka to v3.7",
                                "Kafka 3.7 introduces KRaft mode (no ZooKeeper dependency), improved tiered storage, and 30% faster consumer group rebalancing.\n\n**Scope**: All Kafka clusters in us-east-1.\n**Impact**: Rolling broker restart with <2min consumer lag per broker.\n**Rollback**: Downgrade broker binaries to 3.6.",
                                Priority.MEDIUM, ChangeRequestStatus.PENDING_APPROVAL,
                                alex,
                                new String[] { "kafka", "messaging", KEY_PRODUCTION },
                                new ScheduleWindow(now.plusDays(5), now.plusDays(7)));
                crs.put(KEY_KAFKA_UPGRADE, kafkaCR);

                ChangeRequestEntity blueGreenCR = createCR(
                                "Implement Blue-Green Deployment Pipeline",
                                "Introduce blue-green deployment pattern to the CI/CD pipeline for all stateless services. Currently deployments use canary which increases blast radius.\n\n**Scope**: Deployment pipeline config, ingress controller, health-check endpoints.\n**Impact**: No production impact — pipeline-only change.\n**Rollback**: Revert pipeline config to previous canary setup.",
                                Priority.MEDIUM, ChangeRequestStatus.DRAFT,
                                priya,
                                new String[] { "deployment", "ci-cd", KEY_INFRASTRUCTURE },
                                new ScheduleWindow(null, null));
                crs.put(KEY_BLUE_GREEN, blueGreenCR);

                crs.put(KEY_SPRING_CVE, createCR(
                                "Patch Spring Framework CVE-2026-1234",
                                "Critical RCE vulnerability (CVSS 9.8) in Spring Framework affects all Java services. Patch to 6.2.4 is available and tested in staging.\n\n**Scope**: All Java services (Auth, Payment, Notification, Analytics).\n**Impact**: Rolling restart per service.\n**Rollback**: Revert to 6.2.3 images.",
                                Priority.CRITICAL, ChangeRequestStatus.APPROVED,
                                robert,
                                new String[] { KEY_SECURITY, "spring", "vulnerability" },
                                new ScheduleWindow(now, now.plusDays(1))));

                ChangeRequestEntity dbPoolCR = createCR(
                                "Refactor Database Connection Pooling",
                                "Current HikariCP configuration causes connection leaks under high load (p99 latency spikes from 50ms to 800ms). Refactor to use virtual-thread-aware connection pool.\n\n**Scope**: Connection pool configuration across all data services.\n**Impact**: No downtime — config change only.\n**Rollback**: Restore previous pool config.",
                                Priority.LOW, ChangeRequestStatus.CANCELLED,
                                maria,
                                new String[] { KEY_DATABASE, "performance" },
                                new ScheduleWindow(null, null));
                crs.put("db_pooling", dbPoolCR);

                crs.put(KEY_MONITORING, createCR(
                                "Deploy Monitoring Stack (Prometheus + Grafana)",
                                "Set up a dedicated observability stack with Prometheus for metrics collection, Grafana for dashboards, and Alertmanager for routing alerts to PagerDuty.\n\n**Scope**: New observability namespace in prod-02 cluster.\n**Impact**: None — this is additive infrastructure.\n**Rollback**: Delete namespace.",
                                Priority.MEDIUM, ChangeRequestStatus.APPROVED,
                                james,
                                new String[] { KEY_MONITORING, KEY_INFRASTRUCTURE, "observability" },
                                new ScheduleWindow(now.plusDays(4), now.plusDays(6))));

                crs.put("redis_migrate", createCR(
                                "Migrate Redis Cluster to v7.2",
                                "Redis 7.2 brings native function support, improved memory efficiency, and 23% faster replication.\n\n**Scope**: All Redis clusters in us-east-1.\n**Impact**: Online migration using replica-of redirection.\n**Rollback**: Re-point clients to old cluster.",
                                Priority.HIGH, ChangeRequestStatus.PENDING_APPROVAL,
                                alex,
                                new String[] { "redis", "cache", KEY_PRODUCTION },
                                new ScheduleWindow(now.plusDays(3), now.plusDays(5))));

                crs.put(KEY_FIREWALL, createCR(
                                "Update Firewall Rules for New API Gateway",
                                "New API gateway requires opening ports 8443 and 9090 on the DMZ firewalls. Rules have been reviewed by Network Engineering.\n\n**Scope**: DMZ firewall rulesets in us-east-1 and eu-west-1.\n**Impact**: Rules apply immediately; no traffic disruption.\n**Rollback**: Revert rule changes via firewall manager.",
                                Priority.HIGH, ChangeRequestStatus.APPROVED,
                                robert,
                                new String[] { KEY_NETWORKING, KEY_SECURITY, KEY_FIREWALL },
                                new ScheduleWindow(now.plusDays(2), now.plusDays(3))));

                ChangeRequestEntity zeroTrustCR = createCR(
                                "Implement Zero-Trust Network Architecture",
                                "Phase 1 of zero-trust migration: implement mTLS between all service meshes, deploy service mesh proxy (Istio), and enforce identity-based access policies.\n\n**Scope**: All production services in both regions.\n**Impact**: Progressive rollout; no downtime expected.\n**Rollback**: Remove mTLS enforcement; revert to network-policy-based access.",
                                Priority.CRITICAL, ChangeRequestStatus.DRAFT,
                                sarah,
                                new String[] { KEY_SECURITY, KEY_NETWORKING, "zero-trust" },
                                new ScheduleWindow(null, null));
                crs.put("zero_trust", zeroTrustCR);

                ChangeRequestEntity lbCR = createCR(
                                "Upgrade Load Balancer Firmware",
                                "HAProxy 2.10 patches a connection-draining bug under high concurrency. Staging tests show 40% improvement in connection teardown latency.\n\n**Scope**: All HAProxy instances in us-east-1.\n**Impact**: Rolling restart with <1s connection interruption per instance.\n**Rollback**: Downgrade to 2.9.",
                                Priority.MEDIUM, ChangeRequestStatus.REJECTED,
                                david,
                                new String[] { "load-balancer", KEY_INFRASTRUCTURE },
                                new ScheduleWindow(now.plusDays(6), now.plusDays(7)));
                crs.put(KEY_LB_UPGRADE, lbCR);

                crs.put(KEY_ENCRYPTION_AT_REST, createCR(
                                "Deploy Customer Data Encryption at Rest",
                                "Implement AES-256 encryption at rest for all customer-facing data stores (PostgreSQL, S3, Redis) to meet SOC 2 Type II and PCI-DSS v4.0 requirements.\n\n**Scope**: All databases, object storage, and cache layers.\n**Impact**: Online encryption with negligible performance overhead.\n**Rollback**: Disable encryption policies; data remains encrypted.",
                                Priority.HIGH, ChangeRequestStatus.APPROVED,
                                lisa,
                                new String[] { KEY_SECURITY, "encryption", "compliance" },
                                new ScheduleWindow(now.plusDays(10), now.plusDays(15))));

                // Generate additional CRs to reach ~80 total for a richer demo dataset.
                List<UserEntity> creators = List.of(james, maria, david, robert, alex, priya, lisa, sarah);
                Priority[] priorities = Priority.values();
                ChangeRequestStatus[] statuses = {
                                ChangeRequestStatus.DRAFT,
                                ChangeRequestStatus.PENDING_APPROVAL,
                                ChangeRequestStatus.APPROVED,
                                ChangeRequestStatus.REJECTED,
                                ChangeRequestStatus.CANCELLED
                };
                String[][] systems = {
                                { "api", "backend" },
                                { KEY_DATABASE, "postgresql" },
                                { "frontend", "web" },
                                { KEY_INFRASTRUCTURE, "kubernetes" },
                                { KEY_SECURITY, "compliance" },
                                { KEY_NETWORKING, KEY_FIREWALL },
                                { "cache", "redis" },
                                { "messaging", "kafka" }
                };
                java.util.Random rng = new java.util.Random(20260823L);
                int extra = 0;
                while (crs.size() < 80 && extra < 200) {
                        extra++;
                        int ci = rng.nextInt(creators.size());
                        int pi = rng.nextInt(priorities.length);
                        int si = rng.nextInt(statuses.length);
                        int sysi = rng.nextInt(systems.length);
                        UserEntity creator = creators.get(ci);
                        Priority priority = priorities[pi];
                        ChangeRequestStatus status = statuses[si];
                        String[] sys = systems[sysi];
                        String title = "Sample Request " + extra + ": " + sys[0] + " " + sys[1] + " change";
                        String desc = "Generated sample change request for " + sys[0] + " / " + sys[1]
                                        + ". This request demonstrates the " + status.name().toLowerCase()
                                        + " lifecycle state.";
                        OffsetDateTime start = now.plusDays(rng.nextInt(30));
                        OffsetDateTime end = start.plusDays(1L + rng.nextInt(14));
                        ChangeRequestEntity cr = createCR(title, desc, priority, status, creator, sys,
                                        new ScheduleWindow(start, end));
                        // Roughly one in four approved sample requests is delivered.
                        if (status == ChangeRequestStatus.APPROVED && rng.nextInt(4) == 0) {
                                cr.setCompletionStatus(CompletionStatus.COMPLETED);
                        }
                        crs.put("sample_" + extra, cr);
                }

                return crs;
        }

        private ChangeRequestEntity createCR(String title, String description,
                        Priority priority, ChangeRequestStatus status,
                        UserEntity createdBy,
                        String[] affectedSystems, ScheduleWindow schedule) {
                ChangeRequestEntity cr = new ChangeRequestEntity();
                cr.setTitle(title);
                cr.setDescription(description);
                cr.setPriority(priority);
                cr.setStatus(status);
                cr.setCreatedBy(createdBy);
                cr.setAffectedSystems(affectedSystems);
                cr.setSample(true);

                if (schedule != null && schedule.start() != null) {
                        cr.setScheduledStart(schedule.start());
                }
                if (schedule != null && schedule.end() != null) {
                        cr.setScheduledEnd(schedule.end());
                }

                return changeRequestRepository.save(cr);
        }

        private record ScheduleWindow(OffsetDateTime start, OffsetDateTime end) {
        }

        private void createSampleApprovers(Map<String, ChangeRequestEntity> crs, Map<String, UserEntity> users,
                        OffsetDateTime now) {
                UserEntity david = users.get(KEY_DAVID_KIM);
                UserEntity robert = users.get(KEY_ROBERT_JOHNSON);
                UserEntity priya = users.get(KEY_PRIYA_SHARMA);
                UserEntity sarah = users.get(KEY_SARAH_CHEN);

                ChangeRequestEntity pg = crs.get(KEY_PG_UPGRADE);
                addApprover(pg, david, ApproverStatus.APPROVED, now.minusDays(4));
                addApprover(pg, robert, ApproverStatus.APPROVED, now.minusDays(3));

                ChangeRequestEntity payment = crs.get(KEY_PAYMENT_V2);
                addApprover(payment, david, ApproverStatus.PENDING, null);
                addApprover(payment, robert, ApproverStatus.PENDING, null);

                ChangeRequestEntity k8s = crs.get(KEY_K8S_MIGRATION);
                addApprover(k8s, david, ApproverStatus.APPROVED, now.minusDays(2));
                addApprover(k8s, robert, ApproverStatus.APPROVED, now.minusDays(1));
                addApprover(k8s, priya, ApproverStatus.APPROVED, now.minusDays(1));

                ChangeRequestEntity ssl = crs.get("ssl_renewal");
                addApprover(ssl, david, ApproverStatus.APPROVED, now.minusDays(1));

                ChangeRequestEntity networkSw = crs.get("network_switches");
                addApprover(networkSw, robert, ApproverStatus.APPROVED, now.minusDays(6));
                addApprover(networkSw, david, ApproverStatus.APPROVED, now.minusDays(5));

                ChangeRequestEntity kafka = crs.get(KEY_KAFKA_UPGRADE);
                addApprover(kafka, david, ApproverStatus.PENDING, null);
                addApprover(kafka, priya, ApproverStatus.PENDING, null);

                ChangeRequestEntity spring = crs.get(KEY_SPRING_CVE);
                addApprover(spring, david, ApproverStatus.APPROVED, now.minusHours(12));
                addApprover(spring, robert, ApproverStatus.APPROVED, now.minusHours(6));

                ChangeRequestEntity monitoring = crs.get(KEY_MONITORING);
                addApprover(monitoring, david, ApproverStatus.APPROVED, now.minusDays(3));
                addApprover(monitoring, robert, ApproverStatus.APPROVED, now.minusDays(2));

                ChangeRequestEntity redis = crs.get("redis_migrate");
                addApprover(redis, david, ApproverStatus.PENDING, null);

                ChangeRequestEntity firewall = crs.get(KEY_FIREWALL);
                addApprover(firewall, robert, ApproverStatus.APPROVED, now.minusDays(2));
                addApprover(firewall, david, ApproverStatus.APPROVED, now.minusDays(1));

                ChangeRequestEntity encryption = crs.get(KEY_ENCRYPTION_AT_REST);
                addApprover(encryption, robert, ApproverStatus.APPROVED, now.minusDays(4));
                addApprover(encryption, sarah, ApproverStatus.APPROVED, now.minusDays(3));

                ChangeRequestEntity lb = crs.get(KEY_LB_UPGRADE);
                addApprover(lb, robert, ApproverStatus.REJECTED, now.minusDays(2));
        }

        private void addApprover(ChangeRequestEntity cr, UserEntity user,
                        ApproverStatus status, OffsetDateTime decidedAt) {
                CrApproverEntity approver = new CrApproverEntity(cr, user);
                approver.setSample(true);
                approver.setStatus(status);
                approver.setDecidedAt(decidedAt);
                if (status == ApproverStatus.REJECTED) {
                        approver.setRejectionReason(
                                        "Does not meet current priority thresholds. Resubmit with stronger business case.");
                }
                crApproverRepository.save(approver);
        }

        private void createSampleWatchers(Map<String, ChangeRequestEntity> crs, Map<String, UserEntity> users) {
                addWatcher(crs.get(KEY_PG_UPGRADE), users.get(KEY_LISA_PATEL));
                addWatcher(crs.get(KEY_PAYMENT_V2), users.get(KEY_ALEX_THOMPSON));
                addWatcher(crs.get(KEY_K8S_MIGRATION), users.get(KEY_MARIA_GARCIA));
                addWatcher(crs.get(KEY_SPRING_CVE), users.get(KEY_JAMES_WILSON));
                addWatcher(crs.get(KEY_MONITORING), users.get(KEY_PRIYA_SHARMA));
        }

        private void addWatcher(ChangeRequestEntity cr, UserEntity user) {
                CrWatcherEntity watcher = new CrWatcherEntity(cr, user);
                watcher.setSample(true);
                crWatcherRepository.save(watcher);
        }

        private void createSampleDeployments() {
                // Delivery pipeline removed in PM-style refactor — no-op.
        }

        private void createSampleCustomFieldValues(Map<String, ChangeRequestEntity> crs,
                        Map<String, CustomFieldDefinitionEntity> fields) {
                CustomFieldDefinitionEntity bizJust = fields.get("business_justification");
                CustomFieldDefinitionEntity riskScore = fields.get("risk_score");
                CustomFieldDefinitionEntity targetDate = fields.get("target_date");
                CustomFieldDefinitionEntity deployEnv = fields.get("deployment_env");
                CustomFieldDefinitionEntity downtime = fields.get("requires_downtime");

                createCustomField(crs.get(KEY_PG_UPGRADE), bizJust,
                                "Performance gains of 15-20% from PG17 query planner improvements");
                createCustomField(crs.get(KEY_PG_UPGRADE), riskScore, "7");
                createCustomField(crs.get(KEY_PG_UPGRADE), targetDate,
                                OffsetDateTime.now(ZoneOffset.UTC).plusDays(14).toString());
                createCustomField(crs.get(KEY_PG_UPGRADE), deployEnv, FIELD_PRODUCTION);
                createCustomField(crs.get(KEY_PG_UPGRADE), downtime, VAL_TRUE);

                createCustomField(crs.get(KEY_PAYMENT_V2), bizJust,
                                "PCI-DSS v4.0 compliance requirement and fee calculation accuracy");
                createCustomField(crs.get(KEY_PAYMENT_V2), riskScore, "9");
                createCustomField(crs.get(KEY_PAYMENT_V2), deployEnv, FIELD_PRODUCTION);
                createCustomField(crs.get(KEY_PAYMENT_V2), downtime, VAL_FALSE);

                createCustomField(crs.get(KEY_SPRING_CVE), bizJust,
                                "Critical RCE vulnerability — immediate patching required");
                createCustomField(crs.get(KEY_SPRING_CVE), riskScore, "10");
                createCustomField(crs.get(KEY_SPRING_CVE), deployEnv, FIELD_PRODUCTION);
                createCustomField(crs.get(KEY_SPRING_CVE), downtime, VAL_FALSE);

                createCustomField(crs.get(KEY_MONITORING), deployEnv, "Staging");
                createCustomField(crs.get(KEY_MONITORING), downtime, VAL_FALSE);

                createCustomField(crs.get(KEY_FIREWALL), deployEnv, FIELD_PRODUCTION);
                createCustomField(crs.get(KEY_FIREWALL), downtime, VAL_FALSE);

                createCustomField(crs.get(KEY_ENCRYPTION_AT_REST), bizJust,
                                "SOC 2 Type II and PCI-DSS v4.0 compliance mandate");
                createCustomField(crs.get(KEY_ENCRYPTION_AT_REST), riskScore, "6");
                createCustomField(crs.get(KEY_ENCRYPTION_AT_REST), deployEnv, FIELD_PRODUCTION);
                createCustomField(crs.get(KEY_ENCRYPTION_AT_REST), downtime, VAL_FALSE);
        }

        private void createCustomField(ChangeRequestEntity cr, CustomFieldDefinitionEntity field, String value) {
                ChangeRequestCustomFieldEntity cf = new ChangeRequestCustomFieldEntity(cr, field.getId(), value);
                cf.setSample(true);
                changeRequestCustomFieldRepository.save(cf);
        }

        private void createSampleComments(Map<String, ChangeRequestEntity> crs, Map<String, UserEntity> users) {
                createCommentWithMentions(crs.get(KEY_PG_UPGRADE), users.get(KEY_DAVID_KIM),
                                "I've reviewed the upgrade plan. The rolling strategy looks solid. My team will be on standby during the maintenance window.",
                                List.of(users.get(KEY_JAMES_WILSON)));

                createCommentWithMentions(crs.get(KEY_PG_UPGRADE), users.get(KEY_ROBERT_JOHNSON),
                                "<p>Security review passed. Please ensure the <strong>pg_dump</strong> backup completes before starting the upgrade.</p>",
                                List.of());

                createCommentWithMentions(crs.get(KEY_PAYMENT_V2), users.get(KEY_PRIYA_SHARMA),
                                "<p>Tested on staging — all webhook integration tests pass. Ready for production deploy.</p>",
                                List.of(users.get(KEY_MARIA_GARCIA)));

                createCommentWithMentions(crs.get(KEY_PAYMENT_V2), users.get(KEY_LISA_PATEL),
                                "<p>Audit trail for the new tokenisation flow is properly configured. PCI-DSS compliance verified.</p>",
                                List.of());

                createCommentWithMentions(crs.get(KEY_K8S_MIGRATION), users.get(KEY_DAVID_KIM),
                                "DNS cutover plan is reviewed. We tested the failover and it works within 15 seconds.",
                                List.of());

                createCommentWithMentions(crs.get(KEY_SPRING_CVE), users.get(KEY_JAMES_WILSON),
                                "<p>Patch 6.2.4 deployed to staging. Running full regression suite now — ETA 2 hours.</p>",
                                List.of(users.get(KEY_ROBERT_JOHNSON)));

                createCommentWithMentions(crs.get(KEY_BLUE_GREEN), users.get(KEY_SARAH_CHEN),
                                "<p>Priya, can you add the rollback procedure details? We need explicit steps for reverting the ingress config.</p>",
                                List.of(users.get(KEY_PRIYA_SHARMA)));

                createCommentWithMentions(crs.get("zero_trust"), users.get(KEY_ROBERT_JOHNSON),
                                "<p>Phase 1 scope looks right. Let's ensure we have <strong>mTLS health checks</strong> before enabling enforcement.</p>",
                                List.of(users.get(KEY_SARAH_CHEN)));

                createCommentWithMentions(crs.get(KEY_LB_UPGRADE), users.get(KEY_JAMES_WILSON),
                                "<p>Staging tests confirm the connection-draining fix. +1 from me.</p>",
                                List.of());
        }

        private void createCommentWithMentions(ChangeRequestEntity cr, UserEntity author, String body,
                        List<UserEntity> mentioned) {
                CommentEntity comment = new CommentEntity(cr, author, body);
                comment.setSample(true);
                commentRepository.save(comment);

                for (UserEntity u : mentioned) {
                        CommentMentionEntity mention = new CommentMentionEntity(comment, u);
                        mention.setSample(true);
                        commentMentionRepository.save(mention);
                }
        }

        private void createSampleActivityStream(Map<String, ChangeRequestEntity> crs, Map<String, UserEntity> users) {
                createActivity(crs.get(KEY_PG_UPGRADE), users.get(KEY_JAMES_WILSON), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Upgrade PostgreSQL to v17 in Production"));
                createActivity(crs.get(KEY_PG_UPGRADE), users.get(KEY_JAMES_WILSON), ACT_SUBMITTED, Map.of());
                createActivity(crs.get(KEY_PG_UPGRADE), users.get(KEY_DAVID_KIM), ACT_APPROVED, Map.of());

                createActivity(crs.get(KEY_PAYMENT_V2), users.get(KEY_MARIA_GARCIA), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Deploy Payment Service v2.5.0"));
                createActivity(crs.get(KEY_PAYMENT_V2), users.get(KEY_MARIA_GARCIA), ACT_SUBMITTED, Map.of());

                createActivity(crs.get(KEY_K8S_MIGRATION), users.get(KEY_JAMES_WILSON), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Migrate Auth Service to New Kubernetes Cluster"));
                createActivity(crs.get(KEY_K8S_MIGRATION), users.get(KEY_JAMES_WILSON), ACT_SUBMITTED, Map.of());
                createActivity(crs.get(KEY_K8S_MIGRATION), users.get(KEY_DAVID_KIM), ACT_APPROVED, Map.of());

                createActivity(crs.get(KEY_SPRING_CVE), users.get(KEY_ROBERT_JOHNSON), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Patch Spring Framework CVE-2026-1234"));
                createActivity(crs.get(KEY_SPRING_CVE), users.get(KEY_ROBERT_JOHNSON), ACT_SUBMITTED, Map.of());
                createActivity(crs.get(KEY_SPRING_CVE), users.get(KEY_DAVID_KIM), ACT_APPROVED, Map.of());

                createActivity(crs.get(KEY_MONITORING), users.get(KEY_JAMES_WILSON), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Deploy Monitoring Stack"));
                createActivity(crs.get(KEY_MONITORING), users.get(KEY_JAMES_WILSON), ACT_SUBMITTED, Map.of());

                createActivity(crs.get(KEY_ENCRYPTION_AT_REST), users.get(KEY_LISA_PATEL), ACT_CREATED,
                                Map.of(PAYLOAD_TITLE, "Deploy Customer Data Encryption at Rest"));
                createActivity(crs.get(KEY_ENCRYPTION_AT_REST), users.get(KEY_LISA_PATEL), ACT_SUBMITTED, Map.of());
        }

        private void createActivity(ChangeRequestEntity cr, UserEntity actor, String actionType,
                        Map<String, Object> payload) {
                ActivityStreamEntity activity = new ActivityStreamEntity(cr, actor, actionType, payload);
                activity.setSample(true);
                activityStreamRepository.save(activity);
        }

        private void createSampleNotifications(Map<String, UserEntity> users, Map<String, ChangeRequestEntity> crs) {
                createNotification(users.get(KEY_DAVID_KIM), NOTIF_APPROVAL_REQUEST,
                                NOTIF_TITLE_APPROVAL,
                                "Upgrade PostgreSQL to v17 in Production is pending your approval.",
                                CR_LINK_PREFIX + crs.get(KEY_PG_UPGRADE).getId());

                createNotification(users.get(KEY_ROBERT_JOHNSON), NOTIF_APPROVAL_REQUEST,
                                NOTIF_TITLE_APPROVAL,
                                "Deploy Payment Service v2.5.0 is pending your approval.",
                                CR_LINK_PREFIX + crs.get(KEY_PAYMENT_V2).getId());

                createNotification(users.get(KEY_JAMES_WILSON), "STATUS_CHANGE",
                                "Change Request Approved",
                                "Your change request 'Migrate Auth Service to New Kubernetes Cluster' has been approved.",
                                CR_LINK_PREFIX + crs.get(KEY_K8S_MIGRATION).getId());

                createNotification(users.get(KEY_PRIYA_SHARMA), "MENTION",
                                "You were mentioned in a comment",
                                "Sarah Chen mentioned you in 'Implement Blue-Green Deployment Pipeline'.",
                                CR_LINK_PREFIX + crs.get(KEY_BLUE_GREEN).getId());

                createNotification(users.get(KEY_SARAH_CHEN), "SLA_WARNING",
                                "SLA Deadline Approaching",
                                "Change Request 'Patch Spring Framework CVE-2026-1234' SLA deadline is in 6 hours.",
                                CR_LINK_PREFIX + crs.get(KEY_SPRING_CVE).getId());

                createNotification(users.get(KEY_MARIA_GARCIA), NOTIF_APPROVAL_REQUEST,
                                NOTIF_TITLE_APPROVAL,
                                "Upgrade Kafka to v3.7 is pending your review.",
                                CR_LINK_PREFIX + crs.get(KEY_KAFKA_UPGRADE).getId());
        }

        private void createNotification(UserEntity recipient, String type, String title, String body, String link) {
                NotificationEntity notification = new NotificationEntity(recipient, type, title, body, link);
                notification.setSample(true);
                notificationRepository.save(notification);
        }

        private void createSampleAttachments(Map<String, ChangeRequestEntity> crs, Map<String, UserEntity> users) {
                createAttachment(crs.get(KEY_PAYMENT_V2), users.get(KEY_MARIA_GARCIA),
                                "payment-v2-deployment-plan.pdf", "application/pdf", 245_760,
                                "sample-data/payment-v2-deployment-plan.pdf");

                createAttachment(crs.get(KEY_SPRING_CVE), users.get(KEY_ROBERT_JOHNSON),
                                "CVE-2026-1234-advisory.pdf", "application/pdf", 89_432,
                                "sample-data/CVE-2026-1234-advisory.pdf");

                createAttachment(crs.get(KEY_K8S_MIGRATION), users.get(KEY_JAMES_WILSON),
                                "k8s-migration-runbook.md", "text/markdown", 15_234,
                                "sample-data/k8s-migration-runbook.md");

                createAttachment(crs.get(KEY_ENCRYPTION_AT_REST), users.get(KEY_LISA_PATEL),
                                "soc2-encryption-evidence.docx",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 198_450,
                                "sample-data/soc2-encryption-evidence.docx");
        }

        private void createAttachment(ChangeRequestEntity cr, UserEntity uploader, String fileName,
                        String mimeType, long sizeBytes, String storagePath) {
                AttachmentEntity attachment = new AttachmentEntity(cr, uploader, fileName, mimeType, sizeBytes,
                                storagePath);
                attachment.setSample(true);
                attachmentRepository.save(attachment);
        }
}