import { cleanup, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, expect, test } from 'vitest';
import { SignReviews } from '../../src/pages/SignReviews';
import { reviewSign } from '../fixtures/review';

const queue = 'http://localhost/api/v1/admin/review-queue';
const detail = 'http://localhost/api/v1/admin/signs/sign-1';
const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => {
  cleanup();
  server.resetHandlers();
});
afterAll(() => server.close());

function renderQueue() {
  const user = userEvent.setup();
  render(<SignReviews token="moderator-token" notify={() => {}} />);
  return user;
}

test('CT-W01 giữ thứ tự API và hiển thị ba nhãn gợi ý', async () => {
  server.use(
    http.get(queue, () =>
      HttpResponse.json({
        items: [
          reviewSign,
          { ...reviewSign, id: 'sign-2', suggestion: 'WAIT', confidence: 0.75 },
          {
            ...reviewSign,
            id: 'sign-3',
            suggestion: 'INSPECT',
            confidence: 0.7,
          },
        ],
        total: 3,
      }),
    ),
  );
  renderQueue();
  const [, ...rows] = await screen.findAllByRole('row');
  expect(
    rows.map((row) => within(row).getAllByRole('cell')[3].textContent),
  ).toEqual(['Nên duyệt', 'Chờ thêm', 'Cần xem kỹ']);
});

test('CT-W02 hiển thị phân bố mã và ảnh cắt của từng đề xuất', async () => {
  const cover = 'https://images.example.test/cover.jpg';
  server.use(
    http.get(queue, () => HttpResponse.json({ items: [reviewSign], total: 1 })),
    http.get(detail, () =>
      HttpResponse.json({
        ...reviewSign,
        suggestion: 'INSPECT',
        coverCropUrl: cover,
      }),
    ),
  );
  const user = renderQueue();
  await user.click(await screen.findByRole('button', { name: 'Xem xét' }));
  const dialog = within(await screen.findByRole('dialog'));
  expect(await dialog.findByText('P.123a (1,2) · P.123b (0,8)')).toBeTruthy();
  expect(
    dialog.getByText('Có mã cạnh tranh P.123b từ các đề xuất.'),
  ).toBeTruthy();
  expect(
    dialog
      .getByRole('img', { name: 'Ảnh thực tế biển P.123a' })
      .getAttribute('src'),
  ).toBe(cover);

  for (const [index, submission] of reviewSign.submissions.entries()) {
    await user.click(
      dialog.getByRole('button', {
        name: `Ảnh ${index + 1} · ${submission.signTypeCode}`,
      }),
    );
    expect(
      dialog
        .getByRole('img', {
          name: `Ảnh thực tế biển ${submission.signTypeCode}`,
        })
        .getAttribute('src'),
    ).toBe(submission.cropUrl);
  }
});

test('CT-W03 báo hồ sơ đã được xử lý và tải lại khi API trả 409', async () => {
  let processed = false;
  server.use(
    http.get(queue, () =>
      HttpResponse.json({
        items: processed ? [] : [reviewSign],
        total: processed ? 0 : 1,
      }),
    ),
    http.get(detail, () =>
      HttpResponse.json(
        processed
          ? { ...reviewSign, status: 'APPROVED', suggestion: null, version: 8 }
          : reviewSign,
      ),
    ),
    http.post(detail + '/approve', () => {
      processed = true;
      return HttpResponse.json(
        { code: 'SIGN_ALREADY_PROCESSED' },
        { status: 409 },
      );
    }),
  );
  const user = renderQueue();
  await user.click(await screen.findByRole('button', { name: 'Xem xét' }));
  const dialog = within(await screen.findByRole('dialog'));
  await user.click(await dialog.findByRole('button', { name: 'Phê duyệt' }));
  await user.click(dialog.getByRole('button', { name: 'Xác nhận' }));
  expect((await dialog.findByRole('alert')).textContent).toMatch(
    /Biển đã được người khác xử lý/,
  );
  expect(await dialog.findByText('Đã duyệt', { exact: true })).toBeTruthy();
  expect(await screen.findByText('Không có hồ sơ cần xem xét')).toBeTruthy();
  expect(dialog.queryByRole('button', { name: 'Phê duyệt' })).toBeNull();
});
