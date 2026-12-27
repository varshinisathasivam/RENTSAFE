import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { mkdtempSync, rmSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { after, before, describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

const __dirname = dirname(fileURLToPath(import.meta.url));
const mobileRoot = resolve(__dirname, '../..');
const require = createRequire(import.meta.url);

let outDir;
let rules;
let mockData;

before(() => {
  outDir = mkdtempSync(join(tmpdir(), 'rentsafe-insp-test-'));
  const tscBin = resolve(mobileRoot, 'node_modules/typescript/bin/tsc');
  execFileSync(
    process.execPath,
    [
      tscBin,
      resolve(mobileRoot, 'src/data/mockData.ts'),
      resolve(mobileRoot, 'src/utils/validation.ts'),
      resolve(mobileRoot, 'src/utils/inspectionRules.ts'),
      '--outDir',
      outDir,
      '--module',
      'commonjs',
      '--target',
      'ES2022',
      '--esModuleInterop',
      '--skipLibCheck',
    ],
    { stdio: 'pipe', cwd: outDir }
  );
  mockData = require(join(outDir, 'data/mockData.js'));
  rules = require(join(outDir, 'utils/inspectionRules.js'));
});

after(() => {
  if (outDir) rmSync(outDir, { recursive: true, force: true });
});

describe('Mobile Inspection Condition Rules', () => {
  it('computes accurate summary counts and creates inspections with custom checklist items', () => {
    const summary = rules.calculateMobileInspectionSummary(mockData.INITIAL_INSPECTIONS);
    assert.equal(summary.total, mockData.INITIAL_INSPECTIONS.length);
    assert.equal(summary.moveIn + summary.moveOut, summary.total);

    const created = rules.createMobileInspection({
      title: 'Maple Grove Move-In',
      type: 'Move-In',
      propertyName: 'Maple Grove Townhouse',
      scheduledDate: '2027-01-01',
    });
    assert.equal(created.success, true);
    assert.equal(created.inspection.items.length, 3);

    const withCustom = rules.addCustomChecklistItemToInspection(
      created.inspection,
      'Balcony Door Lock',
      'Fair'
    );
    assert.equal(withCustom.success, true);
    assert.equal(withCustom.updated.items.length, 4);
    assert.equal(withCustom.updated.items[3].label, 'Balcony Door Lock');

    assert.equal(
      rules.addCustomChecklistItemToInspection(created.inspection, '   ').success,
      false
    );
  });
});
