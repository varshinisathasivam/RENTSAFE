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
  outDir = mkdtempSync(join(tmpdir(), 'rentsafe-agr-test-'));
  const tscBin = resolve(mobileRoot, 'node_modules/typescript/bin/tsc');
  execFileSync(
    process.execPath,
    [
      tscBin,
      resolve(mobileRoot, 'src/data/mockData.ts'),
      resolve(mobileRoot, 'src/utils/validation.ts'),
      resolve(mobileRoot, 'src/utils/agreementRules.ts'),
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
  rules = require(join(outDir, 'utils/agreementRules.js'));
});

after(() => {
  if (outDir) rmSync(outDir, { recursive: true, force: true });
});

describe('Mobile Agreement Generator & E-Sign Rules', () => {
  it('enforces Draft -> Pending Signature -> Signed and blocks duplicates/expired', () => {
    const manager = mockData.DEMO_USERS.find((u) => u.role === 'manager');
    const tenant = mockData.DEMO_USERS.find((u) => u.role === 'tenant');
    const owner = mockData.DEMO_USERS.find((u) => u.role === 'owner');

    const created = rules.createMobileAgreementDraft(
      {
        title: 'Test Agreement',
        propertyName: 'Oakwood',
        propertyAddress: '420 Oakwood Ave',
        unitNumber: 'Unit 9',
        tenantId: tenant.id,
        tenantName: tenant.name,
        ownerId: owner.id,
        ownerName: owner.name,
        monthlyRent: 2100,
        securityDeposit: 2100,
        startDate: '2027-01-01',
        endDate: '2027-12-31',
        paymentDueDay: 1,
        terms: 'Standard lease terms',
      },
      manager
    );
    assert.equal(created.success, true);
    assert.equal(created.agreement.status, 'Draft');

    const submitted = rules.submitMobileAgreement(created.agreement, manager);
    assert.equal(submitted.success, true);
    assert.equal(submitted.updated.status, 'Pending Signature');

    const tSigned = rules.signMobileAgreement(submitted.updated, tenant, tenant.name);
    assert.equal(tSigned.success, true);
    assert.equal(tSigned.updated.status, 'Pending Signature');

    // Duplicate tenant signature rejected
    assert.equal(rules.signMobileAgreement(tSigned.updated, tenant, tenant.name).success, false);

    const bothSigned = rules.signMobileAgreement(tSigned.updated, owner, owner.name);
    assert.equal(bothSigned.success, true);
    assert.equal(bothSigned.updated.status, 'Signed');

    // Expiry check on unsigned old agreement
    assert.equal(
      rules.resolveMobileAgreementStatus(
        { ...submitted.updated, endDate: '2024-12-31' },
        '2026-12-27'
      ),
      'Expired'
    );
  });
});
