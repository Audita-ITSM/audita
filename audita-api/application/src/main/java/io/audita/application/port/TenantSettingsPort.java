package io.audita.application.port;

import java.util.List;
import java.util.UUID;

public interface TenantSettingsPort {

        TenantSettings getTenantSettings(String tenantSlug);

        void updateProfile(String tenantSlug, ProfileUpdate profile);

        void updateWorkflowDefaults(String tenantSlug, WorkflowDefaults workflowDefaults);

        void updateSlaDefaults(String tenantSlug, SlaDefaults slaDefaults);

        void updateAuditDefaults(String tenantSlug, AuditDefaults auditDefaults);

        void updateAutoApproverDefaults(String tenantSlug, AutoApproverDefaults autoApproverDefaults);

        void updateAutoWatcherDefaults(String tenantSlug, AutoWatcherDefaults autoWatcherDefaults);

        record TenantProfile(
                        String name,
                        String slug,
                        String subdomain,
                        String primaryContactEmail,
                        String timezone,
                        String status) {
        }

        record ProfileUpdate(
                        String name,
                        String subdomain,
                        String primaryContactEmail,
                        String timezone) {
        }

        record WorkflowDefaults(
                        boolean requireDefaultApprovers) {
        }

        record SlaDefaults(
                        int lowHours,
                        int mediumHours,
                        int highHours,
                        int criticalHours,
                        int warningBeforeHours) {
        }

        record AutoApproverDefaults(
                        List<UUID> userIds,
                        List<UUID> groupIds) {
        }

        record AutoWatcherDefaults(
                        List<UUID> userIds,
                        List<UUID> groupIds) {
        }

        record WorkflowSources(
                        List<UUID> userIds,
                        List<UUID> groupIds) {
        }

        record AuditDefaults(
                        int exportLinkExpiryHours) {
        }

        record TenantSettings(
                        TenantProfile profile,
                        WorkflowDefaults workflowDefaults,
                        SlaDefaults slaDefaults,
                        AutoApproverDefaults autoApproverDefaults,
                        AutoWatcherDefaults autoWatcherDefaults,
                        AuditDefaults auditDefaults) {
        }
}
