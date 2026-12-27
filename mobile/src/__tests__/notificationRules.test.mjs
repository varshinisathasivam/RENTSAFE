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

before(() => {
  outDir = mkdtempSync(join(tmpdir(), 'rentsafe-notif-test-'));
  const tscBin = resolve(mobileRoot, 'node_modules/typescript/bin/tsc');
  execFileSync(
    process.execPath,
    [
      tscBin,
      resolve(mobileRoot, 'src/utils/notificationRules.ts'),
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
  rules = require(join(outDir, 'utils/notificationRules.js'));
});

after(() => {
  if (outDir) rmSync(outDir, { recursive: true, force: true });
});

describe('Mobile Notification Rules', () => {
  it('prevents duplicate unread notifications and filters by category', () => {
    let list = [];
    list = rules.appendUniqueNotification(list, {
      title: 'Evidence Added',
      message: 'Kitchen photo uploaded',
      category: 'evidence',
      entityId: 'ev-1',
    });
    list = rules.appendUniqueNotification(list, {
      title: 'Evidence Added',
      message: 'Kitchen photo uploaded',
      category: 'evidence',
      entityId: 'ev-1',
    });
    assert.equal(list.length, 1);

    list = rules.appendUniqueNotification(list, {
      title: 'Deposit Claim',
      message: 'Claim proposed',
      category: 'deposit',
      entityId: 'dc-1',
    });
    assert.equal(rules.filterMobileNotifications(list, 'evidence').length, 1);
    assert.equal(rules.filterMobileNotifications(list, 'deposit').length, 1);
    assert.equal(rules.filterMobileNotifications(list, 'unread').length, 2);

    list = rules.markAllMobileNotificationsRead(list);
    assert.equal(rules.filterMobileNotifications(list, 'unread').length, 0);

    list = rules.deleteMobileNotification(list, list[0].id);
    assert.equal(list.length, 1);
  });
});
