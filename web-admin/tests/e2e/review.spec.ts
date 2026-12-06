import { expect, test, type Page } from '@playwright/test';
import { reviewSign } from '../fixtures/review';

const publishedSign = {
  ...reviewSign,
  id: 'published-1',
  location: { lat: 21.019, lng: 105.811 },
  status: 'APPROVED',
  source: 'OSM_DEMO',
};

async function serveSignaFixture(
  page: Page,
  role: 'ADMIN' | 'MODERATOR' | 'USER',
) {
  const email = role.toLowerCase() + '@example.test';
  const token = role.toLowerCase() + '-token';
  const password = 'fixture-password';
  const identity = {
    id: 'account-1',
    displayName:
      role === 'USER' ? 'Người dùng thử nghiệm' : 'Kiểm duyệt viên thử nghiệm',
    email,
    role,
    permissions:
      role === 'USER'
        ? ['submission:create']
        : [
            'review:decide',
            'audit:read',
            'recognition:compare',
            ...(role === 'ADMIN' ? ['sign:edit'] : []),
          ],
  };
  const viewports: { bbox: number[]; zoom: number }[] = [];
  const decisions: {
    version: number;
    location?: { lat: number; lng: number };
  }[] = [];
  const created: {
    signTypeCode: string;
    location: { lat: number; lng: number };
  }[] = [];
  const accountRequests: (string | undefined)[] = [];
  let approved = false;

  await page.route('**/api/v1/**', async (route) => {
    const request = route.request();
    const { pathname: path, searchParams } = new URL(request.url());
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
    if (path === '/api/v1/signs' && method === 'GET') {
      const zoom = Number(searchParams.get('zoom'));
      const bbox = searchParams.get('bbox')!.split(',').map(Number);
      viewports.push({ bbox, zoom });
      return route.fulfill({
        json:
          zoom < 14
            ? {
                mode: 'CLUSTERS',
                items: [{ location: publishedSign.location, count: 501 }],
              }
            : { mode: 'SIGNS', items: [publishedSign] },
      });
    }
    if (path === '/api/v1/sign-types' && method === 'GET')
      return route.fulfill({
        json: {
          items: [
            { code: publishedSign.signTypeCode, name: publishedSign.signName },
          ],
        },
      });
    expect(authorization).toBe(`Bearer ${token}`);
    if (path === '/api/v1/me' && method === 'GET')
      return route.fulfill({ json: identity });
    if (path === '/api/v1/admin/review-queue' && method === 'GET')
      return route.fulfill({
        json: { items: approved ? [] : [reviewSign], total: approved ? 0 : 1 },
      });
    if (path === '/api/v1/admin/signs/sign-1' && method === 'GET')
      return route.fulfill({
        json: {
          ...reviewSign,
          nearbySigns: [
            { ...publishedSign, location: { lat: 21.0303, lng: 105.8004 } },
          ],
        },
      });
    if (path === '/api/v1/admin/signs/published-1' && method === 'GET')
      return route.fulfill({ json: publishedSign });
    if (path === '/api/v1/admin/signs' && method === 'POST') {
      created.push(request.postDataJSON());
      return route.fulfill({ status: 201 });
    }
    if (path === '/api/v1/admin/signs/sign-1/approve' && method === 'POST') {
      decisions.push(request.postDataJSON());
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
  await page.route('https://tile.openstreetmap.org/**', (route) =>
    route.fulfill({
      contentType: 'image/png',
      body: Buffer.from(
        'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jT2kAAAAASUVORK5CYII=',
        'base64',
      ),
    }),
  );
  return {
    email,
    password,
    token,
    accountRequests,
    viewports,
    decisions,
    created,
  };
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

test('FR-37 hiển thị thẻ do API trả về và nêu cấu hình so sánh 640 px', async ({
  page,
}) => {
  const moderator = await serveSignaFixture(page, 'MODERATOR');
  await page.route('**/api/v1/recognition/models', (route) =>
    route.fulfill({
      json: {
        models: [
          {
            modelName: 'detr',
            modelVersion: 'detr-r50-v1',
            modelCard: { evaluations: [{ split: 'test', map50: 0.88 }] },
          },
        ],
      },
    }),
  );
  await signIn(page, '/#compare', moderator);
  await expect(page).toHaveTitle('Signa · So sánh mô hình');
  await expect(
    page.getByRole('link', { name: 'Signa — Tổng quan' }),
  ).toBeVisible();
  await expect(page.getByText('88.00%', { exact: true })).toBeVisible();
  await expect(
    page.getByRole('row').filter({ hasText: 'YOLOv8' }),
  ).toContainText('Chưa có kết quả đánh giá.');
  await expect(page.getByText('Chỉ số tham khảo')).toHaveCount(0);
  await expect(page.getByText(/cấu hình so sánh công bằng/i)).toContainText(
    /640 px.*v1\.1.*pycocotools.*82,19% với YOLOv5s, 81,11% với YOLOv8s/,
  );
  await expect(
    page.getByText(/YOLOv8s 960-syn là lượt cải tiến riêng/),
  ).toContainText(/nằm ngoài phép so sánh 640 px/);
});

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
  expect(moderator.decisions).toEqual([{ version: reviewSign.version }]);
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

test('E2E-W04 kéo, cuộn để zoom, chọn cụm và chọn biển', async ({ page }) => {
  const fixture = await serveSignaFixture(page, 'ADMIN');
  await signIn(page, '/#map', fixture);
  const map = page.getByRole('group', { name: 'Bản đồ quản lý biển báo' });
  const canvas = map.locator('canvas');
  await canvas.scrollIntoViewIfNeeded();
  const area = (await canvas.boundingBox())!;
  const x = area.x + area.width / 2;
  const centerY = area.y + area.height / 2;
  async function expectSignAt(px: number) {
    await expect
      .poll(async () => {
        await page.mouse.move(px, centerY - 24);
        await page.mouse.move(px, centerY);
        return canvas.getAttribute('title');
      })
      .toBe('P.123a · Minh hoạ từ OSM');
  }
  await expectSignAt(x);
  await expect(
    page.getByRole('link', { name: '© OpenStreetMap contributors (ODbL)' }),
  ).toHaveAttribute('href', 'https://www.openstreetmap.org/copyright');
  await page.getByText('Danh sách biển trong vùng', { exact: false }).click();
  await expect(
    page.getByRole('option', { name: /P\.123a.*Minh hoạ từ OSM/ }),
  ).toHaveCount(1);
  await page.getByText('Danh sách biển trong vùng', { exact: false }).click();
  await expect(
    map.getByRole('button', { name: 'Phóng to bản đồ' }),
  ).toBeVisible();
  const y = centerY + 65;
  await page.mouse.move(x, y);
  await page.mouse.down();
  await page.mouse.move(x + 90, y, { steps: 9 });
  expect(fixture.viewports).toHaveLength(1);
  await page.mouse.up();
  await expect.poll(() => fixture.viewports.length).toBe(2);
  expect(fixture.viewports[1].bbox[0]).toBeLessThan(
    fixture.viewports[0].bbox[0],
  );
  expect(fixture.viewports[1].zoom).toBe(14);
  await expectSignAt(x + 90);

  await page.mouse.move(x, y);
  await page.mouse.wheel(0, 370);
  const cluster = map.getByRole('button', { name: 'Phóng to cụm 501 biển' });
  await expect(cluster).toBeVisible();
  expect(fixture.viewports.at(-1)!.zoom).toBeLessThan(14);
  await cluster.click();
  await expectSignAt(x);
  await page.mouse.click(x, centerY);
  await expect(
    page.getByRole('heading', { name: publishedSign.signName }),
  ).toBeVisible();
  await expect(
    page.getByText('Minh hoạ từ OSM', { exact: true }),
  ).toBeVisible();
  await expect(page.getByText('Đã duyệt', { exact: true })).toHaveCount(0);

  await page.getByText('Tới tọa độ').click();
  await page.getByLabel('Vĩ độ bản đồ').fill('21.019');
  await page.getByLabel('Kinh độ bản đồ').fill('105.827');
  await page.getByRole('button', { name: 'Tới vị trí' }).click();
  await expect
    .poll(() => {
      const [west, , east] = fixture.viewports.at(-1)!.bbox;
      return (west + east) / 2;
    })
    .toBeCloseTo(105.827, 5);
});

test('E2E-W05 đặt ghim mới bằng cách chọn vị trí trên bản đồ', async ({
  page,
}) => {
  const fixture = await serveSignaFixture(page, 'ADMIN');
  await signIn(page, '/#map', fixture);
  const map = page.getByRole('group', { name: 'Bản đồ quản lý biển báo' });
  await page.getByRole('button', { name: 'Thêm biển', exact: true }).click();
  await page.getByLabel('Mã biển').selectOption(publishedSign.signTypeCode);
  const save = page.getByRole('button', { name: 'Lưu biển' });
  await expect(save).toBeDisabled();
  await map.locator('canvas').click({ position: { x: 200, y: 130 } });
  await expect(
    map.getByRole('button', { name: 'Ghim vị trí biển' }),
  ).toBeVisible();
  const lat = Number(
    await page
      .getByRole('spinbutton', { name: 'Vĩ độ', exact: true })
      .inputValue(),
  );
  const lng = Number(
    await page
      .getByRole('spinbutton', { name: 'Kinh độ', exact: true })
      .inputValue(),
  );
  await save.click();
  await expect(page.getByText('Đã thêm biển lên bản đồ.')).toBeVisible();
  expect(fixture.created).toEqual([
    {
      headingDeg: null,
      signTypeCode: publishedSign.signTypeCode,
      location: { lat, lng },
    },
  ]);
});

test('E2E-W06 kéo ghim trong hàng đợi và gửi tọa độ đã sửa', async ({
  page,
}) => {
  const fixture = await serveSignaFixture(page, 'MODERATOR');
  await signIn(page, '/#pending', fixture);
  await page.getByRole('button', { name: 'Xem xét' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('button', { name: 'Sửa rồi duyệt' }).click();
  const map = dialog.getByRole('group', { name: 'Bản đồ chỉnh vị trí biển' });
  const pin = map.getByRole('button', { name: 'Ghim vị trí biển' });
  await expect(
    dialog.getByText('Minh hoạ từ OSM', { exact: true }),
  ).toBeVisible();
  await pin.scrollIntoViewIfNeeded();
  const pinBox = (await pin.boundingBox())!;
  const x = pinBox.x + pinBox.width / 2;
  const y = pinBox.y + pinBox.height / 2;
  await page.mouse.move(x, y);
  await page.mouse.down();
  await page.mouse.move(x + 48, y - 24, { steps: 8 });
  await page.mouse.up();
  const lat = Number(await dialog.getByLabel('Vĩ độ').inputValue());
  const lng = Number(await dialog.getByLabel('Kinh độ').inputValue());
  expect(lat).toBeGreaterThan(reviewSign.location.lat);
  expect(lng).toBeGreaterThan(reviewSign.location.lng);
  await dialog.getByRole('button', { name: 'Xác nhận', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(fixture.decisions).toEqual([
    { version: reviewSign.version, location: { lat, lng } },
  ]);
});
