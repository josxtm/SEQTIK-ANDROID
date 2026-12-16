// Only literal element and attribute names. Strings are appended as text nodes.
function el(tag, attrs, ...children) {
  const node = document.createElement(tag);
  for (const [key,value] of Object.entries(attrs)) {
    if (key === 'style') {
      for (const [property,css] of Object.entries(value)) node.style.setProperty(property,css);
    } else if (value != null) {
      node.setAttribute(key, value);
    }
  }
  node.append(...children);
  return node;
}
function div(cls, ...children) {
  return el('div', {class:cls}, ...children);
}
function button(label, attrs) {
  return el('button', attrs, label);
}
function inlineIcon(path) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns,'svg');
  const line = document.createElementNS(ns,'path');
  svg.setAttribute('viewBox','0 0 24 24');
  svg.setAttribute('aria-hidden','true');
  line.setAttribute('d',path);
  svg.append(line);
  return svg;
}
