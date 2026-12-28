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
let mockData;
let rules;

before(() => {
  outDir = mkdtempSync(join(tmpdir(), 'rentsafe-settlement-test-'));
  const tscBin = resolve(mobileRoot, 'node_modules/typescript/bin/tsc');
  execFileSync(
    process.execPath,
    [
      tscBin,
      resolve(mobileRoot, 'src/data/mockData.ts'),
      resolve(mobileRoot, 'src/utils/validation.ts'),
      resolve(mobileRoot, 'src/utils/settlementRules.ts'),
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
  rules = require(join(outDir, 'utils/settlementRules.js'));
});

after(() => {
  if (outDir) rmSync(outDir, { recursive: true, force: true });
});

describe('Mobile Deposit Settlement & Dispute Rules', () => {
  it('calculates totals and refundable deposit accurately', () => {
    const settlement = mockData.INITIAL_SETTLEMENTS[0];
    const totals = rules.calculateMobileSettlementTotals(settlement);
    assert.equal(totals.totalDeductions, 260);
    assert.equal(totals.refundableAmount, 1990);
    assert.equal(totals.disputedCount, 1);
    assert.equal(totals.pendingCount, 1);
  });

  it('prevents negative or over-deposit deductions', () => {
    const owner = mockData.DEMO_USERS.find((u) => u.role === 'owner');
    const settlement = mockData.INITIAL_SETTLEMENTS[0];

    const neg = rules.addMobileDeduction(
      settlement,
      { title: 'Invalid', category: 'Other', description: 'Negative', amount: -25 },
      owner
    );
    assert.equal(neg.success, false);

    const over = rules.addMobileDeduction(
      settlement,
      { title: 'Too High', category: 'Property Damage', description: 'Over limit', amount: 5000 },
      owner
    );
    assert.equal(over.success, false);
  });

  it('supports independent tenant accept/dispute, owner waive, and finalization', () => {
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const owner = mockData.DEMO_USERS.find((u) => u.role === 'owner');
    const base = mockData.INITIAL_SETTLEMENTS[0];

    // Accepting ded-1 should leave ded-2 disputed
    const accepted = rules.tenantRespondMobileDeduction(base, 'ded-1', 'Accepted', '', tenant);
    assert.equal(accepted.success, true);
    assert.equal(accepted.updated.deductions.find((d) => d.id === 'ded-1').status, 'Accepted');
    assert.equal(accepted.updated.deductions.find((d) => d.id === 'ded-2').status, 'Disputed');

    // Cannot finalize while ded-2 is still disputed
    assert.equal(rules.finalizeMobileSettlement(accepted.updated, owner).success, false);

    // Owner accepts dispute (waives ded-2)
    const waived = rules.ownerRespondMobileDispute(
      accepted.updated,
      'ded-2',
      true,
      'Confirmed pre-existing condition.',
      owner
    );
    assert.equal(waived.success, true);
    assert.equal(waived.updated.deductions.find((d) => d.id === 'ded-2').status, 'Resolved');
    const totals = rules.calculateMobileSettlementTotals(waived.updated);
    assert.equal(totals.totalDeductions, 140);
    assert.equal(totals.refundableAmount, 2110);

    // Finalize now succeeds and locks settlement
    const finalized = rules.finalizeMobileSettlement(waived.updated, owner);
    assert.equal(finalized.success, true);
    assert.equal(finalized.updated.status, 'Finalized');
    assert.equal(
      rules.tenantRespondMobileDeduction(finalized.updated, 'ded-1', 'Disputed', 'Late', tenant)
        .success,
      false
    );
  });

  it('requires dispute reason for tenant and explanation for owner reject', () => {
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const owner = mockData.DEMO_USERS.find((u) => u.role === 'owner');
    const base = mockData.INITIAL_SETTLEMENTS[0];

    assert.equal(
      rules.tenantRespondMobileDeduction(base, 'ded-1', 'Disputed', '   ', tenant).success,
      false
    );
    assert.equal(
      rules.ownerRespondMobileDispute(base, 'ded-2', false, '  ', owner).success,
      false
    );
  });
});
