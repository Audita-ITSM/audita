package io.audita.api.dto.request;

import io.audita.domain.model.ApprovalType;
import io.audita.domain.model.Priority;
import io.audita.domain.model.RequestWorkflowMode;
import io.audita.domain.model.RiskLevel;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class UpdateChangeRequestRequest {
        @Size(max = 500)
        private String title;
        private String description;
        private Priority priority;
        private RiskLevel riskLevel;
        private ApprovalType approvalType;
        private OffsetDateTime scheduledStart;
        private OffsetDateTime scheduledEnd;
        private List<String> affectedSystems;
        private RequestWorkflowMode workflowMode;
        private UUID requestDepartmentId;
        private UUID destinationDepartmentId;
        private UUID requestGroupId;
        private UUID destinationGroupId;
        private boolean scheduledStartProvided;
        private boolean scheduledEndProvided;

        // Jackson populates this DTO through setters so null and omitted schedule
        // fields remain distinguishable.
        public UpdateChangeRequestRequest() {
                // Required by Jackson for setter-based presence tracking.
        }

        public String title() {
                return title;
        }

        public String description() {
                return description;
        }

        public Priority priority() {
                return priority;
        }

        public RiskLevel riskLevel() {
                return riskLevel;
        }

        public ApprovalType approvalType() {
                return approvalType;
        }

        public OffsetDateTime scheduledStart() {
                return scheduledStart;
        }

        public OffsetDateTime scheduledEnd() {
                return scheduledEnd;
        }

        public List<String> affectedSystems() {
                return affectedSystems;
        }

        public RequestWorkflowMode workflowMode() {
                return workflowMode;
        }

        public UUID requestDepartmentId() {
                return requestDepartmentId;
        }

        public UUID destinationDepartmentId() {
                return destinationDepartmentId;
        }

        public UUID requestGroupId() {
                return requestGroupId;
        }

        public UUID destinationGroupId() {
                return destinationGroupId;
        }

        public boolean scheduledStartProvided() {
                return scheduledStartProvided;
        }

        public boolean scheduledEndProvided() {
                return scheduledEndProvided;
        }

        @JsonSetter(value = "scheduledStart", nulls = Nulls.SET)
        public void setScheduledStart(OffsetDateTime value) {
                scheduledStartProvided = true;
                scheduledStart = value;
        }

        @JsonSetter(value = "scheduledEnd", nulls = Nulls.SET)
        public void setScheduledEnd(OffsetDateTime value) {
                scheduledEndProvided = true;
                scheduledEnd = value;
        }

        public void setTitle(String value) {
                title = value;
        }

        public void setDescription(String value) {
                description = value;
        }

        public void setPriority(Priority value) {
                priority = value;
        }

        public void setRiskLevel(RiskLevel value) {
                riskLevel = value;
        }

        public void setApprovalType(ApprovalType value) {
                approvalType = value;
        }

        public void setAffectedSystems(List<String> value) {
                affectedSystems = value;
        }

        public void setWorkflowMode(RequestWorkflowMode value) {
                workflowMode = value;
        }

        public void setRequestDepartmentId(UUID value) {
                requestDepartmentId = value;
        }

        public void setDestinationDepartmentId(UUID value) {
                destinationDepartmentId = value;
        }

        public void setRequestGroupId(UUID value) {
                requestGroupId = value;
        }

        public void setDestinationGroupId(UUID value) {
                destinationGroupId = value;
        }
}