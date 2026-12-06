// Prosa leaves images out of the reading view, so their captions go too (issue #190). A figure that holds a table or
// code keeps its caption: that caption describes something still shown.
export const isImageCaption = (node: Node) =>
  node.nodeName === 'FIGCAPTION' && !(node as Element).closest('figure')?.querySelector('table, pre, code');
