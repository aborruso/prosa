// Formulas. Sites draw them in many ways (MathJax, KaTeX, images), but most also give them as MathML, for screen
// readers, which the WebView draws by itself.

/** The elements of MathML Core, which the WebView draws, but for those that carry other content or actions. */
export const MATH_TAGS = ['math', 'merror', 'mfrac', 'mi', 'mmultiscripts', 'mn', 'mo', 'mover', 'mpadded', 'mphantom', 'mprescripts', 'mroot', 'mrow', 'ms', 'mspace', 'msqrt', 'mstyle', 'msub', 'msubsup', 'msup', 'mtable', 'mtd', 'mtext', 'mtr', 'munder', 'munderover', 'semantics'];
/** The attributes that change how a formula is drawn. Not its colours: they may not read on Prosa's background. */
export const MATH_ATTRS = ['display', 'displaystyle', 'scriptlevel', 'mathvariant', 'stretchy', 'fence', 'separator', 'symmetric', 'largeop', 'movablelimits', 'lspace', 'rspace', 'minsize', 'maxsize', 'accent', 'accentunder', 'linethickness', 'columnalign', 'alttext'];
/** The attributes that give a size to a space, or to a part of a formula: only for the elements of MATH_SPACES. */
export const MATH_SIZES = ['width', 'height', 'depth', 'voffset'];
export const MATH_SPACES = 'mspace, mpadded';

// What a formula is wrapped in: MathJax 3 and 4, MathJax 2, KaTeX, Wikipedia. Next to the MathML, hidden, they hold
// the drawn formula, which the reading view cannot show.
const FORMULA_BOX = 'mjx-container, .MathJax, .katex, .mwe-math-element, .mwe-math-mathml-a11y, .mwe-math-mathml-inline, .mwe-math-mathml-display';

/**
 * Leaves each formula as its MathML alone, out of the box that hides it, and returns the formulas taken out. The TeX
 * source, when there is one, goes in data-tex, for the Markdown: as text inside the formula, it would show next to it.
 * Not in alttext, which a page can use for a description in words.
 */
export function keepFormulas(copy: Document) {
  const freed = new Set<Element>();
  for (const math of copy.querySelectorAll('math')) {
    let box: Element = math;
    for (let up = math.parentElement?.closest(FORMULA_BOX); up; up = up.parentElement?.closest(FORMULA_BOX)) {
      if (up.querySelectorAll('math').length === 1) box = up;
    }
    if (box !== math) {
      box.replaceWith(math);
      freed.add(math);
    }
    const tex = math.querySelector('annotation[encoding="application/x-tex"]')?.textContent?.trim();
    math.querySelectorAll('annotation, annotation-xml').forEach((note) => note.remove());
    for (const part of [math, ...math.querySelectorAll('*')]) {
      const kept = part.matches(MATH_SPACES) ? [...MATH_ATTRS, ...MATH_SIZES] : MATH_ATTRS;
      for (const name of part.getAttributeNames()) {
        if (!kept.includes(name)) part.removeAttribute(name);
      }
    }
    if (tex) math.setAttribute('data-tex', tex);
    // Equations lined up at their "=": a table or a row can say how to align each column, the last value for those
    // after it. The WebView aligns only cells (styles.css), whose own value comes first.
    for (const row of math.querySelectorAll('mtable > mtr')) {
      const columns = (row.getAttribute('columnalign') ?? row.parentElement!.getAttribute('columnalign'))?.trim().split(/\s+/);
      if (!columns) continue;
      [...row.children].forEach((cell, i) => {
        if (!cell.hasAttribute('columnalign')) cell.setAttribute('columnalign', columns[Math.min(i, columns.length - 1)]);
      });
    }
  }
  return freed;
}

/** A table whose cells hold only formulas and their numbers, as "(1)", sets out equations: it is not data. */
export function setsOutEquations(table: HTMLTableElement) {
  const math = table.querySelectorAll('math');
  if (!math.length || table.querySelector('th')) return false;
  const inside = [...math].reduce((sum, formula) => sum + formula.textContent!.replace(/\s+/g, '').length, 0);
  const numbers = [...table.querySelectorAll('td')].filter((cell) => !cell.querySelector('math')).map((cell) => cell.textContent!.replace(/\s+/g, ''));
  return numbers.every((text) => /^(\(\d+(\.\d+)*[a-z]?\))?$/.test(text)) && table.textContent!.replace(/\s+/g, '').length === inside + numbers.join('').length;
}
