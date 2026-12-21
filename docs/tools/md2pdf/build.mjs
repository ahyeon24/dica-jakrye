// usage: node build.mjs <input.md> <output.html>
import { readFileSync, writeFileSync } from 'node:fs';
import { basename } from 'node:path';
import { marked } from 'marked';

const [, , input, output] = process.argv;
let md = readFileSync(input, 'utf8');

const renderer = new marked.Renderer();
const origCode = renderer.code.bind(renderer);
renderer.code = (code, lang, escaped) => {
  if (lang === 'mermaid') return `<pre class="mermaid">${code}</pre>`;
  return origCode(code, lang, escaped);
};
// md links between docs -> point to PDFs
renderer.link = (href, title, text) => {
  const h = href.replace(/^\.\/(.+)\.md$/, '$1.pdf');
  return `<a href="${h}">${text}</a>`;
};

const body = marked.parse(md, { renderer, gfm: true });
const title = (md.match(/^# (.+)$/m) || [, basename(input)])[1];

const html = `<!doctype html><html lang="ko"><head><meta charset="utf-8"><title>${title}</title>
<style>
@page { size: A4; margin: 16mm 14mm; }
body { font-family: -apple-system, "Apple SD Gothic Neo", sans-serif; color:#1f2328; font-size: 10.5pt; line-height: 1.6; }
h1 { font-size: 20pt; border-bottom: 2px solid #1f2328; padding-bottom: 6px; margin-top: 0; }
h2 { font-size: 14pt; border-bottom: 1px solid #d0d7de; padding-bottom: 4px; margin-top: 26px; break-after: avoid; }
h3 { font-size: 12pt; margin-top: 18px; break-after: avoid; }
h4 { break-after: avoid; }
table { border-collapse: collapse; width: 100%; margin: 8px 0; font-size: 9.5pt; break-inside: auto; }
tr { break-inside: avoid; }
th, td { border: 1px solid #d0d7de; padding: 4px 7px; text-align: left; vertical-align: top; }
th { background: #f6f8fa; }
code { font-family: Menlo, monospace; font-size: 8.8pt; background: #f6f8fa; padding: 1px 4px; border-radius: 4px; }
pre { background: #f6f8fa; padding: 10px 12px; border-radius: 6px; overflow: hidden; white-space: pre-wrap; word-break: break-all; break-inside: avoid; }
pre code { background: none; padding: 0; }
pre.mermaid { background: #fff; text-align: center; white-space: pre; }
blockquote { margin: 8px 0; padding: 4px 12px; border-left: 4px solid #d0d7de; color: #57606a; }
a { color: #0969da; text-decoration: none; }
ul, ol { padding-left: 22px; }
li { margin: 2px 0; }
input[type=checkbox] { margin-right: 4px; }
</style></head><body>${body}
<script src="https://cdn.jsdelivr.net/npm/mermaid@10.9.1/dist/mermaid.min.js"></script>
<script>
if (window.mermaid && document.querySelector('pre.mermaid')) {
  mermaid.initialize({ startOnLoad: false, theme: 'neutral' });
  mermaid.run({ querySelector: 'pre.mermaid' });
}
</script>
</body></html>`;
writeFileSync(output, html);
