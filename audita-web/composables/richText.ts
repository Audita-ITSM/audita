import Highlight from "@tiptap/extension-highlight";
import Image from "@tiptap/extension-image";
import Link from "@tiptap/extension-link";
import Placeholder from "@tiptap/extension-placeholder";
import Subscript from "@tiptap/extension-subscript";
import Superscript from "@tiptap/extension-superscript";
import TaskItem from "@tiptap/extension-task-item";
import TaskList from "@tiptap/extension-task-list";
import TextAlign from "@tiptap/extension-text-align";
import Underline from "@tiptap/extension-underline";
import StarterKit from "@tiptap/starter-kit";

const LINK_REL = "noopener noreferrer nofollow";
const LINK_TARGET = "_blank";

export function buildRichTextExtensions(placeholder: string) {
  return [
    StarterKit.configure({
      heading: {
        levels: [1, 2, 3],
      },
    }),
    Underline,
    Highlight.configure({
      multicolor: true,
    }),
    Subscript,
    Superscript,
    TaskList,
    TaskItem.configure({
      nested: true,
    }),
    TextAlign.configure({
      types: ["heading", "paragraph"],
    }),
    Image.configure({
      allowBase64: true,
    }),
    Link.configure({
      HTMLAttributes: {
        rel: LINK_REL,
        target: LINK_TARGET,
      },
      openOnClick: false,
      protocols: ["http", "https", "mailto", "tel"],
    }),
    Placeholder.configure({ placeholder }),
  ];
}

export function normalizeLinkHref(rawUrl: string): string {
  const value = rawUrl.trim();
  if (!value) {
    return "";
  }
  if (/^[a-zA-Z][a-zA-Z\d+.-]*:/.test(value)) {
    return value;
  }
  if (value.startsWith("//")) {
    return `https:${value}`;
  }
  return `https://${value}`;
}

export function normalizeRichTextHtml(html: string | null | undefined): string {
  if (!html) {
    return "";
  }
  if (typeof DOMParser === "undefined") {
    const hrefPattern = /href\s*=\s*(["'])(.*?)\1/i;
    return html.replace(/<a\b([^>]*)>/gi, (full, attrs: string) => {
      const hrefMatch = hrefPattern.exec(attrs);
      if (!hrefMatch) {
        return "<a>";
      }
      return `<a href="${hrefMatch[2]}" target="_blank" rel="${LINK_REL}">`;
    });
  }

  const parser = new DOMParser();
  const document = parser.parseFromString(html, "text/html");
  document.querySelectorAll("a[href]").forEach((anchor) => {
    anchor.setAttribute("target", LINK_TARGET);
    anchor.setAttribute("rel", LINK_REL);
  });
  return document.body.innerHTML;
}
