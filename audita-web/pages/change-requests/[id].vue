<template>
  <div v-if="changeRequest" class="space-y-6">
    <div class="flex items-start justify-between">
      <div>
        <p class="text-xs text-muted uppercase tracking-widest mb-1">Request</p>
        <h1
          class="text-3xl font-bold tracking-tight text-gray-900 dark:text-gray-100"
        >
          {{ changeRequest.title }}
        </h1>
        <p class="text-sm text-muted mt-1">
          Created by {{ changeRequest.createdByFullName ?? "Unknown" }}
        </p>
      </div>
      <div class="flex items-center gap-2 flex-wrap">
        <CrStatusBadge :status="changeRequest.status" />
        <CrPriorityBadge :priority="changeRequest.priority" />
        <CrCompletionStatusControl
          :request-id="id"
          :completion-status="changeRequest.completionStatus"
          :approval-status="changeRequest.approvalStatus"
          :workflow-mode="changeRequest.workflowMode"
          :deployment-done="deploymentDone"
          :is-creator="isCreator"
          @completed="onMarkComplete"
        />
        <button
          v-if="canEditCR && !isEditing"
          class="btn-ghost btn-md"
          @click="enterEditMode"
        >
          Edit
        </button>
        <button
          class="btn-ghost btn-md"
          :title="copied ? 'Copied!' : 'Copy link to this request'"
          @click="copyUrl"
        >
          {{ copied ? "Copied!" : "Copy URL" }}
        </button>
      </div>
    </div>

    <div
      v-if="changeRequest.completionStatus === 'COMPLETED'"
      class="rounded-lg bg-info-light border border-info/30 px-4 py-3 text-sm text-info mb-4"
    >
      This request is completed and read-only.
    </div>

    <div class="card p-4">
      <div
        role="tablist"
        aria-label="Change request sections"
        class="flex items-center gap-1 p-1 bg-surface-container-low dark:bg-[var(--c-surface)] rounded-xl"
      >
        <button
          v-for="crTab in crTabs"
          :key="crTab.key"
          role="tab"
          :aria-selected="tab === crTab.key"
          :tabindex="tab === crTab.key ? 0 : -1"
          type="button"
          class="relative flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-all duration-150 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
          :class="
            tab === crTab.key
              ? 'bg-white dark:bg-[var(--c-input)] text-on-surface dark:text-gray-100 shadow-sm'
              : 'text-muted hover:text-on-surface hover:bg-white/50 dark:hover:text-gray-300 dark:hover:bg-[var(--c-input)]/50'
          "
          :title="
            crTab.key === 'approvers' && needsApproverAttention
              ? 'Add at least one approver before submitting'
              : undefined
          "
          @click="tab = crTab.key"
          @keydown="onTabKeyDown($event, crTab.key)"
        >
          <span
            v-if="crTab.key === 'approvers' && needsApproverAttention"
            class="absolute -inset-0.5 rounded-lg ring-2 ring-danger/70 animate-pulse pointer-events-none"
            aria-hidden="true"
          />
          {{ crTab.label }}
          <span
            v-if="crTab.count !== undefined"
            class="flex h-5 min-w-5 items-center justify-center rounded-full px-1 text-[10px] font-semibold"
            :class="
              tab === crTab.key
                ? 'bg-primary/15 text-primary'
                : 'bg-outline-variant/40 text-muted'
            "
            aria-hidden="true"
          >
            {{ crTab.count }}
          </span>
        </button>
      </div>
      <div
        v-if="changeRequest.status === 'DRAFT'"
        class="mt-3 flex flex-wrap items-center gap-2 text-xs"
      >
        <span
          class="rounded-full px-2 py-1 bg-primary/10 text-primary font-medium"
          >Step 1: Draft Details</span
        >
        <span
          class="rounded-full px-2 py-1 font-medium"
          :class="
            needsApproverAttention
              ? 'bg-danger/10 text-danger'
              : 'bg-success/10 text-success'
          "
          >Step 2: Add Approvers</span
        >
      </div>
    </div>

    <section
      v-if="tab === 'details'"
      class="grid grid-cols-1 md:grid-cols-2 gap-4"
    >
      <!-- ── Edit mode ──────────────────────────────────────────────── -->
      <template v-if="isEditing">
        <div class="card p-6 md:col-span-2 space-y-5">
          <h3 class="font-semibold">Edit Request</h3>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <!-- Title -->
            <div class="md:col-span-2">
              <label class="field-label" for="edit-title">
                Title <span class="text-danger">*</span>
              </label>
              <input
                id="edit-title"
                v-model="editForm.title"
                class="input mt-1"
                maxlength="500"
              >
            </div>

            <!-- Priority -->
            <div>
              <label class="field-label" for="edit-priority">Priority</label>
              <select
                id="edit-priority"
                v-model="editForm.priority"
                class="input mt-1"
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>
            </div>

            <!-- Risk -->
            <div>
              <label class="field-label" for="edit-risk-level"
                >Risk Level</label
              >
              <select
                id="edit-risk-level"
                v-model="editForm.riskLevel"
                class="input mt-1"
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>
            </div>

            <!-- Approval Type -->
            <div>
              <label class="field-label" for="edit-approval-type"
                >Approval Type</label
              >
              <select
                id="edit-approval-type"
                v-model="editForm.approvalType"
                class="input mt-1"
              >
                <option value="LINEAR">Linear</option>
                <option value="NON_LINEAR">Non-Linear</option>
              </select>
            </div>

            <!-- Workflow Mode -->
            <div>
              <label class="field-label" for="edit-workflow-mode"
                >Workflow Mode</label
              >
              <select
                id="edit-workflow-mode"
                v-model="editForm.workflowMode"
                class="input mt-1"
              >
                <option value="">— Default —</option>
                <option value="APPROVAL_ONLY">Approval Only</option>
                <option value="DELIVERY_PIPELINE">Delivery Pipeline</option>
              </select>
            </div>

            <!-- Request Group -->
            <div>
              <label class="field-label" for="edit-request-group"
                >Request Group</label
              >
              <select
                id="edit-request-group"
                v-model="editForm.requestGroupId"
                class="input mt-1"
              >
                <option value="">— None —</option>
                <option
                  v-for="group in activeGroups"
                  :key="group.id"
                  :value="group.id"
                >
                  {{ group.name }}
                </option>
              </select>
            </div>

            <!-- Destination Group -->
            <div>
              <label class="field-label" for="edit-destination-group"
                >Destination Group</label
              >
              <select
                id="edit-destination-group"
                v-model="editForm.destinationGroupId"
                class="input mt-1"
              >
                <option value="">— None —</option>
                <option
                  v-for="group in activeGroups"
                  :key="group.id"
                  :value="group.id"
                >
                  {{ group.name }}
                </option>
              </select>
            </div>

            <!-- Category -->
            <div>
              <label class="field-label" for="edit-category">Category</label>
              <input
                id="edit-category"
                v-model="editForm.category"
                class="input mt-1"
                maxlength="255"
              >
            </div>

            <!-- Scheduled Start -->
            <div>
              <p class="field-label">Scheduled Start</p>
              <div class="mt-1 grid grid-cols-2 gap-2">
                <FlatPickr
                  id="edit-scheduled-start-date"
                  v-model="editForm.scheduledStartDate"
                  :config="datePickerConfig"
                  class="input"
                />
                <FlatPickr
                  id="edit-scheduled-start-time"
                  v-model="editForm.scheduledStartTime"
                  :config="timePickerConfig"
                  class="input"
                />
              </div>
            </div>

            <!-- Scheduled End -->
            <div>
              <p class="field-label">Scheduled End</p>
              <div class="mt-1 grid grid-cols-2 gap-2">
                <FlatPickr
                  id="edit-scheduled-end-date"
                  v-model="editForm.scheduledEndDate"
                  :config="endDatePickerConfig"
                  class="input"
                />
                <FlatPickr
                  id="edit-scheduled-end-time"
                  v-model="editForm.scheduledEndTime"
                  :config="timePickerConfig"
                  class="input"
                />
              </div>
            </div>

            <!-- Affected Systems -->
            <div class="md:col-span-2">
              <p class="field-label">Affected Systems</p>
              <div
                class="input mt-1 flex flex-wrap gap-1 min-h-[2.5rem] cursor-text"
                @click="editAffectedSystemsInputRef?.focus()"
              >
                <span
                  v-for="sys in editForm.affectedSystems"
                  :key="sys"
                  class="inline-flex items-center gap-1 rounded bg-primary/10 text-primary text-xs px-2 py-0.5 shrink-0"
                >
                  {{ sys }}
                  <button
                    type="button"
                    class="hover:text-danger leading-none"
                    :aria-label="`Remove ${sys}`"
                    @click.stop="removeEditAffectedSystem(sys)"
                  >
                    ×
                  </button>
                </span>
                <input
                  id="edit-affected-systems-input"
                  ref="editAffectedSystemsInputRef"
                  v-model="editAffectedSystemsTagInput"
                  class="flex-1 min-w-[10rem] bg-transparent outline-none text-sm"
                  placeholder="Add system and press Enter…"
                  aria-label="Add affected system"
                  @keydown.enter.prevent="addEditAffectedSystem"
                  @keydown="onEditAffectedSystemsKeydown"
                  @keydown.backspace="onEditAffectedSystemsBackspace"
                >
              </div>
              <p class="field-hint">Press Enter or comma to add each system.</p>
            </div>

            <!-- Linked Requests -->
            <div class="md:col-span-2">
              <p class="field-label">Linked Requests</p>
              <CrRequestLinkPicker
                v-model="editLinkedRequestIds"
                :current-request-id="id"
              />
              <p class="field-hint">
                Search and select related change requests to link.
              </p>
            </div>

            <!-- Description -->
            <div class="md:col-span-2">
              <p class="field-label">Description</p>
              <div class="rich-editor-shell">
                <SharedRichTextToolbar
                  :editor="editEditor"
                  :request-id="id"
                  :upload-attachment="uploadAttachment"
                  :on-upload-error="toastError"
                />
                <EditorContent
                  :editor="editEditor"
                  class="rich-editor-content"
                />
              </div>
            </div>
          </div>

          <!-- Custom fields in edit mode -->
          <template v-if="fieldDefinitions.length">
            <hr
              class="border-outline-variant/40 dark:border-[var(--c-border)]"
            >
            <h4 class="font-medium text-sm">Custom Fields</h4>
            <div class="space-y-3">
              <div
                v-for="def in fieldDefinitions"
                :key="def.id"
                class="space-y-1"
              >
                <div class="grid grid-cols-[200px_1fr] gap-3 items-center">
                  <label class="text-sm font-medium" :for="`cf-${def.id}`">
                    {{ def.label }}
                    <span v-if="def.isRequired" class="text-danger ml-0.5"
                      >*</span
                    >
                  </label>
                  <select
                    v-if="def.fieldType === 'DROPDOWN'"
                    :id="`cf-${def.id}`"
                    v-model="localFieldValues[def.id]"
                    class="input"
                  >
                    <option value="">&mdash; select &mdash;</option>
                    <option v-for="opt in def.options" :key="opt" :value="opt">
                      {{ opt }}
                    </option>
                  </select>
                  <input
                    v-else-if="def.fieldType === 'CHECKBOX'"
                    :id="`cf-${def.id}`"
                    type="checkbox"
                    class="h-4 w-4 accent-primary"
                    :checked="localFieldValues[def.id] === 'true'"
                    @change="
                      localFieldValues[def.id] = (
                        $event.target as HTMLInputElement
                      ).checked
                        ? 'true'
                        : 'false'
                    "
                  >
                  <input
                    v-else-if="def.fieldType === 'NUMBER'"
                    :id="`cf-${def.id}`"
                    v-model="localFieldValues[def.id]"
                    type="number"
                    :min="def.minValue ?? undefined"
                    :max="def.maxValue ?? undefined"
                    step="0.01"
                    class="input"
                  >
                  <input
                    v-else
                    :id="`cf-${def.id}`"
                    v-model="localFieldValues[def.id]"
                    :type="def.fieldType === 'DATE' ? 'date' : 'text'"
                    class="input"
                  >
                </div>
                <p
                  v-if="
                    def.fieldType === 'NUMBER' &&
                    (def.minValue != null || def.maxValue != null)
                  "
                  class="text-xs text-muted ml-[200px]"
                >
                  <template v-if="def.minValue != null && def.maxValue != null">
                    Range: {{ def.minValue }} &mdash; {{ def.maxValue }}
                  </template>
                  <template v-else-if="def.minValue != null">
                    Min: {{ def.minValue }}
                  </template>
                  <template v-else> Max: {{ def.maxValue }} </template>
                </p>
              </div>
            </div>
          </template>
        </div>
      </template>

      <!-- ── Read-only view ─────────────────────────────────────────── -->
      <template v-else>
        <CrRequestOverviewPanel
          :change-request="changeRequest"
          :custom-fields="customFields"
          :field-definitions="fieldDefinitions"
          :local-field-values="localFieldValues"
          :linked-request-ids="linkedRequestIds"
        />

        <!-- Workflow actions -->
        <div class="card p-5 md:col-span-2 flex flex-wrap gap-2">
          <div
            v-if="needsApproverAttention"
            class="w-full mb-2 rounded-lg border border-danger/40 bg-danger/5 px-3 py-2 text-sm text-danger"
          >
            Add at least one approver before submitting this change request.
            <button
              type="button"
              class="ml-2 underline font-medium"
              @click="tab = 'approvers'"
            >
              Go to Approvers
            </button>
          </div>
          <button
            class="btn-primary btn-md"
            :disabled="!canSubmitDraft"
            :title="submitDisabledReason"
            @click="submitCr"
          >
            Submit
          </button>
          <button
            class="btn-ghost btn-md"
            :disabled="!canCancel"
            @click="cancelCr"
          >
            Cancel
          </button>
          <button
            v-if="canSeeApprovalActions"
            class="btn-ghost btn-md"
            :disabled="!canCastVote"
            :title="approvalDisabledReason"
            @click="approveCr"
          >
            Approve
          </button>
          <button
            v-if="canSeeApprovalActions"
            class="btn-ghost btn-md"
            :disabled="!canCastVote"
            :title="approvalDisabledReason"
            @click="showReject = true"
          >
            Reject
          </button>
        </div>
      </template>

      <div class="card p-5 md:col-span-2">
        <h3 class="font-semibold mb-3">Attachments</h3>
        <template v-if="changeRequest.status === 'DRAFT' && isEditing">
          <div
            class="border-2 border-dashed border-border dark:border-[var(--c-border)] rounded-lg p-6 text-center"
            @dragover.prevent
            @drop.prevent="onDropUpload"
          >
            <p class="text-sm text-muted">
              Drag and drop files here, or select files.
            </p>
            <label for="attachment-file-input" class="sr-only"
              >Select attachments</label
            >
            <input
              id="attachment-file-input"
              ref="fileInput"
              class="hidden"
              type="file"
              accept=".png,.jpg,.jpeg,.docx,.xlsx,.pdf"
              multiple
              @change="onSelectUpload"
            >
            <button
              class="btn-ghost btn-md mt-3"
              :disabled="isUploading"
              @click="fileInput?.click()"
            >
              {{ isUploading ? "Uploading…" : "Select Files" }}
            </button>
            <p v-if="uploadError" class="mt-2 text-xs text-danger">
              {{ uploadError }}
            </p>
          </div>
        </template>

        <div class="mt-4 space-y-2">
          <div
            v-for="file in attachments"
            :key="file.id"
            class="border border-border dark:border-[var(--c-border)] rounded-lg p-3 flex items-center justify-between"
          >
            <div>
              <p class="text-sm font-semibold">{{ file.fileName }}</p>
              <p class="text-xs text-muted">
                {{ formatSize(file.sizeBytes) }} •
                {{ file.uploaderName ?? "Unknown" }}
              </p>
            </div>
            <div class="flex items-center gap-3">
              <span class="text-xs text-muted">{{ fmt(file.createdAt) }}</span>
              <button
                class="btn-ghost btn-sm"
                :title="`Download ${file.fileName}`"
                @click="handleDownload(file.id, file.fileName)"
              >
                ↓ Download
              </button>
            </div>
          </div>
          <div v-if="!attachments.length" class="text-sm text-muted">
            No attachments uploaded yet.
          </div>
        </div>
      </div>

      <div v-if="recordedVotes.length" class="card p-5 md:col-span-2">
        <h3 class="font-semibold mb-3">Recorded Votes</h3>
        <div class="space-y-2 text-sm">
          <div
            v-for="approver in recordedVotes"
            :key="approver.id"
            class="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-outline-variant/50 bg-surface-container-low px-3 py-2 dark:border-slate-600 dark:bg-[var(--c-surface)]/70"
          >
            <div>
              <p class="font-medium text-on-surface dark:text-gray-100">
                {{ approver.userFullName }}
              </p>
              <p class="text-xs text-muted">{{ approver.userEmail }}</p>
            </div>
            <div class="text-right">
              <p class="font-medium">{{ formatEnumLabel(approver.status) }}</p>
              <p v-if="approver.decidedAt" class="text-xs text-muted">
                {{ fmt(approver.decidedAt) }}
              </p>
              <p v-if="approver.rejectionReason" class="text-xs text-danger">
                {{ approver.rejectionReason }}
              </p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section v-else-if="tab === 'approvers'" class="card p-5 space-y-4">
      <div class="flex items-center justify-between">
        <h2 class="font-semibold">Approvers</h2>
        <button
          class="btn-ghost btn-md"
          :disabled="!canManageApprovers"
          :title="approverManagementDisabledReason"
          @click="showAddApprover = !showAddApprover"
        >
          Add Approver
        </button>
      </div>

      <div v-if="showAddApprover" class="space-y-4">
        <div class="relative">
          <label for="approver-search" class="sr-only"
            >Filter approver candidates</label
          >
          <input
            id="approver-search"
            v-model="approverSearchQuery"
            class="input w-full"
            placeholder="Filter users by name or email…"
            @input="filterApproverCandidates"
          >
        </div>

        <div
          class="max-h-52 overflow-auto rounded-lg border border-border dark:border-[var(--c-border)] divide-y divide-border/60 dark:divide-[var(--c-border)]/60"
        >
          <label
            v-for="candidate in filteredCandidates"
            :key="`${candidate.kind}-${candidate.id}`"
            class="flex items-center gap-3 px-3 py-2.5 text-sm hover:bg-surface-container-low dark:hover:bg-[var(--c-surface)] cursor-pointer"
          >
            <input
              type="checkbox"
              class="h-4 w-4 accent-primary shrink-0"
              :checked="!!pendingSelection[candidate.id]"
              @change="toggleCandidate(candidate, $event)"
            >
            <div class="flex-1 min-w-0">
              <p class="font-medium truncate">{{ candidate.label }}</p>
              <p class="text-xs text-muted">
                {{ candidate.kind
                }}{{ candidate.secondary ? ` • ${candidate.secondary}` : "" }}
              </p>
            </div>
          </label>
          <div
            v-if="!filteredCandidates.length"
            class="px-3 py-6 text-center text-sm text-muted"
          >
            No matching users found.
          </div>
        </div>

        <div
          v-if="selectedCandidateIds.length"
          class="rounded-lg border border-primary/30 bg-primary/5 dark:bg-primary/10 p-3"
        >
          <p class="text-xs font-medium text-primary mb-2">
            {{ selectedCandidateIds.length }} selected
          </p>
          <div class="flex flex-wrap gap-1.5">
            <span
              v-for="cid in selectedCandidateIds"
              :key="cid"
              class="inline-flex items-center gap-1.5 rounded-md bg-white dark:bg-[var(--c-surface)] border border-primary/20 text-xs px-2 py-1 shadow-sm"
            >
              <span class="font-medium">{{
                pendingSelection[cid]?.label
              }}</span>
              <span
                v-if="pendingSelection[cid]?.role === 'Auditor'"
                class="text-[10px] px-1 rounded bg-surface-container-high text-muted"
              >
                Auditor
              </span>
              <button
                type="button"
                class="text-muted hover:text-danger leading-none ml-0.5"
                @click="removePendingSelection(cid)"
              >
                ×
              </button>
            </span>
          </div>
        </div>

        <div class="flex items-center gap-2">
          <button
            class="btn-primary btn-md"
            :disabled="!selectedCandidateIds.length || isSavingApprovers"
            @click="batchAddApprovers"
          >
            {{
              isSavingApprovers
                ? "Adding…"
                : `Add ${selectedCandidateIds.length} Approver${selectedCandidateIds.length === 1 ? "" : "s"}`
            }}
          </button>
          <button class="btn-ghost btn-md" @click="cancelAddApprover">
            Cancel
          </button>
        </div>
      </div>

      <TransitionGroup name="approver-list" tag="div" class="space-y-2">
        <div
          v-for="a in sortedApprovers"
          :key="a.id"
          class="border border-border dark:border-[var(--c-border)] rounded-lg p-3 flex items-center justify-between gap-3 transition-all duration-300 ease-out"
          :class="draggingApproverId === a.id ? 'opacity-60 scale-[0.98]' : ''"
          :draggable="canManageApprovers"
          @dragstart="onApproverDragStart(a.id)"
          @dragend="onApproverDragEnd"
          @dragover.prevent
          @drop.prevent="onApproverDrop(a.id)"
        >
          <div class="flex items-start gap-3">
            <span
              v-if="canManageApprovers"
              class="mt-0.5 text-muted cursor-grab active:cursor-grabbing transition-colors hover:text-on-surface"
              title="Drag to reorder"
              aria-hidden="true"
              >::</span
            >
            <p class="text-sm font-semibold">
              {{ a.userFullName }}
              <span class="text-xs text-muted">({{ a.userEmail }})</span>
            </p>
            <p class="text-xs text-muted">
              Position {{ a.position }} • {{ a.status }}
            </p>
          </div>
          <div class="flex items-center gap-2">
            <button
              v-if="canManageApprovers && a.status === 'PENDING'"
              class="btn-ghost btn-sm"
              @click="demoteApproverAction(a.id)"
            >
              Demote to Watcher
            </button>
            <button
              class="btn-ghost btn-md"
              :title="`Move ${a.userFullName} up`"
              :disabled="!canManageApprovers || a.position === 1"
              @click="moveUp(a.id)"
            >
              ↑
            </button>
            <button
              class="btn-ghost btn-md"
              :title="`Move ${a.userFullName} down`"
              :disabled="
                !canManageApprovers || a.position === sortedApprovers.length
              "
              @click="moveDown(a.id)"
            >
              ↓
            </button>
            <button
              class="btn-ghost btn-md"
              :disabled="!canRemoveApprover(a)"
              :title="approverRowDisabledReason(a)"
              @click="removeApproverAction(a.id)"
            >
              Remove
            </button>
          </div>
        </div>
      </TransitionGroup>

      <Transition
        enter-active-class="transition duration-200 ease-out"
        enter-from-class="translate-y-2 opacity-0"
        enter-to-class="translate-y-0 opacity-100"
        leave-active-class="transition duration-150 ease-in"
        leave-from-class="translate-y-0 opacity-100"
        leave-to-class="translate-y-2 opacity-0"
      >
        <div
          v-if="hasApproverChanges && canManageApprovers"
          class="mt-4 rounded-lg border border-primary/30 bg-primary/5 dark:bg-primary/10 p-3 flex items-center justify-between gap-3"
        >
          <p class="text-sm text-primary font-medium">
            Approver changes applied
          </p>
          <button class="btn-ghost btn-sm" @click="snapshotApproverState()">
            Done
          </button>
        </div>
      </Transition>

      <div
        class="border-t border-border dark:border-[var(--c-border)] pt-4 mt-4 space-y-3"
      >
        <div class="flex items-center justify-between">
          <h3 class="font-semibold">Watchers</h3>
          <button
            class="btn-ghost btn-md"
            :disabled="!canManageApprovers"
            :title="approverManagementDisabledReason"
            @click="showAddWatcher = !showAddWatcher"
          >
            Add Watcher
          </button>
        </div>

        <div v-if="showAddWatcher" class="space-y-3">
          <label for="watcher-search" class="sr-only"
            >Search watcher candidates</label
          >
          <input
            id="watcher-search"
            v-model="watcherSearchQuery"
            class="input w-full"
            placeholder="Search users by name or email…"
          >
          <div
            class="max-h-48 overflow-auto rounded-lg border border-border dark:border-[var(--c-border)] divide-y divide-border/60 dark:divide-[var(--c-border)]/60"
          >
            <label
              v-for="candidate in filteredWatcherCandidates"
              :key="candidate.id"
              class="flex items-center gap-3 px-3 py-2.5 text-sm hover:bg-surface-container-low dark:hover:bg-[var(--c-surface)] cursor-pointer"
            >
              <input
                type="checkbox"
                class="h-4 w-4 accent-primary shrink-0"
                :checked="!!pendingWatcherIds[candidate.id]"
                @change="toggleWatcherCandidate(candidate, $event)"
              >
              <div class="flex-1 min-w-0">
                <p class="font-medium truncate">{{ candidate.label }}</p>
                <p class="text-xs text-muted">
                  {{ candidate.secondary ?? "" }}
                </p>
              </div>
            </label>
            <div
              v-if="!filteredWatcherCandidates.length"
              class="px-3 py-4 text-center text-sm text-muted"
            >
              No matching users found.
            </div>
          </div>
          <div class="flex items-center gap-2">
            <button
              class="btn-primary btn-md"
              :disabled="
                !selectedWatcherCandidateIds.length || isAddingWatchers
              "
              @click="batchAddWatchers"
            >
              {{
                isAddingWatchers
                  ? "Adding…"
                  : `Add ${selectedWatcherCandidateIds.length}`
              }}
            </button>
            <button class="btn-ghost btn-md" @click="cancelAddWatcher">
              Cancel
            </button>
          </div>
        </div>

        <div class="space-y-2">
          <div
            v-for="w in watchers"
            :key="w.id"
            class="flex items-center justify-between rounded-lg border border-border dark:border-[var(--c-border)] p-3"
          >
            <div>
              <p class="text-sm font-semibold">{{ w.userFullName }}</p>
              <p class="text-xs text-muted">{{ w.userEmail }}</p>
            </div>
            <div v-if="canManageApprovers" class="flex items-center gap-2">
              <button
                class="btn-ghost btn-sm"
                @click="promoteWatcherAction(w.userId)"
              >
                Promote to Approver
              </button>
              <button
                class="btn-ghost btn-sm"
                @click="removeWatcherAction(w.userId)"
              >
                Remove
              </button>
            </div>
          </div>
          <div v-if="!watchers.length" class="text-sm text-muted">
            No watchers added yet.
          </div>
        </div>
      </div>
    </section>

    <section v-else-if="tab === 'activity'" class="card p-5">
      <h2 class="font-semibold mb-2">Activity Stream</h2>
      <div v-if="!activity.length" class="text-sm text-muted">
        No activity yet.
      </div>
      <div v-else class="space-y-3">
        <div
          v-for="event in activity"
          :key="event.id"
          class="border border-border dark:border-[var(--c-border)] rounded-xl p-4 bg-surface-container-low/50 dark:bg-[var(--c-surface)]/70"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <p
                class="text-sm font-semibold text-on-surface dark:text-gray-100"
              >
                {{ formatActivityAction(event.actionType) }}
              </p>
              <p class="text-xs text-muted mt-1">
                {{ event.actorFullName ?? "System" }} •
                {{ fmt(event.createdAt) }}
              </p>
            </div>
            <span class="badge badge-draft">{{
              formatActivityBadge(event.actionType)
            }}</span>
          </div>
          <p
            v-if="activitySummary(event)"
            class="mt-3 text-sm text-gray-700 dark:text-gray-300"
          >
            {{ activitySummary(event) }}
          </p>
          <dl
            v-if="activityFields(event).length"
            class="mt-3 grid gap-2 rounded-lg bg-white/80 p-3 text-xs dark:bg-[var(--c-surface)]/50 sm:grid-cols-2"
          >
            <div v-for="field in activityFields(event)" :key="field.label">
              <dt class="font-semibold uppercase tracking-[0.08em] text-muted">
                {{ field.label }}
              </dt>
              <dd class="mt-1 text-sm text-on-surface dark:text-gray-200">
                {{ field.value }}
              </dd>
            </div>
          </dl>
        </div>
      </div>
    </section>

    <section v-else-if="tab === 'uat'" class="card p-5">
      <CrUatPanel
        :request-id="id"
        :approval-status="changeRequest.approvalStatus"
        :workflow-mode="changeRequest.workflowMode"
        @updated="onUatUpdated"
      />
    </section>

    <section v-else-if="tab === 'deployment'" class="card p-5">
      <CrDeploymentPanel
        :request-id="id"
        :created-by="changeRequest.createdBy ?? null"
      />
    </section>

    <section v-else class="card p-5 space-y-4">
      <h2 class="font-semibold">Comments</h2>
      <div class="space-y-3">
        <div
          v-for="comment in comments"
          :id="`comment-${comment.id}`"
          :key="comment.id"
          class="border border-border dark:border-[var(--c-border)] rounded-lg p-3"
          :class="{
            'ring-2 ring-primary/50 bg-primary/5':
              highlightedCommentId === comment.id,
          }"
        >
          <p class="text-xs text-muted">
            {{ comment.author?.fullName ?? "Unknown" }} •
            {{ fmt(comment.createdAt) }}
          </p>
          <div
            class="text-sm mt-2 text-gray-800 dark:text-gray-200 rich-content"
            v-html="normalizeRichTextHtml(comment.body)"
          />
        </div>
        <div v-if="!comments.length" class="text-sm text-muted">
          No comments yet.
        </div>
      </div>

      <div class="space-y-2">
        <div
          class="border border-border dark:border-[var(--c-border)] rounded-lg overflow-hidden"
        >
          <SharedRichTextToolbar
            :editor="commentEditor"
            :request-id="id"
            :upload-attachment="uploadAttachment"
            :on-upload-error="toastError"
          />
          <EditorContent
            :editor="commentEditor"
            class="rich-editor-content min-h-[120px] p-3"
            placeholder="Add a comment. Type @ to mention someone…"
          />
        </div>
        <div class="flex justify-end">
          <button class="btn-primary btn-md" @click="postCommentAction">
            Post Comment
          </button>
        </div>
      </div>
    </section>

    <!-- Reject modal using AppModal for proper focus management -->
    <SharedAppModal
      :open="showReject"
      title="Reject Request"
      @close="showReject = false"
    >
      <div class="space-y-3">
        <p class="text-sm text-muted">
          Provide a reason for rejecting this change request.
        </p>
        <div>
          <label for="reject-reason" class="field-label"
            >Reason <span class="text-danger">*</span></label
          >
          <textarea
            id="reject-reason"
            v-model="rejectReason"
            class="input mt-1"
            rows="4"
            placeholder="Describe why this change request is being rejected…"
          />
        </div>
      </div>
      <template #footer>
        <button class="btn-ghost btn-md" @click="showReject = false">
          Cancel
        </button>
        <button class="btn-primary btn-md" @click="rejectCr">
          Confirm Reject
        </button>
      </template>
    </SharedAppModal>

    <!-- Sticky save bar (visible when editing) -->
    <Transition
      enter-active-class="transition duration-200 ease-out"
      enter-from-class="translate-y-full opacity-0"
      enter-to-class="translate-y-0 opacity-100"
      leave-active-class="transition duration-150 ease-in"
      leave-from-class="translate-y-0 opacity-100"
      leave-to-class="translate-y-full opacity-0"
    >
      <div
        v-if="isEditing"
        class="fixed bottom-0 left-0 md:left-56 right-0 z-20 bg-white/95 dark:bg-[var(--c-chrome)]/95 backdrop-blur-sm border-t border-outline-variant/50 dark:border-[var(--c-border)] px-6 py-3 flex items-center justify-between gap-3 shadow-[0_-2px_8px_rgba(0,35,111,0.06)]"
      >
        <p class="text-sm text-muted hidden sm:block">
          You have unsaved changes
        </p>
        <div class="flex items-center gap-2">
          <button class="btn-ghost btn-md" @click="cancelEdit">Discard</button>
          <button
            class="btn-primary btn-md"
            :disabled="isSaving"
            @click="saveEditAction"
          >
            {{ isSaving ? "Saving…" : "Save Changes" }}
          </button>
        </div>
      </div>
    </Transition>
  </div>

  <div v-else class="space-y-6 py-8">
    <div class="space-y-2">
      <SharedFieldSkeleton height-class="h-4" class="w-20" />
      <SharedFieldSkeleton height-class="h-8" class="w-96" />
      <SharedFieldSkeleton height-class="h-4" class="w-64" />
    </div>
    <SharedFieldSkeleton height-class="h-16" rounded />
    <SharedFieldSkeleton height-class="h-48" rounded />
    <SharedFieldSkeleton height-class="h-32" rounded />
  </div>
</template>

<script setup lang="ts">
import type {
  ActivityEntry,
  ApproverCandidate,
  Attachment,
  ChangeRequest,
  ChangeRequestCustomFieldValue,
  Comment,
  CrApprover,
  CrWatcher,
  CustomFieldDefinition,
  Group,
} from "~/types";
import { EditorContent, useEditor } from "@tiptap/vue-3";
import { buildMentionExtension } from "~/composables/useMentions";
import FlatPickr from "vue-flatpickr-component";
import {
  buildRichTextExtensions,
  normalizeRichTextHtml,
} from "~/composables/richText";
import { buildActivitySummary } from "~/composables/activitySummary";

definePageMeta({ middleware: "auth" });

const changeRequest = ref<ChangeRequest | null>(null);

useHead(
  computed(() => ({
    title: changeRequest.value
      ? `${changeRequest.value.title} — Audita`
      : "Request — Audita",
  })),
);

const { error: toastError } = useToast();
const auth = useAuthStore();
const api = useApi();

const route = useRoute();
const id = computed(() => String(route.params.id));
const {
  get,
  update,
  submit,
  cancel,
  approve,
  reject,
  listApprovers,
  addApprover,
  addApproverGroup,
  removeApprover,
  reorderApprovers,
  searchApproverCandidates,
  listCustomFields,
  saveCustomFields,
  listAttachments,
  uploadAttachment,
  downloadAttachment,
  listActivity,
  listComments,
  postComment,
  listActiveGroups,
  getLinkedRequests,
  upsertLinks,
  markComplete,
  getDeployment,
  listWatchers,
  addWatchers,
  removeWatcher,
  promoteWatcher,
  demoteApprover,
} = useChangeRequests();

const approvers = ref<CrApprover[]>([]);
const customFields = ref<ChangeRequestCustomFieldValue[]>([]);
const fieldDefinitions = ref<CustomFieldDefinition[]>([]);
const localFieldValues = ref<Record<string, string>>({});
const attachments = ref<Attachment[]>([]);
const activity = ref<ActivityEntry[]>([]);
const comments = ref<Comment[]>([]);
const activeGroups = ref<Group[]>([]);
const tab = ref<string>("details");
const highlightedCommentId = ref<string | null>(null);
const editLinkedRequestIds = ref<string[]>([]);
const linkedRequestIds = ref<string[]>([]);

const commentEditor = useEditor({
  extensions: [
    ...buildRichTextExtensions("Add a comment. Type @ to mention someone…"),
    buildMentionExtension(),
  ],
});

const sortedApprovers = computed(() =>
  [...approvers.value].sort((left, right) => left.position - right.position),
);
const recordedVotes = computed(() =>
  sortedApprovers.value.filter((approver) => approver.status !== "PENDING"),
);
const isCreator = computed(
  () => !!changeRequest.value && changeRequest.value.createdBy === auth.userId,
);
const canEditCR = computed(() => {
  if (changeRequest.value?.completionStatus === "COMPLETED") return false;
  if (changeRequest.value?.status !== "DRAFT") return false;
  return isCreator.value || auth.isAdmin || auth.isSuperAdmin;
});
const creatorCanSelfApprove = computed(
  () => auth.isSuperAdmin || auth.role === "Admin",
);
const canCancel = computed(() => {
  if (!changeRequest.value) {
    return false;
  }
  return (
    changeRequest.value.status === "DRAFT" ||
    changeRequest.value.status === "PENDING_APPROVAL"
  );
});
const canManageApprovers = computed(() => {
  if (changeRequest.value?.completionStatus === "COMPLETED") return false;
  if (!auth.hasPermission("cr.manage_participants")) return false;
  return isCreator.value || auth.isAdmin || auth.isSuperAdmin;
});
const approverManagementDisabledReason = computed(() => {
  if (canManageApprovers.value) {
    return undefined;
  }
  if (!changeRequest.value) {
    return "Approver management is unavailable while loading this change request.";
  }
  if (changeRequest.value.completionStatus === "COMPLETED") {
    return "This request is completed and read-only.";
  }
  if (!auth.hasPermission("cr.manage_participants")) {
    return "You do not have permission to manage participants.";
  }
  return "Only the requester or an admin can manage approvers.";
});

function canRemoveApprover(approver: CrApprover) {
  if (!canManageApprovers.value) {
    return false;
  }
  return approver.status === "PENDING";
}

function approverRowDisabledReason(approver: CrApprover) {
  if (!canManageApprovers.value) {
    return approverManagementDisabledReason.value;
  }
  if (approver.status !== "PENDING") {
    return "Approvers who already voted cannot be removed.";
  }
  return `Remove ${approver.userFullName}`;
}
const isApprover = computed(() =>
  approvers.value.some((approver) => approver.userId === auth.userId),
);
const canSeeApprovalActions = computed(() => {
  if (changeRequest.value?.status !== "PENDING_APPROVAL") return false;
  if (!auth.hasPermission("cr.approve")) return false;
  return auth.isAdmin || auth.isSuperAdmin || isApprover.value;
});

const canCastVote = computed(() => {
  if (
    !changeRequest.value ||
    changeRequest.value.status !== "PENDING_APPROVAL"
  ) {
    return false;
  }
  if (!auth.hasPermission("cr.approve")) {
    return false;
  }
  if (isCreator.value && !creatorCanSelfApprove.value) {
    return false;
  }
  if (auth.isSuperAdmin || auth.isAdmin) {
    return true;
  }

  const selfApprover = sortedApprovers.value.find(
    (approver) =>
      approver.userId === auth.userId && approver.status === "PENDING",
  );
  if (!selfApprover) {
    return false;
  }
  if (changeRequest.value.approvalType !== "LINEAR") {
    return true;
  }

  return (
    sortedApprovers.value.find((approver) => approver.status === "PENDING")
      ?.id === selfApprover.id
  );
});
const approvalDisabledReason = computed(() => {
  if (canCastVote.value) {
    return undefined;
  }
  if (isCreator.value && !creatorCanSelfApprove.value) {
    return "Request creators cannot approve or reject their own change request.";
  }
  return "You cannot take approval action in the current workflow state.";
});

const needsApproverAttention = computed(
  () => changeRequest.value?.status === "DRAFT" && approvers.value.length < 1,
);

const canSubmitDraft = computed(
  () =>
    changeRequest.value?.status === "DRAFT" && !needsApproverAttention.value,
);

const submitDisabledReason = computed(() => {
  if (!changeRequest.value) {
    return undefined;
  }
  if (changeRequest.value.status !== "DRAFT") {
    return "Only draft change requests can be submitted.";
  }
  if (needsApproverAttention.value) {
    return "Add at least one approver before submitting this change request.";
  }
  return undefined;
});

// ── Tab list with counts ────────────────────────────────────────────────────
const isDeliveryPipeline = computed(
  () => changeRequest.value?.workflowMode === "DELIVERY_PIPELINE",
);

const crTabs = computed(() => {
  const tabs = [
    { key: "details", label: "Details" },
    { key: "approvers", label: "Approvers", count: approvers.value.length },
  ];
  if (isDeliveryPipeline.value) {
    tabs.push(
      { key: "uat", label: "UAT" },
      { key: "deployment", label: "Deployment" },
    );
  }
  tabs.push(
    { key: "activity", label: "Activity", count: activity.value.length },
    { key: "comments", label: "Comments", count: comments.value.length },
  );
  return tabs;
});

const tabKeys = computed(() => crTabs.value.map((t) => t.key));

function onTabKeyDown(e: KeyboardEvent, key: string) {
  const keys = tabKeys.value;
  const idx = keys.indexOf(key);
  if (e.key === "ArrowRight") {
    e.preventDefault();
    const next = (idx + 1) % keys.length;
    const nextKey = keys[next];
    if (nextKey) {
      tab.value = nextKey;
    }
  } else if (e.key === "ArrowLeft") {
    e.preventDefault();
    const prev = (idx - 1 + keys.length) % keys.length;
    const prevKey = keys[prev];
    if (prevKey) {
      tab.value = prevKey;
    }
  } else if (e.key === "Home") {
    e.preventDefault();
    const firstKey = keys[0];
    if (firstKey) {
      tab.value = firstKey;
    }
  } else if (e.key === "End") {
    e.preventDefault();
    const lastKey = keys[keys.length - 1];
    if (lastKey) {
      tab.value = lastKey;
    }
  }
}

const showAddApprover = ref(false);
const approverSearchQuery = ref("");
const approverCandidates = ref<ApproverCandidate[]>([]);
const isSavingApprovers = ref(false);

interface ApproverSnapshot {
  [id: string]: { position: number };
}

const originalApproverState = ref<ApproverSnapshot>({});
const approverDirty = ref(false);

function snapshotApproverState() {
  const snap: ApproverSnapshot = {};
  for (const a of approvers.value) {
    snap[a.id] = { position: a.position };
  }
  originalApproverState.value = snap;
  approverDirty.value = false;
}

const hasApproverChanges = computed(() => approverDirty.value);

interface PendingApprover {
  id: string;
  kind: "USER" | "GROUP";
  label: string;
  role: string | null;
}

const pendingSelection = ref<Record<string, PendingApprover>>({});

const existingApproverIds = computed(() => {
  const ids = new Set<string>();
  for (const a of approvers.value) {
    if (a.userId) ids.add(a.userId);
  }
  return ids;
});

const availableCandidates = computed(() =>
  approverCandidates.value.filter(
    (c) =>
      c.kind === "GROUP" ||
      (!existingApproverIds.value.has(c.id) &&
        c.id !== auth.userId &&
        c.role !== "Auditor"),
  ),
);

const filteredCandidates = computed(() => {
  const q = approverSearchQuery.value.trim().toLowerCase();
  if (!q) return availableCandidates.value;
  return availableCandidates.value.filter(
    (c) =>
      c.label.toLowerCase().includes(q) ||
      (c.secondary && c.secondary.toLowerCase().includes(q)),
  );
});

const selectedCandidateIds = computed(() =>
  Object.keys(pendingSelection.value),
);

// ── Watchers ─────────────────────────────────────────────────────────────────
const watchers = ref<CrWatcher[]>([]);
const showAddWatcher = ref(false);
const watcherSearchQuery = ref("");
const watcherCandidates = ref<ApproverCandidate[]>([]);
const pendingWatcherIds = ref<Record<string, ApproverCandidate>>({});
const isAddingWatchers = ref(false);

const existingWatcherUserIds = computed(() => {
  const ids = new Set<string>();
  for (const w of watchers.value) {
    ids.add(w.userId);
  }
  return ids;
});

const filteredWatcherCandidates = computed(() => {
  const available = watcherCandidates.value.filter(
    (c) =>
      c.kind === "GROUP" ||
      (!existingApproverIds.value.has(c.id) &&
        !existingWatcherUserIds.value.has(c.id) &&
        c.id !== auth.userId &&
        c.role !== "Auditor"),
  );
  const q = watcherSearchQuery.value.trim().toLowerCase();
  if (!q) return available;
  return available.filter(
    (c) =>
      c.label.toLowerCase().includes(q) ||
      (c.secondary && c.secondary.toLowerCase().includes(q)),
  );
});

const selectedWatcherCandidateIds = computed(() =>
  Object.keys(pendingWatcherIds.value),
);

const copied = ref(false);
async function copyUrl() {
  try {
    await navigator.clipboard.writeText(window.location.href);
    copied.value = true;
    setTimeout(() => {
      copied.value = false;
    }, 2000);
  } catch {
    toastError("Unable to copy URL to clipboard.");
  }
}

const fileInput = ref<HTMLInputElement | null>(null);

const showReject = ref(false);
const rejectReason = ref("");
const draggingApproverId = ref<string | null>(null);

// ── Edit mode ───────────────────────────────────────────────────────────────
const isEditing = ref(false);
const isSaving = ref(false);

const editForm = reactive({
  title: "",
  priority: "",
  riskLevel: "",
  approvalType: "",
  workflowMode: "",
  requestGroupId: "",
  destinationGroupId: "",
  category: "",
  scheduledStartDate: "",
  scheduledStartTime: "",
  scheduledEndDate: "",
  scheduledEndTime: "",
  affectedSystems: [] as string[],
});

// ── Edit affected-systems tag input ────────────────────────────────────────
const editAffectedSystemsInputRef = ref<HTMLInputElement | null>(null);
const editAffectedSystemsTagInput = ref("");

function addEditAffectedSystem() {
  const val = editAffectedSystemsTagInput.value.replaceAll(",", "").trim();
  if (val && !editForm.affectedSystems.includes(val)) {
    editForm.affectedSystems.push(val);
  }
  editAffectedSystemsTagInput.value = "";
}

function removeEditAffectedSystem(sys: string) {
  editForm.affectedSystems = editForm.affectedSystems.filter((s) => s !== sys);
}

function onEditAffectedSystemsKeydown(e: KeyboardEvent) {
  if (e.key === ",") {
    e.preventDefault();
    addEditAffectedSystem();
  }
}

function onEditAffectedSystemsBackspace() {
  if (!editAffectedSystemsTagInput.value && editForm.affectedSystems.length) {
    editForm.affectedSystems.pop();
  }
}

const editEditor = useEditor({
  extensions: buildRichTextExtensions(
    "Describe scope, rollout plan, and risk controls...",
  ),
  editorProps: {
    attributes: {
      class:
        "prose dark:prose-invert max-w-none focus:outline-none min-h-[8rem]",
    },
  },
});

const datePickerConfig = {
  dateFormat: "Y-m-d",
  allowInput: false,
  clickOpens: true,
  disableMobile: true,
};

const timePickerConfig = {
  enableTime: true,
  noCalendar: true,
  dateFormat: "H:i",
  time_24hr: true,
  allowInput: false,
  clickOpens: true,
  disableMobile: true,
};

const endDatePickerConfig = computed(() => ({
  ...datePickerConfig,
  minDate: editForm.scheduledStartDate || undefined,
}));

function combineParts(dateStr: string, timeStr: string): Date | null {
  if (!dateStr) return null;
  const parts = dateStr.split("-");
  if (parts.length !== 3) {
    return null;
  }

  const year = Number(parts[0]);
  const month = Number(parts[1]);
  const day = Number(parts[2]);
  if (Number.isNaN(year) || Number.isNaN(month) || Number.isNaN(day)) {
    return null;
  }

  const timeParts = timeStr ? timeStr.split(":") : [];
  const hours = Number(timeParts[0] ?? 0);
  const minutes = Number(timeParts[1] ?? 0);
  if (Number.isNaN(hours) || Number.isNaN(minutes)) {
    return null;
  }

  return new Date(year, month - 1, day, hours, minutes, 0, 0);
}

function onEditStartChange() {
  const start = combineParts(
    editForm.scheduledStartDate,
    editForm.scheduledStartTime,
  );
  const end = combineParts(
    editForm.scheduledEndDate,
    editForm.scheduledEndTime,
  );
  if (start && end && end <= start) {
    editForm.scheduledEndDate = "";
    editForm.scheduledEndTime = "";
  }
}

function enterEditMode() {
  if (!changeRequest.value) return;
  const cr = changeRequest.value;
  editForm.title = cr.title;
  editForm.priority = cr.priority;
  editForm.riskLevel = cr.riskLevel;
  editForm.approvalType = cr.approvalType;
  editForm.workflowMode = cr.workflowMode ?? "";
  editForm.requestGroupId = cr.requestGroupId ?? "";
  editForm.destinationGroupId = cr.destinationGroupId ?? "";
  editForm.category = cr.category ?? "";
  if (cr.scheduledStart) {
    const s = new Date(cr.scheduledStart);
    editForm.scheduledStartDate = `${s.getFullYear()}-${String(s.getMonth() + 1).padStart(2, "0")}-${String(s.getDate()).padStart(2, "0")}`;
    editForm.scheduledStartTime = `${String(s.getHours()).padStart(2, "0")}:${String(s.getMinutes()).padStart(2, "0")}`;
  } else {
    editForm.scheduledStartDate = "";
    editForm.scheduledStartTime = "";
  }
  if (cr.scheduledEnd) {
    const e = new Date(cr.scheduledEnd);
    editForm.scheduledEndDate = `${e.getFullYear()}-${String(e.getMonth() + 1).padStart(2, "0")}-${String(e.getDate()).padStart(2, "0")}`;
    editForm.scheduledEndTime = `${String(e.getHours()).padStart(2, "0")}:${String(e.getMinutes()).padStart(2, "0")}`;
  } else {
    editForm.scheduledEndDate = "";
    editForm.scheduledEndTime = "";
  }
  editForm.affectedSystems = cr.affectedSystems.slice();
  editEditor.value?.commands.setContent(cr.description ?? "");
  editLinkedRequestIds.value = linkedRequestIds.value.slice();
  isEditing.value = true;
}

function cancelEdit() {
  isEditing.value = false;
}

async function saveEditAction() {
  if (!changeRequest.value || !editForm.title.trim()) {
    toastError("Title is required.");
    return;
  }
  isSaving.value = true;
  try {
    const payload: Record<string, unknown> = {
      title: editForm.title.trim(),
      description: editEditor.value?.getHTML() ?? null,
      priority: editForm.priority,
      riskLevel: editForm.riskLevel,
      approvalType: editForm.approvalType,
      workflowMode: editForm.workflowMode || null,
      requestGroupId: editForm.requestGroupId || null,
      destinationGroupId: editForm.destinationGroupId || null,
      category: editForm.category.trim() || null,
      scheduledStart:
        combineParts(
          editForm.scheduledStartDate,
          editForm.scheduledStartTime,
        )?.toISOString() ?? null,
      scheduledEnd:
        combineParts(
          editForm.scheduledEndDate,
          editForm.scheduledEndTime,
        )?.toISOString() ?? null,
      affectedSystems: editForm.affectedSystems,
    };
    changeRequest.value = await update(id.value, payload);
    await saveCustomFieldsAction();
    if (editLinkedRequestIds.value !== linkedRequestIds.value) {
      await upsertLinks(id.value, editLinkedRequestIds.value);
      linkedRequestIds.value = editLinkedRequestIds.value.slice();
    }
    isEditing.value = false;
  } catch (err: unknown) {
    toastError(resolveApiErrorMessage(err, "Failed to save changes."));
  } finally {
    isSaving.value = false;
  }
}

const loading = ref(true);

async function loadAll() {
  try {
    const [
      cr,
      approverList,
      savedFields,
      definitions,
      attachmentList,
      activityList,
      commentList,
      groupList,
      linkedIds,
      watcherList,
    ] = await Promise.all([
      get(id.value),
      listApprovers(id.value),
      listCustomFields(id.value),
      api<CustomFieldDefinition[]>("/api/v1/admin/custom-fields"),
      listAttachments(id.value),
      listActivity(id.value),
      listComments(id.value),
      listActiveGroups().catch(() => [] as Group[]),
      getLinkedRequests(id.value).catch(() => [] as string[]),
      listWatchers(id.value).catch(() => [] as CrWatcher[]),
    ]);
    changeRequest.value = cr;
    approvers.value = approverList;
    snapshotApproverState();
    customFields.value = savedFields;
    fieldDefinitions.value = definitions;
    attachments.value = attachmentList;
    activity.value = activityList;
    comments.value = commentList;
    activeGroups.value = groupList;
    linkedRequestIds.value = linkedIds;
    watchers.value = watcherList;
    const valueMap: Record<string, string> = {};
    for (const def of definitions) {
      const saved = savedFields.find((field) => field.fieldId === def.id);
      valueMap[def.id] = saved?.value ?? "";
    }
    localFieldValues.value = valueMap;
    await loadDeploymentStatus();
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Failed to load change request details."),
    );
  } finally {
    loading.value = false;
  }
}

function fmt(value: string | null) {
  return formatDateTimeInTenantTimezone(value);
}

function formatEnumLabel(value: string | null | undefined) {
  if (!value) {
    return "—";
  }

  const normalized = value.replace(/^CR_/, "CHANGE_REQUEST_");
  return normalized
    .split("_")
    .filter(Boolean)
    .map((segment) => {
      if (segment === "CHANGE") {
        return "Change";
      }
      if (segment === "REQUEST") {
        return "Request";
      }
      return segment.charAt(0) + segment.slice(1).toLowerCase();
    })
    .join(" ");
}

function formatActivityAction(actionType: string) {
  return formatEnumLabel(actionType);
}

function formatActivityBadge(actionType: string) {
  return actionType.startsWith("CR_") ? "Workflow" : "Event";
}

function formatActivityValue(value: unknown) {
  if (value === null || value === undefined || value === "") {
    return "—";
  }
  if (typeof value === "string") {
    return value.includes("_") ? formatEnumLabel(value) : value;
  }
  return String(value);
}

function activitySummary(event: ActivityEntry) {
  return buildActivitySummary(event);
}

function activityFields(event: ActivityEntry) {
  if (!event.payload) {
    return [];
  }
  return Object.entries(event.payload)
    .filter(
      ([key, value]) =>
        !key.endsWith("Id") &&
        key !== "reason" &&
        key !== "count" &&
        value !== null &&
        value !== undefined,
    )
    .map(([key, value]) => ({
      label: formatEnumLabel(key),
      value: formatActivityValue(value),
    }));
}

function extractErrorMessage(error: unknown, fallback: string) {
  return resolveApiErrorMessage(error, fallback);
}

async function saveCustomFieldsAction() {
  if (!fieldDefinitions.value.length) {
    return;
  }
  const fields = fieldDefinitions.value.map((def) => ({
    fieldId: def.id,
    // Convert empty string to null so the backend stores absence of value cleanly.
    value: localFieldValues.value[def.id] || null,
  }));
  customFields.value = await saveCustomFields(id.value, fields);
  activity.value = await listActivity(id.value);
}

const ALLOWED_EXTENSIONS = new Set([
  "png",
  "jpg",
  "jpeg",
  "docx",
  "xlsx",
  "pdf",
]);
const ALLOWED_MIME_TYPES = new Set([
  "image/png",
  "image/jpeg",
  "application/pdf",
  "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
  "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
]);

const uploadError = ref<string | null>(null);
const isUploading = ref(false);

function isFileTypeAllowed(file: File): boolean {
  const ext = file.name.split(".").pop()?.toLowerCase() ?? "";
  return ALLOWED_EXTENSIONS.has(ext) && ALLOWED_MIME_TYPES.has(file.type);
}

async function uploadSelected(file: File | null) {
  if (!isEditing.value || changeRequest.value?.status !== "DRAFT") {
    const msg =
      "Enter Edit mode to upload attachments for this change request.";
    uploadError.value = msg;
    toastError(msg);
    return;
  }
  if (!file) {
    return;
  }
  if (!isFileTypeAllowed(file)) {
    const msg = "Only PNG, JPG, DOCX, XLSX, and PDF files are permitted.";
    uploadError.value = msg;
    toastError(msg);
    return;
  }
  uploadError.value = null;
  isUploading.value = true;
  try {
    await uploadAttachment(id.value, file);
    attachments.value = await listAttachments(id.value);
    activity.value = await listActivity(id.value);
  } catch (err: unknown) {
    const message = resolveApiErrorMessage(
      err,
      "Upload failed. Please try again.",
    );
    uploadError.value = message;
    toastError(message);
  } finally {
    isUploading.value = false;
  }
}

async function handleDownload(attachmentId: string, fileName: string) {
  try {
    await downloadAttachment(id.value, attachmentId, fileName);
  } catch {
    toastError("Download failed. Please try again.");
  }
}

function onSelectUpload(event: Event) {
  const target = event.target as HTMLInputElement;
  const files = target.files;
  if (files && files.length) {
    for (let i = 0; i < files.length; i++) {
      uploadSelected(files.item(i));
    }
  }
  target.value = "";
}

function onDropUpload(event: DragEvent) {
  const files = event.dataTransfer?.files;
  if (files && files.length) {
    for (let i = 0; i < files.length; i++) {
      uploadSelected(files.item(i));
    }
  }
}

function formatSize(bytes: number) {
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

async function submitCr() {
  if (!canSubmitDraft.value) {
    if (needsApproverAttention.value) {
      tab.value = "approvers";
    }
    toastError(
      submitDisabledReason.value ?? "Unable to submit this change request.",
    );
    return;
  }
  try {
    changeRequest.value = await submit(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Unable to submit this change request."),
    );
  }
}

async function cancelCr() {
  try {
    await cancel(id.value);
    changeRequest.value = await get(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Unable to cancel this change request."),
    );
  }
}

async function approveCr() {
  try {
    changeRequest.value = await approve(id.value);
    approvers.value = await listApprovers(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Unable to approve this change request."),
    );
  }
}

async function rejectCr() {
  if (!rejectReason.value.trim()) {
    toastError("A rejection reason is required.");
    return;
  }
  try {
    changeRequest.value = await reject(id.value, rejectReason.value);
    showReject.value = false;
    rejectReason.value = "";
    approvers.value = await listApprovers(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Unable to reject this change request."),
    );
  }
}

async function batchAddApprovers() {
  const selections = Object.values(pendingSelection.value);
  if (!selections.length || !canManageApprovers.value) {
    return;
  }

  isSavingApprovers.value = true;
  try {
    for (const sel of selections) {
      if (sel.kind === "USER") {
        await addApprover(id.value, { userId: sel.id });
      } else {
        await addApproverGroup(id.value, {
          groupId: sel.id,
          isRequired: false,
        });
      }
    }

    approvers.value = await listApprovers(id.value);
    snapshotApproverState();
    activity.value = await listActivity(id.value);
    resetAddApproverPanel();
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to add approvers."));
  } finally {
    isSavingApprovers.value = false;
  }
}

function resetAddApproverPanel() {
  showAddApprover.value = false;
  approverSearchQuery.value = "";
  pendingSelection.value = {};
}

function cancelAddApprover() {
  resetAddApproverPanel();
}

async function loadApproverCandidates() {
  if (!approverCandidates.value.length) {
    approverCandidates.value = await searchApproverCandidates("", 50);
  }
}

function filterApproverCandidates() {
  // filteredCandidates computed handles filtering; just trigger reactivity
}

function toggleCandidate(candidate: ApproverCandidate, event: Event) {
  const checked = (event.target as HTMLInputElement).checked;
  if (checked) {
    pendingSelection.value[candidate.id] = {
      id: candidate.id,
      kind: candidate.kind,
      label: candidate.label,
      role: candidate.role,
    };
  } else {
    const { [candidate.id]: _removed, ...copy } = pendingSelection.value;
    pendingSelection.value = copy;
  }
}

function removePendingSelection(candidateId: string) {
  const { [candidateId]: _removed, ...copy } = pendingSelection.value;
  pendingSelection.value = copy;
}

async function removeApproverAction(approverId: string) {
  if (!canManageApprovers.value) {
    toastError(
      approverManagementDisabledReason.value ??
        "Approvers cannot be changed right now.",
    );
    return;
  }
  try {
    await removeApprover(id.value, approverId);
    approvers.value = await listApprovers(id.value);
    snapshotApproverState();
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to remove approver."));
  }
}

async function demoteApproverAction(approverId: string) {
  if (!canManageApprovers.value) {
    toastError(
      approverManagementDisabledReason.value ??
        "Approvers cannot be changed right now.",
    );
    return;
  }
  try {
    await demoteApprover(id.value, approverId);
    approvers.value = await listApprovers(id.value);
    watchers.value = await listWatchers(id.value);
    snapshotApproverState();
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to demote approver."));
  }
}

function toggleWatcherCandidate(candidate: ApproverCandidate, event: Event) {
  const checked = (event.target as HTMLInputElement).checked;
  if (checked) {
    pendingWatcherIds.value = {
      ...pendingWatcherIds.value,
      [candidate.id]: candidate,
    };
  } else {
    pendingWatcherIds.value = Object.fromEntries(
      Object.entries(pendingWatcherIds.value).filter(
        ([key]) => key !== candidate.id,
      ),
    );
  }
}

function cancelAddWatcher() {
  showAddWatcher.value = false;
  watcherSearchQuery.value = "";
  pendingWatcherIds.value = {};
}

async function batchAddWatchers() {
  if (!selectedWatcherCandidateIds.value.length || !canManageApprovers.value) {
    return;
  }
  const selections = Object.values(pendingWatcherIds.value);
  const userIds = selections
    .filter((candidate) => candidate.kind === "USER")
    .map((candidate) => candidate.id);
  const groupIds = selections
    .filter((candidate) => candidate.kind === "GROUP")
    .map((candidate) => candidate.id);

  isAddingWatchers.value = true;
  try {
    watchers.value = await addWatchers(id.value, userIds, groupIds);
    activity.value = await listActivity(id.value);
    cancelAddWatcher();
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to add watchers."));
  } finally {
    isAddingWatchers.value = false;
  }
}

async function removeWatcherAction(userId: string) {
  if (!canManageApprovers.value) {
    return;
  }
  try {
    await removeWatcher(id.value, userId);
    watchers.value = watchers.value.filter((w) => w.userId !== userId);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to remove watcher."));
  }
}

async function promoteWatcherAction(userId: string) {
  if (!canManageApprovers.value) {
    return;
  }
  try {
    await promoteWatcher(id.value, userId);
    approvers.value = await listApprovers(id.value);
    watchers.value = await listWatchers(id.value);
    snapshotApproverState();
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to promote watcher."));
  }
}

async function moveUp(approverId: string) {
  if (!canManageApprovers.value) {
    toastError(
      approverManagementDisabledReason.value ??
        "Approvers cannot be changed right now.",
    );
    return;
  }
  const order = [...approvers.value]
    .sort((a, b) => a.position - b.position)
    .map((a) => a.id);
  const index = order.indexOf(approverId);
  if (index <= 0) {
    return;
  }
  const previous = order[index - 1];
  if (!previous) {
    return;
  }
  order[index - 1] = approverId;
  order[index] = previous;
  await applyApproverOrder(order);
}

async function moveDown(approverId: string) {
  if (!canManageApprovers.value) {
    toastError(
      approverManagementDisabledReason.value ??
        "Approvers cannot be changed right now.",
    );
    return;
  }
  const order = [...approvers.value]
    .sort((a, b) => a.position - b.position)
    .map((a) => a.id);
  const index = order.indexOf(approverId);
  if (index < 0 || index >= order.length - 1) {
    return;
  }
  const next = order[index + 1];
  if (!next) {
    return;
  }
  order[index + 1] = approverId;
  order[index] = next;
  await applyApproverOrder(order);
}

function onApproverDragStart(approverId: string) {
  if (!canManageApprovers.value) {
    return;
  }
  draggingApproverId.value = approverId;
}

function onApproverDragEnd() {
  draggingApproverId.value = null;
}

async function onApproverDrop(targetApproverId: string) {
  if (!canManageApprovers.value || !draggingApproverId.value) {
    return;
  }

  const sourceApproverId = draggingApproverId.value;
  draggingApproverId.value = null;
  if (sourceApproverId === targetApproverId) {
    return;
  }

  const order = sortedApprovers.value.map((approver) => approver.id);
  const sourceIndex = order.indexOf(sourceApproverId);
  const targetIndex = order.indexOf(targetApproverId);
  if (sourceIndex < 0 || targetIndex < 0) {
    return;
  }

  order.splice(sourceIndex, 1);
  order.splice(targetIndex, 0, sourceApproverId);
  await applyApproverOrder(order);
}

async function applyApproverOrder(order: string[]) {
  try {
    approvers.value = await reorderApprovers(id.value, order);
    snapshotApproverState();
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to reorder approvers."));
    approvers.value = await listApprovers(id.value);
  }
}

async function postCommentAction() {
  if (!commentEditor.value) return;
  const body = commentEditor.value.getHTML().trim();
  const textContent = commentEditor.value.getText().trim();
  if (!textContent) {
    return;
  }
  try {
    await postComment(id.value, body);
    commentEditor.value.commands.clearContent();
    comments.value = await listComments(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(extractErrorMessage(error, "Unable to post your comment."));
  }
}

onMounted(() => {
  loadAll();

  const commentId = route.query.commentId as string | undefined;
  if (commentId) {
    scrollToCommentAfterLoad(commentId);
  }
});

function scrollToCommentAfterLoad(commentId: string) {
  const maxAttempts = 20;
  let attempts = 0;
  const timer = setInterval(() => {
    attempts++;
    const el = document.getElementById(`comment-${commentId}`);
    if (el) {
      clearInterval(timer);
      el.scrollIntoView({ behavior: "smooth", block: "center" });
      highlightedCommentId.value = commentId;
      setTimeout(() => {
        if (highlightedCommentId.value === commentId) {
          highlightedCommentId.value = null;
        }
      }, 4000);
      return;
    }
    if (attempts >= maxAttempts) {
      clearInterval(timer);
    }
  }, 200);

  onBeforeUnmount(() => clearInterval(timer));
}

watch(
  () => [editForm.scheduledStartDate, editForm.scheduledStartTime],
  () => onEditStartChange(),
);

watch(showAddApprover, async (isOpen) => {
  if (!isOpen) {
    return;
  }
  await loadApproverCandidates();
});

watch(showAddWatcher, async (isOpen) => {
  if (!isOpen) {
    return;
  }
  if (!watcherCandidates.value.length) {
    watcherCandidates.value = await searchApproverCandidates("", 50);
  }
});

const deploymentDone = ref(false);

async function loadDeploymentStatus() {
  if (changeRequest.value?.workflowMode !== "DELIVERY_PIPELINE") return;
  try {
    const deployment = await getDeployment(id.value);
    deploymentDone.value = deployment.status === "COMPLETED";
  } catch {
    deploymentDone.value = false;
  }
}

async function onMarkComplete() {
  try {
    changeRequest.value = await markComplete(id.value);
    activity.value = await listActivity(id.value);
  } catch (error: unknown) {
    toastError(
      extractErrorMessage(error, "Unable to mark this request as complete."),
    );
  }
}

async function onUatUpdated() {
  activity.value = await listActivity(id.value);
}
</script>

<style scoped>
.approver-list-move {
  transition: transform 0.35s cubic-bezier(0.4, 0, 0.2, 1);
}

.approver-list-enter-active {
  transition: all 0.3s ease-out;
}

.approver-list-leave-active {
  transition: all 0.2s ease-in;
  position: absolute;
}

.approver-list-enter-from {
  opacity: 0;
  transform: translateX(-20px);
}

.approver-list-leave-to {
  opacity: 0;
  transform: translateX(20px);
}
</style>
