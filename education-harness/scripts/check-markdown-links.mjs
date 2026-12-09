import fs from 'node:fs';
import path from 'node:path';
import {markdownFiles, withoutCodeBlocks, lineNumber} from './markdown-files.mjs';

const slug = text => text.replace(/<[^>]*>/g, '').toLowerCase()
  .replace(/[^\p{L}\p{N}_\- ]/gu, '').replace(/ /g, '-');
const args = process.argv.slice(2);
const checkJavaLabels = args.includes('--java-labels');
const inputs = args.filter(arg => arg !== '--java-labels');
let checked = 0;
let javaLabelsChecked = 0;
let errors = 0;
for (const file of markdownFiles(inputs.length ? inputs : ['education-harness'])) {
  const text = withoutCodeBlocks(fs.readFileSync(file, 'utf8'));
  for (const match of text.matchAll(/(?:\[([^\[\]\r\n]*))?\]\(([^)]+)\)/g)) {
    const [, label = '', href] = match;
    if (/^[a-z][a-z0-9+.-]*:/i.test(href)) continue;
    checked++;
    try {
      const [relativePath, anchor] = decodeURIComponent(href).split('#');
      const target = relativePath ? path.resolve(path.dirname(file), relativePath) : file;
      if (!fs.existsSync(target)) throw new Error('대상 파일 없음');
      if (checkJavaLabels && target.endsWith('.java')) {
        javaLabelsChecked++;
        const expectedClassName = path.basename(target, '.java');
        const classLabel = /^.+\(([^()]+)\)$/.exec(label.trim());
        if (!classLabel) throw new Error(`Java 링크 문구에 역할(${expectedClassName}) 표기 필요`);
        if (classLabel[1] !== expectedClassName) {
          throw new Error(`Java 링크 클래스명 불일치. 기대값 ${expectedClassName}, 표시값 ${classLabel[1]}`);
        }
      }
      if (anchor && target.endsWith('.md')) {
        const headings = new Set();
        const seen = new Map();
        const targetText = withoutCodeBlocks(fs.readFileSync(target, 'utf8'));
        for (const heading of targetText.matchAll(/^#{1,6}\s+(.+?)\s*#*\s*$/gm)) {
          const base = slug(heading[1]);
          const count = seen.get(base) || 0;
          headings.add(count ? `${base}-${count}` : base);
          seen.set(base, count + 1);
        }
        if (!headings.has(anchor)) throw new Error('제목 앵커 없음');
      }
    } catch (error) {
      console.error(`${path.relative(process.cwd(), file)}:${lineNumber(text, match.index)}: ${error.message}: ${href}`);
      errors++;
    }
  }
}
console.log(`Local links checked: ${checked}; errors: ${errors}`);
if (checkJavaLabels) console.log(`Java source labels checked: ${javaLabelsChecked}`);
if (errors) process.exitCode = 1;
