import { act, cleanup, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, expect, test, vi } from 'vitest';
import { SignReviews } from '../../src/pages/SignReviews';
import { reviewSign } from '../fixtures/review';

import { ReviewMap } from '../../src/reviewMap';

const mapEvents = vi.hoisted(() => new Map<string, () => void>());

vi.mock('maplibre-gl', () => ({
  setWorkerUrl: vi.fn(),
  Map: class {
    constructor(readonly options: { container: HTMLElement }) {}
    addControl() {}
    jumpTo() {}
    remove() {
      mapEvents.clear();
    }
    on(type: string, callback: () => void) {
      mapEvents.set(type, callback);
      return { unsubscribe: () => this.off(type) };
    }
    off(type: string) {
      mapEvents.delete(type);
    }
    getBounds() {
      return {
        getWest: () => 105,
        getSouth: () => 20,
        getEast: () => 106,
        getNorth: () => 22,
      };
    }
    getCenter() {
      return { wrap: () => ({ lat: 21, lng: 105.5 }) };
    }
    getZoom() {
      return 13.5;
    }
  },
  NavigationControl: class {},
  Marker: class {
    readonly element: HTMLElement;
    constructor(options: { element?: HTMLElement }) {
      this.element = options.element ?? document.createElement('div');
    }
    setLngLat() {
      return this;
    }
    setDraggable() {
      return this;
    }
    on() {}
    addTo(map: { options: { container: HTMLElement } }) {
      map.options.container.append(this.element);
      return this;
    }
    getElement() {
      return this.element;
    }
    remove() {
      this.element.remove();
    }
  },
}));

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
  expect(
    dialog
      .getByRole('group', {
        name: 'Vị trí biển và các biển đã duyệt lân cận',
      })
      .querySelector('[aria-label="Ghim vị trí biển"]'),
  ).toBeTruthy();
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

test('CT-W04 lấy khung nhìn sau moveend và hủy lần tải nếu bản đồ tiếp tục di chuyển', () => {
  vi.useFakeTimers();
  try {
    const onViewport = vi.fn();
    const { unmount } = render(
      <ReviewMap center={reviewSign.location} onViewport={onViewport} />,
    );
    act(() => vi.advanceTimersByTime(250));
    expect(onViewport).toHaveBeenCalledTimes(1);
    expect(onViewport).toHaveBeenLastCalledWith({
      bounds: [105, 20, 106, 22],
      center: { lat: 21, lng: 105.5 },
      zoom: 14,
    });

    mapEvents.get('moveend')?.();
    act(() => vi.advanceTimersByTime(150));
    mapEvents.get('movestart')?.();
    act(() => vi.advanceTimersByTime(250));
    expect(onViewport).toHaveBeenCalledTimes(1);

    mapEvents.get('moveend')?.();
    act(() => vi.advanceTimersByTime(250));
    expect(onViewport).toHaveBeenCalledTimes(2);
    mapEvents.get('moveend')?.();
    unmount();
    act(() => vi.advanceTimersByTime(250));
    expect(onViewport).toHaveBeenCalledTimes(2);
  } finally {
    vi.useRealTimers();
  }
});
