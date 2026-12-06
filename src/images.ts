// The article's images (issue #189). The reading view loads them itself, outside the site view's blocking: the native
// side checks every address these functions find, and the reading view shows only the ones it allowed.

/** An address as the page means it: absolute, or '' when it cannot be read. */
function resolve(value: string, base: string) {
  try {
    return new URL(value.trim(), base).href;
  } catch {
    return '';
  }
}

/**
 * The srcset candidates of an img or source, as [address, descriptor]; null if any part cannot be read for sure (an
 * address with a comma in it, an odd descriptor), so that such a srcset is dropped rather than half checked.
 */
function candidates(element: Element, base: string) {
  const parts = (element.getAttribute('srcset') ?? '').split(',').map((part) => part.trim()).filter(Boolean);
  const read = parts.map((part) => /^(\S+)(?:\s+(\d+(?:\.\d+)?[wx]))?$/.exec(part));
  if (read.some((match) => !match)) return null;
  return read.map((match) => [resolve(match![1], base), match![2] ?? '']);
}

/** Every address the images inside `root` may load, once each: src and each srcset candidate. */
export function imageUrls(root: ParentNode, base: string) {
  const urls = [...root.querySelectorAll('img, source')].flatMap((element) => [
    ...(element.getAttribute('src') ? [resolve(element.getAttribute('src')!, base)] : []),
    ...(candidates(element, base) ?? []).map(([url]) => url),
  ]);
  return [...new Set(urls)].filter(Boolean);
}

/**
 * Keeps an image only if it is https, allowed and not a declared tracking pixel (under 2×2 px). A srcset with any
 * other candidate goes, and with it a source, which has nothing else. A dropped image's caption goes in renderArticle.
 */
export function keepAllowedImages(root: ParentNode, base: string, allowed: string[]) {
  const ok = new Set(allowed.filter((url) => url.startsWith('https:')));
  for (const element of root.querySelectorAll('img, source')) {
    const set = candidates(element, base);
    if (set?.length && set.every(([url]) => ok.has(url))) element.setAttribute('srcset', set.map((c) => c.join(' ').trim()).join(', '));
    else {
      element.removeAttribute('srcset');
      element.removeAttribute('sizes');
    }
    const src = resolve(element.getAttribute('src') ?? '', base);
    const tiny = ['width', 'height'].some((side) => Number(element.getAttribute(side) ?? 2) < 2);
    if (element.tagName === 'SOURCE' ? !element.hasAttribute('srcset') : !ok.has(src) || tiny) {
      element.remove();
    } else if (element.tagName === 'IMG') {
      element.setAttribute('src', src);
      if (!element.hasAttribute('alt')) element.setAttribute('alt', ''); // no text alternative: decoration
      element.setAttribute('loading', 'lazy');
      element.setAttribute('decoding', 'async');
      element.setAttribute('referrerpolicy', 'no-referrer');
    }
  }
  for (const picture of root.querySelectorAll('picture')) {
    if (!picture.querySelector('img')) picture.remove();
  }
}

/** The picture a page chose to stand for the article (issue #201), with its text alternative if it gives one. */
export type Lead = { src: string; alt: string };

/** The page's Open Graph image: often the article's main picture, kept outside the text that the extraction finds. */
export function openGraphImage(page: Document, base: string): Lead | null {
  const meta = (name: string) =>
    page.querySelector(`meta[property="${name}"], meta[name="${name}"]`)?.getAttribute('content')?.trim() ?? '';
  const src = meta('og:image') && resolve(meta('og:image'), base);
  return src ? { src, alt: meta('og:image:alt') } : null;
}

/** A file's name, decoded until it stops changing (some pages encode it twice), for telling the same picture apart. */
function fileName(url: string) {
  let name = url.split(/[?#]/)[0].split('/').pop() ?? '';
  for (let i = 0; i < 3; i++) {
    try {
      const decoded = decodeURIComponent(name);
      if (decoded === name) break;
      name = decoded;
    } catch {
      break;
    }
  }
  return name.toLowerCase();
}

/**
 * Puts the Open Graph image before the text when it is allowed and no image left in the text has the same file name:
 * the same picture at another size or address would otherwise show twice.
 */
export function addLeadImage(root: DocumentFragment, base: string, lead: Lead, allowed: string[]) {
  if (!lead.src.startsWith('https:') || !allowed.includes(lead.src)) return;
  const shown = [...root.querySelectorAll('img, source')].flatMap((element) => [
    element.getAttribute('src') ?? '',
    ...(candidates(element, base) ?? []).map(([url]) => url),
  ]);
  if (shown.filter(Boolean).map(fileName).includes(fileName(lead.src))) return;
  const image = root.ownerDocument.createElement('img');
  image.setAttribute('src', lead.src);
  image.setAttribute('alt', lead.alt);
  image.setAttribute('decoding', 'async');
  image.setAttribute('referrerpolicy', 'no-referrer');
  root.prepend(image);
}
