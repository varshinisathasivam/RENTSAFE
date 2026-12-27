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
let depositRules;

before(() => {
  outDir = mkdtempSync(join(tmpdir(), 'rentsafe-mobile-test-'));
  const tscBin = resolve(mobileRoot, 'node_modules/typescript/bin/tsc');
  execFileSync(
    process.execPath,
    [
      tscBin,
      resolve(mobileRoot, 'src/data/mockData.ts'),
      resolve(mobileRoot, 'src/utils/validation.ts'),
      resolve(mobileRoot, 'src/utils/depositRules.ts'),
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
  depositRules = require(join(outDir, 'utils/depositRules.js'));
});

after(() => {
  if (outDir) rmSync(outDir, { recursive: true, force: true });
});

describe('Mobile Deposit Protection Rules', () => {
  it('filters visible claims strictly by tenant ownership', () => {
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const manager = mockData.DEMO_USERS.find((u) => u.role === 'manager');

    const tenantClaims = depositRules.getVisibleDepositClaims(
      mockData.INITIAL_DEPOSIT_CLAIMS,
      tenant
    );
    assert.equal(tenantClaims.length, 1);
    assert.equal(tenantClaims[0].id, 'dc-1');

    const managerClaims = depositRules.getVisibleDepositClaims(
      mockData.INITIAL_DEPOSIT_CLAIMS,
      manager
    );
    assert.equal(managerClaims.length, mockData.INITIAL_DEPOSIT_CLAIMS.length);
  });

  it('calculates deposit overview totals accurately per role', () => {
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const manager = mockData.DEMO_USERS.find((u) => u.role === 'manager');

    const tenantSummary = depositRules.calculateDepositSummary(
      mockData.INITIAL_RENTALS,
      mockData.INITIAL_DEPOSIT_CLAIMS,
      tenant
    );
    assert.equal(tenantSummary.totalSecurityDeposits, 2250);
    assert.equal(tenantSummary.activeClaimed, 120);
    assert.equal(tenantSummary.refundableBalance, 2130);

    const managerSummary = depositRules.calculateDepositSummary(
      mockData.INITIAL_RENTALS,
      mockData.INITIAL_DEPOSIT_CLAIMS,
      manager
    );
    assert.equal(managerSummary.totalSecurityDeposits, 5250);
    assert.equal(managerSummary.activeClaimed, 215);
    assert.equal(managerSummary.refundableBalance, 5035);
  });

  it('requires a dispute reason, blocks cross-tenant access, and locks settled claims', () => {
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const manager = mockData.DEMO_USERS.find((u) => u.role === 'manager');
    const ownClaim = mockData.INITIAL_DEPOSIT_CLAIMS[0];
    const otherClaim = mockData.INITIAL_DEPOSIT_CLAIMS[1];

    assert.equal(
      depositRules.applyTenantClaimResponse(otherClaim, tenant, 'Approved', '').success,
      false
    );
    assert.equal(
      depositRules.applyTenantClaimResponse(ownClaim, tenant, 'Disputed', '   ').success,
      false
    );

    const disputed = depositRules.applyTenantClaimResponse(
      ownClaim,
      tenant,
      'Disputed',
      'Normal wear and tear.'
    );
    assert.equal(disputed.success, true);
    assert.equal(disputed.updated.status, 'Disputed');
    assert.equal(disputed.updated.history.length, 2);

    assert.equal(
      depositRules.applyManagerClaimStatus(disputed.updated, tenant, 'Settled').success,
      false
    );

    const settled = depositRules.applyManagerClaimStatus(
      disputed.updated,
      manager,
      'Settled',
      'Resolved with tenant.'
    );
    assert.equal(settled.success, true);
    assert.equal(settled.updated.status, 'Settled');

    assert.equal(
      depositRules.applyManagerClaimStatus(settled.updated, manager, 'Rejected').success,
      false
    );
    assert.equal(
      depositRules.applyTenantClaimResponse(settled.updated, tenant, 'Approved', '').success,
      false
    );
  });
});
