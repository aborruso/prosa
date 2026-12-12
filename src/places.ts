/**
 * The id that a link to a place in the article itself, as a note's number, points to in the reading view, or null for
 * a link anywhere else. The sanitiser gives every id the prefix "user-content-" (issue #336).
 */
export function placeIn(href: string, pageUrl: string): string | null {
  let url: URL;
  let page: URL;
  try {
    url = new URL(href, pageUrl);
    page = new URL(pageUrl);
  } catch {
    return null;
  }
  if (!url.hash || url.href.split('#')[0] !== page.href.split('#')[0]) return null;
  let id = url.hash.slice(1);
  try {
    id = decodeURIComponent(id);
  } catch {
    // a stray % in the address: the id as written
  }
  return `user-content-${id}`;
}
