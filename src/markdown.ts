import TurndownService from 'turndown';

// The article as Markdown, for sharing its text (to an AI app, a notes app): headings, lists and links stay;
// pictures and embedded media go, since only text is shared.
export function toMarkdown(html: string) {
  const service = new TurndownService({ headingStyle: 'atx', codeBlockStyle: 'fenced', bulletListMarker: '-' });
  // A rule, not remove(): Turndown's own image rule comes before removals.
  service.addRule('media', { filter: ['img', 'picture', 'video', 'audio', 'iframe', 'script', 'style'], replacement: () => '' });
  return service.turndown(html);
}
