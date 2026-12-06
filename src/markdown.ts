import TurndownService from 'turndown';
import { isImageCaption } from './captions.ts';

// The article as Markdown, for sharing its text (to an AI app, a notes app): headings, lists and links stay;
// pictures and embedded media go, since only text is shared, and so do the captions of pictures.
export function toMarkdown(html: string) {
  const service = new TurndownService({ headingStyle: 'atx', codeBlockStyle: 'fenced', bulletListMarker: '-' });
  // A rule, not remove(): Turndown's own image rule comes before removals.
  service.addRule('media', { filter: ['img', 'picture', 'video', 'audio', 'iframe', 'script', 'style'], replacement: () => '' });
  service.addRule('imageCaption', { filter: (node) => isImageCaption(node), replacement: () => '' });
  return service.turndown(html);
}
