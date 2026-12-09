import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {markdownFiles} from './markdown-files.mjs';

// Markdown 전체 문법이나 문장의 의미를 판정하지 않는다. 설명 문단에서 확인할 후보만 찾는다.
function proseParagraphs(text) {
  const paragraphs = [];
  let lines = [];
  let startLine = 0;
  let fence;
  let htmlBlock;
  let inList = false;
  let inTable = false;
  const rawLines = text.split(/\r?\n/);
  const unquote = line => line.replace(/^(?: {0,3}>[ \t]?)+/, '');
  const tableSeparator = /^\s*\|?\s*:?-{3,}:?\s*(?:\|\s*:?-{3,}:?\s*)+\|?\s*$/;
  const flush = () => {
    if (lines.length) paragraphs.push({text: lines.join('\n'), startLine});
    lines = [];
  };
  for (const [index, raw] of rawLines.entries()) {
    let line = unquote(raw);
    const delimiter = /^\s*(`{3,}|~{3,})/.exec(line)?.[1];
    if (fence) {
      if (new RegExp(`^\\s*${fence[0]}{${fence.length},}\\s*$`).test(line)) fence = undefined;
      continue;
    }
    if (delimiter) {
      flush();
      fence = delimiter;
      continue;
    }
    if (htmlBlock) {
      if (line.toLowerCase().includes(htmlBlock)) htmlBlock = undefined;
      continue;
    }
    const html = /<(pre|script|style)\b|<!--/i.exec(line);
    if (html) {
      flush();
      const closing = html[1] ? `</${html[1].toLowerCase()}>` : '-->';
      if (!line.toLowerCase().includes(closing)) htmlBlock = closing;
      continue;
    }
    if (line.includes('|') && (inTable || tableSeparator.test(unquote(rawLines[index + 1] ?? '')))) {
      flush();
      inTable = true;
      continue;
    }
    inTable = false;
    if (!line.trim() || /^\s*(?:#{1,6}\s|\||\[!|<\/?(?:details|summary)\b|(?:[-*_]\s*){3,}$)/i.test(line)) {
      flush();
      inList = false;
      continue;
    }
    const listMarker = /^\s*(?:[-+*]|\d+[.)])\s+/.exec(line);
    if (listMarker) {
      flush();
      inList = true;
      line = line.slice(listMarker[0].length);
    } else if (!inList && /^(?: {4}|\t)/.test(line)) {
      flush(); // 들여쓴 코드 블록
      continue;
    }
    if (!lines.length) startLine = index + 1;
    lines.push(line);
  }
  flush();
  return paragraphs;
}

function maskProtectedText(text) {
  const spaces = value => value.replace(/[^\n]/g, ' ');
  return text
    .replace(/(`+)[\s\S]*?\1/g, value => value.replace(/[^\n]/g, 'x'))
    .replace(/!?\[[^\]\n]*\]\([^\n]*?\)|\[[^\]\n]*\]\[[^\]\n]*\]/g, spaces)
    .replace(/https?:\/\/[^\s<>]+/g, spaces)
    .replace(/\b(?:e\.g|i\.e|Mr|Mrs|Ms|Dr|Prof|vs|etc)\./gi, spaces)
    .replace(/<(?!br\b)[^>]*>/gi, spaces);
}

export function findSentenceBreakCandidates(text) {
  const candidates = [];
  for (const paragraph of proseParagraphs(text)) {
    const prose = maskProtectedText(paragraph.text);
    for (const boundary of prose.matchAll(/\.["'’”»)\]}*_]*(?=\s|<br\b|$)/gi)) {
      if (prose[boundary.index - 1] === '.' || prose[boundary.index + 1] === '.') continue;
      const tail = prose.slice(boundary.index + boundary[0].length);
      const visibleTail = tail.replace(/<br\s*\/?>/gi, '');
      if (!/[\p{L}\p{N}]/u.test(visibleTail)) continue; // 문단 마지막 문장·출처 링크
      if (/^[ \t]*<br\s*\/?>[ \t]*\n/i.test(tail)) continue;
      const reason = /^[ \t]*<br\s*\/?>/i.test(tail)
        ? '<br> 뒤 소스 줄바꿈 누락 후보'
        : '다음 문장 앞 <br> 누락 후보';
      const line = paragraph.startLine + prose.slice(0, boundary.index).split('\n').length - 1;
      candidates.push({line, reason});
    }
  }
  return candidates;
}

function main(inputs) {
  if (!inputs.length) {
    console.error('사용법: node education-harness/scripts/check-sentence-breaks.mjs <문서.md 또는 폴더> [...]');
    process.exitCode = 2;
    return;
  }
  const files = markdownFiles(inputs);
  let count = 0;
  for (const file of files) {
    for (const candidate of findSentenceBreakCandidates(fs.readFileSync(file, 'utf8'))) {
      console.error(`${path.relative(process.cwd(), file)}:${candidate.line}: ${candidate.reason}`);
      count++;
    }
  }
  console.log(`Sentence break files checked: ${files.length}; candidates: ${count} (문맥 확인 필요)`);
  if (count) process.exitCode = 1;
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2));
}
