import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const appJs = fs.readFileSync(new URL('../public/app.js', import.meta.url), 'utf8');

// Extract extractDishLabel, fmtAmount/nm, and live row amount parsing behavior via static + runtime check
const extractMatch = appJs.match(/const extractDishLabel = \([\s\S]*?\n      \};/);
assert(extractMatch, 'extractDishLabel not found in public/app.js');

const extractDishLabel = vm.runInNewContext(`(${extractMatch[0].replace(/^const extractDishLabel = /, '').replace(/;$/, '')})`);

// 1. Drive ID containing underscores must NOT leak garbled suffix like "CjZDBj"
assert.equal(
  extractDishLabel('1abcDEF234_567890_CjZDBj', 1),
  '餐點 1',
  'Drive ID with underscores should fallback to 餐點 1 instead of leaking CjZDBj'
);
assert.equal(
  extractDishLabel('1aB2cD3eF4gH5iJ6kL7mN8oP9qR0sT', 2),
  '餐點 2',
  'Plain Drive ID should fallback to 餐點 2'
);
// Valid filename YYYY-MM-DD_餐別_說明.jpg should still extract dish label
assert.equal(
  extractDishLabel('2026-12-02_午餐_鹹豬肉南瓜地瓜葉白飯.jpg', 1),
  '鹹豬肉南瓜地瓜葉白飯',
  'Valid filename should extract dish label'
);

// 2. Live Sync row parsing must NOT coerce "90g" to 0 via +lr[3] || 0
assert(
  !/\+lr\[3\]\s*\|\|\s*0/.test(appJs),
  'applyLiveRows must not coerce lr[3] with +lr[3] || 0 (which turns "90g" into 0 and hides weight)'
);

// 3. nm() must render both numeric grams (90 -> 90g) and string amounts ("90g" -> 90g, not "90gg")
const esc = (s) => String(s);
const nmSectionMatch = appJs.match(/const nm = \([\s\S]*?\n  \};/);
assert(nmSectionMatch, 'nm() not found in public/app.js');

const fmtMatch = appJs.match(/const fmtAmount = \([\s\S]*?\n  \};/);
const sandbox = { esc };
if (fmtMatch) vm.runInNewContext(fmtMatch[0].replace(/^const /, 'var '), sandbox);
vm.runInNewContext(nmSectionMatch[0].replace(/^const /, 'var '), sandbox);

const htmlNum = sandbox.nm(['2026-12-15', '午餐', '乾煎鮭魚排', 90, 185, 0, 18.5, 12, 75, []]);
assert(htmlNum.includes('>90g<'), `Expected 90g in "${htmlNum}"`);

const htmlStrG = sandbox.nm(['2026-12-15', '午餐', '冰淇淋', '100g', 200, 25, 3, 10, 50, []]);
assert(htmlStrG.includes('>100g<') && !htmlStrG.includes('100gg'), `Expected 100g (not 100gg) in "${htmlStrG}"`);

const htmlStrPortion = sandbox.nm(['2026-12-15', '午餐', '烤魚', '1份', 220, 0, 30, 10, 300, []]);
assert(htmlStrPortion.includes('>1份<') && !htmlStrPortion.includes('1份g'), `Expected 1份 in "${htmlStrPortion}"`);

// 4. resolveGroupLabel must show dish name from [自製便當] note tag or 1-2 item names, and 餐點 X only when complex
const resolveMatch = appJs.match(/const resolveGroupLabel = \([\s\S]*?\n      \};/);
assert(resolveMatch, 'resolveGroupLabel not found in public/app.js');
const resolveGroupLabel = vm.runInNewContext(
  `(${resolveMatch[0].replace(/^const resolveGroupLabel = /, '').replace(/;$/, '')})`,
  { extractDishLabel }
);
const mockRows = [
  ['2026-12-15', '午餐', '乾煎鮭魚排', '90g', 185, 0, 18.5, 12, 75, ['1abc_def_CjZDBj'], '[自製便當]'],
  ['2026-12-15', '午餐', '蝦仁炒飯', '300g', 520, 68, 22, 18, 850, ['1abc_def_123456'], ''],
  ['2026-12-15', '午餐', '烤魚', '100g', 220, 0, 30, 10, 300, ['1abc_def_654321'], ''],
  ['2026-12-15', '午餐', '炸小魚', '60g', 160, 5, 10, 10, 200, [], ''],
  ['2026-12-15', '午餐', '小菜A', '50g', 50, 5, 2, 2, 100, [], ''],
];
assert.equal(resolveGroupLabel(mockRows, [0], 1), '自製便當', 'Should extract dish name from [自製便當] note');
assert.equal(resolveGroupLabel(mockRows, [1], 2), '蝦仁炒飯', 'Single-item group should show food name instead of 餐點 2');
assert.equal(resolveGroupLabel(mockRows, [2, 3, 4], 3), '餐點 3', 'Complex 3+ item group without label should fallback to 餐點 3');

console.log('PASS: test_web_live_sync.mjs');
