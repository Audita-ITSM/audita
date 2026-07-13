<script setup lang="ts">
import type { Editor } from "@tiptap/vue-3";
import type { Attachment } from "~/types";
import { normalizeLinkHref } from "~/composables/richText";

const props = defineProps<{
  editor: Editor | null | undefined;
  requestId?: string;
  uploadAttachment?: (
    requestId: string,
    file: File,
  ) => Promise<Attachment>;
  onUploadError?: (message: string) => void;
}>();

const imageInput = ref<HTMLInputElement | null>(null);
const documentInput = ref<HTMLInputElement | null>(null);

function run(command: () => boolean) {
  command();
}

function canRun(command: () => boolean) {
  return props.editor ? command() : false;
}

function isActive(nameOrAttributes: string | Record<string, unknown>, attributes?: Record<string, unknown>) {
  return props.editor?.isActive(nameOrAttributes as never, attributes) ?? false;
}

function hasServerUpload() {
  return Boolean(props.requestId && props.uploadAttachment);
}

function buildAttachmentDownloadUrl(attachmentId: string) {
  return `/api/v1/change-requests/${props.requestId}/attachments/${attachmentId}/download`;
}

function reportUploadError(message: string) {
  if (props.onUploadError) {
    props.onUploadError(message);
    return;
  }
  console.error(message);
}

function setLink() {
  if (!props.editor) {
    return;
  }
  const previousHref = props.editor.getAttributes("link").href as string | undefined;
  const input = globalThis.prompt("Enter URL", previousHref ?? "https://");
  if (input == null) {
    return;
  }
  const normalizedHref = normalizeLinkHref(input);
  if (!normalizedHref) {
    props.editor.chain().focus().unsetLink().run();
    return;
  }
  props.editor
    .chain()
    .focus()
    .extendMarkRange("link")
    .setLink({
      href: normalizedHref,
      rel: "noopener noreferrer nofollow",
      target: "_blank",
    })
    .run();
}

function setDocumentLink() {
  if (!props.editor) {
    return;
  }
  const urlInput = globalThis.prompt("Enter document URL", "https://");
  if (urlInput == null) {
    return;
  }
  const href = normalizeLinkHref(urlInput);
  if (!href) {
    return;
  }
  const labelInput = globalThis.prompt("Link text", "Document");
  const label = (labelInput ?? "Document").trim() || "Document";
  props.editor
    .chain()
    .focus()
    .insertContent(
      `<a href="${href}" target="_blank" rel="noopener noreferrer nofollow">${label}</a>`,
    )
    .run();
}

function setImageFromUrl() {
  if (!props.editor) {
    return;
  }
  const input = globalThis.prompt("Enter image URL", "https://");
  if (input == null) {
    return;
  }
  const src = normalizeLinkHref(input);
  if (!src) {
    return;
  }
  props.editor.chain().focus().setImage({ src }).run();
}

function openImagePicker() {
  imageInput.value?.click();
}

function openDocumentPicker() {
  documentInput.value?.click();
}

async function onImagePicked(event: Event) {
  if (!props.editor) {
    return;
  }
  const target = event.target as HTMLInputElement | null;
  const file = target?.files?.item(0) ?? null;
  if (!file || !file.type.startsWith("image/")) {
    if (target) {
      target.value = "";
    }
    return;
  }
  if (hasServerUpload()) {
    try {
      const uploaded = await props.uploadAttachment!(props.requestId!, file);
      const src = buildAttachmentDownloadUrl(uploaded.id);
      props.editor.chain().focus().setImage({ src, alt: uploaded.fileName }).run();
    } catch (error) {
      reportUploadError(resolveApiErrorMessage(error, "Image upload failed."));
    } finally {
      if (target) {
        target.value = "";
      }
    }
    return;
  }
  const reader = new FileReader();
  reader.onload = () => {
    const src = typeof reader.result === "string" ? reader.result : "";
    if (!src) {
      return;
    }
    props.editor?.chain().focus().setImage({ src }).run();
    if (target) {
      target.value = "";
    }
  };
  reader.readAsDataURL(file);
}

async function onDocumentPicked(event: Event) {
  const requestId = props.requestId;
  const uploadAttachment = props.uploadAttachment;
  if (!props.editor || !requestId || !uploadAttachment) {
    reportUploadError("Save the request first to upload documents.");
    return;
  }
  const target = event.target as HTMLInputElement | null;
  const file = target?.files?.item(0) ?? null;
  if (!file) {
    if (target) {
      target.value = "";
    }
    return;
  }

  try {
    const uploaded = await uploadAttachment(requestId, file);
    const href = buildAttachmentDownloadUrl(uploaded.id);
    props.editor
      .chain()
      .focus()
      .insertContent(
        `<a href="${href}" target="_blank" rel="noopener noreferrer nofollow">${uploaded.fileName}</a>`,
      )
      .run();
  } catch (error) {
    reportUploadError(resolveApiErrorMessage(error, "Document upload failed."));
  } finally {
    if (target) {
      target.value = "";
    }
  }
}
</script>

<template>
  <div class="rich-editor-toolbar" role="toolbar" aria-label="Text formatting">
    <input
      ref="imageInput"
      type="file"
      class="hidden"
      accept="image/*"
      @change="onImagePicked"
    >
    <input
      ref="documentInput"
      type="file"
      class="hidden"
      accept=".pdf,.docx,.xlsx,.png,.jpg,.jpeg"
      @change="onDocumentPicked"
    >
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('heading', { level: 1 }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleHeading({ level: 1 }).run() ?? false)" aria-label="Heading 1" @click="run(() => props.editor?.chain().focus().toggleHeading({ level: 1 }).run() ?? false)">H1</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('heading', { level: 2 }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleHeading({ level: 2 }).run() ?? false)" aria-label="Heading 2" @click="run(() => props.editor?.chain().focus().toggleHeading({ level: 2 }).run() ?? false)">H2</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('heading', { level: 3 }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleHeading({ level: 3 }).run() ?? false)" aria-label="Heading 3" @click="run(() => props.editor?.chain().focus().toggleHeading({ level: 3 }).run() ?? false)">H3</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('paragraph') }" :disabled="!canRun(() => props.editor?.can().chain().focus().setParagraph().run() ?? false)" aria-label="Paragraph" @click="run(() => props.editor?.chain().focus().setParagraph().run() ?? false)">P</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('bold') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleBold().run() ?? false)" aria-label="Bold" @click="run(() => props.editor?.chain().focus().toggleBold().run() ?? false)">B</button>
    <button type="button" class="rich-editor-button italic" :class="{ 'rich-editor-button-active': isActive('italic') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleItalic().run() ?? false)" aria-label="Italic" @click="run(() => props.editor?.chain().focus().toggleItalic().run() ?? false)">I</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('underline') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleUnderline().run() ?? false)" aria-label="Underline" @click="run(() => props.editor?.chain().focus().toggleUnderline().run() ?? false)">U</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('strike') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleStrike().run() ?? false)" aria-label="Strikethrough" @click="run(() => props.editor?.chain().focus().toggleStrike().run() ?? false)">S</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('highlight') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleHighlight().run() ?? false)" aria-label="Highlight" @click="run(() => props.editor?.chain().focus().toggleHighlight().run() ?? false)">Mark</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('subscript') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleSubscript().run() ?? false)" aria-label="Subscript" @click="run(() => props.editor?.chain().focus().toggleSubscript().run() ?? false)">X₂</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('superscript') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleSuperscript().run() ?? false)" aria-label="Superscript" @click="run(() => props.editor?.chain().focus().toggleSuperscript().run() ?? false)">X²</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive({ textAlign: 'left' }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().setTextAlign('left').run() ?? false)" aria-label="Align left" @click="run(() => props.editor?.chain().focus().setTextAlign('left').run() ?? false)">Left</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive({ textAlign: 'center' }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().setTextAlign('center').run() ?? false)" aria-label="Align center" @click="run(() => props.editor?.chain().focus().setTextAlign('center').run() ?? false)">Center</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive({ textAlign: 'right' }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().setTextAlign('right').run() ?? false)" aria-label="Align right" @click="run(() => props.editor?.chain().focus().setTextAlign('right').run() ?? false)">Right</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive({ textAlign: 'justify' }) }" :disabled="!canRun(() => props.editor?.can().chain().focus().setTextAlign('justify').run() ?? false)" aria-label="Justify" @click="run(() => props.editor?.chain().focus().setTextAlign('justify').run() ?? false)">Justify</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('blockquote') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleBlockquote().run() ?? false)" aria-label="Block quote" @click="run(() => props.editor?.chain().focus().toggleBlockquote().run() ?? false)">""</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('bulletList') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleBulletList().run() ?? false)" aria-label="Bulleted list" @click="run(() => props.editor?.chain().focus().toggleBulletList().run() ?? false)">UL</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('orderedList') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleOrderedList().run() ?? false)" aria-label="Numbered list" @click="run(() => props.editor?.chain().focus().toggleOrderedList().run() ?? false)">OL</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('taskList') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleTaskList().run() ?? false)" aria-label="Task list" @click="run(() => props.editor?.chain().focus().toggleTaskList().run() ?? false)">Tasks</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('code') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleCode().run() ?? false)" aria-label="Inline code" @click="run(() => props.editor?.chain().focus().toggleCode().run() ?? false)">&lt;/&gt;</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('codeBlock') }" :disabled="!canRun(() => props.editor?.can().chain().focus().toggleCodeBlock().run() ?? false)" aria-label="Code block" @click="run(() => props.editor?.chain().focus().toggleCodeBlock().run() ?? false)">Code</button>
    <button type="button" class="rich-editor-button" :disabled="!canRun(() => props.editor?.can().chain().focus().setHorizontalRule().run() ?? false)" aria-label="Horizontal rule" @click="run(() => props.editor?.chain().focus().setHorizontalRule().run() ?? false)">HR</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('link') }" :disabled="!canRun(() => props.editor?.can().chain().focus().extendMarkRange('link').run() ?? false)" aria-label="Insert or edit link" @click="setLink">Link</button>
    <button type="button" class="rich-editor-button" :disabled="!canRun(() => props.editor?.can().chain().focus().unsetLink().run() ?? false)" aria-label="Remove link" @click="run(() => props.editor?.chain().focus().unsetLink().run() ?? false)">Unlink</button>
    <button type="button" class="rich-editor-button" aria-label="Insert document link" @click="setDocumentLink">Doc</button>
    <button type="button" class="rich-editor-button" :class="{ 'rich-editor-button-active': isActive('image') }" aria-label="Insert image from URL" @click="setImageFromUrl">Image URL</button>
    <button type="button" class="rich-editor-button" aria-label="Upload image" @click="openImagePicker">Image</button>
    <button type="button" class="rich-editor-button" :disabled="!hasServerUpload()" aria-label="Upload document file" @click="openDocumentPicker">Doc File</button>
    <button type="button" class="rich-editor-button" :disabled="!canRun(() => props.editor?.can().chain().focus().undo().run() ?? false)" aria-label="Undo" @click="run(() => props.editor?.chain().focus().undo().run() ?? false)">Undo</button>
    <button type="button" class="rich-editor-button" :disabled="!canRun(() => props.editor?.can().chain().focus().redo().run() ?? false)" aria-label="Redo" @click="run(() => props.editor?.chain().focus().redo().run() ?? false)">Redo</button>
    <button type="button" class="rich-editor-button rich-editor-button-clear" :disabled="!canRun(() => props.editor?.can().chain().focus().clearNodes().unsetAllMarks().run() ?? false)" aria-label="Clear formatting" @click="run(() => props.editor?.chain().focus().clearNodes().unsetAllMarks().run() ?? false)">Clear</button>
  </div>
</template>
