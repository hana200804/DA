import { expect, test, type Page } from '@playwright/test';
import { reviewSign } from '../fixtures/review';

async function serveSignaFixture(page: Page, role: 'MODERATOR' | 'USER') {
  const email =
    role === 'MODERATOR' ? 'reviewer@example.test' : 'user@example.test';
  const token = role === 'MODERATOR' ? 'moderator-token' : 'user-token';
  const password = 'fixture-password';
  const identity = {
    id: 'account-1',
    displayName:
      role === 'MODERATOR'
        ? 'Kiểm duyệt viên thử nghiệm'
        : 'Người dùng thử nghiệm',
    email,
    role,
    permissions:
      role === 'MODERATOR'
        ? ['review:decide', 'audit:read']
        : ['submission:create'],
  };
  const accountRequests: (string | undefined)[] = [];
  let approved = false;

  await page.route('**/api/v1/**', async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    const authorization = request.headers().authorization;
    if (path === '/api/v1/auth/login' && method === 'POST') {
      expect(request.postDataJSON()).toEqual({
        email,
        password,
        client: 'WEB',
      });
      return route.fulfill({
        json: {
          token,
          user: identity,
          expiresAt: new Date(Date.now() + 60_000).toISOString(),
        },
      });
    }
    if (path === '/api/v1/admin/users') {
      accountRequests.push(authorization);
      return route.fulfill({ status: 403, json: { code: 'FORBIDDEN' } });
    }
    expect(authorization).toBe(`Bearer ${token}`);
    if (path === '/api/v1/me' && method === 'GET')
      return route.fulfill({ json: identity });
    if (path === '/api/v1/admin/review-queue' && method === 'GET')
      return route.fulfill({
        json: { items: approved ? [] : [reviewSign], total: approved ? 0 : 1 },
      });
    if (path === '/api/v1/admin/signs/sign-1' && method === 'GET')
      return route.fulfill({ json: reviewSign });
    if (path === '/api/v1/admin/signs/sign-1/approve' && method === 'POST') {
      expect(request.postDataJSON()).toEqual({ version: reviewSign.version });
      approved = true;
      return route.fulfill({ status: 204 });
    }
    if (path === '/api/v1/admin/audit-logs' && method === 'GET') {
      const items = approved
        ? [
            {
              id: 'audit-1',
              entityType: 'SIGN',
              entityId: reviewSign.id,
              action: 'APPROVED',
              actorType: 'USER',
              actorId: identity.id,
              actorName: identity.displayName,
              createdAt: '2026-01-15T08:30:00Z',
            },
          ]
        : [];
      return route.fulfill({ json: { items, total: items.length } });
    }
    throw new Error(`Yêu cầu ngoài kịch bản kiểm thử: ${method} ${path}`);
  });
  await page.route(/^https?:\/\/(?!127\.0\.0\.1:5183\/)/, (route) =>
    route.abort(),
  );
  return { email, password, token, accountRequests };
}

async function signIn(
  page: Page,
  path: string,
  account: { email: string; password: string },
) {
  await page.goto(path);
  await page.getByLabel('Email', { exact: true }).fill(account.email);
  await page.getByPlaceholder('Nhập mật khẩu').fill(account.password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
}

test('E2E-W01 kiểm duyệt viên duyệt biển và thấy lịch sử phê duyệt', async ({
  page,
}) => {
  const moderator = await serveSignaFixture(page, 'MODERATOR');
  await signIn(page, '/#pending', moderator);
  await page.getByRole('button', { name: 'Xem xét' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('button', { name: 'Phê duyệt', exact: true }).click();
  await dialog.getByRole('button', { name: 'Xác nhận', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  await expect(page.getByText('Không có hồ sơ cần xem xét')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Xem xét' })).toHaveCount(0);

  await page
    .getByRole('navigation')
    .getByRole('button', { name: 'Lịch sử xử lý' })
    .click();
  const auditRow = page.getByRole('row').filter({ hasText: reviewSign.id });
  await expect(
    auditRow.getByRole('cell', { name: 'Phê duyệt', exact: true }),
  ).toBeVisible();
  await expect(
    auditRow.getByRole('button', { name: 'Kiểm duyệt viên thử nghiệm' }),
  ).toBeVisible();
});

test('E2E-W02 chặn MODERATOR mở trang người dùng và xử lý quyền API 403', async ({
  page,
}) => {
  const moderator = await serveSignaFixture(page, 'MODERATOR');
  await signIn(page, '/#accounts', moderator);
  await expect(
    page.getByText('Bạn không có quyền truy cập', { exact: true }),
  ).toBeVisible();
  await expect(
    page
      .getByRole('navigation')
      .getByRole('button', { name: 'Quản lý người dùng' }),
  ).toHaveCount(0);
  expect(moderator.accountRequests).toEqual([]);

  const status = await page.evaluate(async (token) => {
    const response = await fetch('/api/v1/admin/users', {
      headers: { Authorization: `Bearer ${token}` },
    });
    return response.status;
  }, moderator.token);
  expect(status).toBe(403);
  expect(moderator.accountRequests).toEqual([`Bearer ${moderator.token}`]);
});

test('E2E-W03 tài khoản USER bị từ chối đăng nhập web quản trị', async ({
  page,
}) => {
  const user = await serveSignaFixture(page, 'USER');
  await signIn(page, '/#pending', user);
  await expect(page.getByRole('alert')).toContainText(/quyền/i);
  await expect(
    page.getByRole('heading', { name: 'Đăng nhập quản trị' }),
  ).toBeVisible();
  await expect(
    page.getByRole('heading', { name: 'Biển báo chờ duyệt.' }),
  ).toHaveCount(0);
  await expect(
    page.evaluate(() => sessionStorage.getItem('visionmap.session.signa')),
  ).resolves.toBeNull();
});
