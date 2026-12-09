import assert from 'node:assert/strict';
import {mkdtempSync, readFileSync, rmSync, writeFileSync} from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {spawnSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import test from 'node:test';
import {findSentenceBreakCandidates} from './check-sentence-breaks.mjs';

const cases = [
  ['한 줄에 이어진 문장', '문장 A입니다. 문장 B입니다.', [1]],
  ['소스에서만 줄바꿈', '문장 A입니다.\n문장 B입니다.', [1]],
  ['br만 있고 소스 줄바꿈 없음', '문장 A입니다.<br>문장 B입니다.', [1]],
  ['정상적인 문장 줄바꿈', '문장 A입니다.<br>\n문장 B입니다.', []],
  ['br 대소문자와 슬래시', '문장 A입니다.<BR />\n문장 B입니다.', []],
  ['문단 마지막 문장', '문장 A입니다.\n\n다른 문단입니다.', []],
  ['문장 끝의 출처 링크', '마지막 문장입니다. [출처](https://example.com/a.b)', []],
  ['다음 소스 줄의 출처 링크', '마지막 문장입니다.\n[출처](https://example.com/a.b)', []],
  ['출처 뒤에 이어지는 설명', '문장입니다. [출처](https://example.com) 다음 설명입니다.', [1]],
  ['문장 중간 코드와 버전·URL', '`a.call().get()`과 2.1.0 및 https://example.com/a.b 를 사용합니다.', []],
  ['코드 다음에 새 설명', '설명입니다. `a.call()`을 실행합니다.', [1]],
  ['표', '| 첫 문장입니다. 두 번째입니다. |\n|---|', []],
  ['바깥 파이프 없는 표', '항목 | 설명\n--- | ---\n이름 | 문장입니다. 다음 문장입니다.', []],
  ['제목', '## 첫 문장입니다. 두 번째입니다.', []],
  ['서로 다른 목록 항목', '1. 첫 항목입니다.\n2. 다음 항목입니다.', []],
  ['목록 항목 안의 다음 문장', '- 첫 설명입니다.\n  다음 설명입니다.', [1]],
  ['인용문 안의 문장', '> 정의입니다. 결과입니다.', [1]],
  ['인용문 줄바꿈', '> 정의입니다.<br>\n> 결과입니다.', []],
  ['fenced 코드 블록', '```java\nString s = "A. B.";\n```', []],
  ['긴 fence 안의 짧은 fence', '````text\n```java\nA. B.\n```\n````', []],
  ['인용문 속 코드 블록', '> ```text\n> A. B.\n> ```', []],
  ['들여쓴 코드 블록', '    A. B.', []],
  ['HTML 원문 블록', '<pre>\nA. B.\n</pre>', []],
  ['HTML 블록 뒤 일반 설명', '<PRE>\nA. B.\n</PRE>\n설명입니다. 다음 설명입니다.', [4]],
  ['서로 다른 문장의 위치', '# 제목\n\n하나입니다. 둘입니다.\n셋입니다.', [3, 3]],
];

for (const [name, text, expectedLines] of cases) {
  test(name, () => assert.deepEqual(findSentenceBreakCandidates(text).map(candidate => candidate.line), expectedLines));
}

test('CLI는 누락 후보를 보고하고 원본을 수정하지 않는다', () => {
  const directory = mkdtempSync(path.join(os.tmpdir(), 'sentence-breaks-'));
  const file = path.join(directory, 'lesson.md');
  const original = '설명입니다. 다음 설명입니다.\n';
  const script = fileURLToPath(new URL('./check-sentence-breaks.mjs', import.meta.url));
  try {
    writeFileSync(file, original);
    const invalid = spawnSync(process.execPath, [script, file], {encoding: 'utf8'});
    assert.equal(invalid.status, 1);
    assert.match(invalid.stderr, /lesson\.md:1:/);
    assert.equal(readFileSync(file, 'utf8'), original);
    writeFileSync(file, '설명입니다.<br>\n다음 설명입니다.\n');
    const valid = spawnSync(process.execPath, [script, file], {encoding: 'utf8'});
    assert.equal(valid.status, 0);
    assert.match(valid.stdout, /candidates: 0/);
  } finally {
    rmSync(directory, {recursive: true});
  }
});

test('CLI는 검사 대상을 생략하면 사용법과 종료 코드 2를 반환한다', () => {
  const script = fileURLToPath(new URL('./check-sentence-breaks.mjs', import.meta.url));
  const result = spawnSync(process.execPath, [script], {encoding: 'utf8'});
  assert.equal(result.status, 2);
  assert.match(result.stderr, /사용법:/);
});
