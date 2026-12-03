import type { Admin, Filters, Upload } from './types';
import {
  decideUpload,
  matches,
  nearbyApproved,
  paginate,
  readDemo,
  stats,
  userInfo,
  writeDemo,
} from './demo';

import { demoAdminEmail, demoAdminId } from './accountTypes.ts';
import { accountsDemo } from './accountsDemo.ts';
import { catalogDemo } from './catalogDemo.ts';
import { compareDemo } from './compareDemo.ts';
import { createReviewApi } from './reviewApi.ts';
import { reviewDemo } from './reviewDemo.ts';

export const isDemo = import.meta.env.VITE_DATA_MODE === 'demo';
export const signaSessionApi = createReviewApi();
export const comparisonApi = isDemo ? compareDemo : signaSessionApi;
export const accountsApi = isDemo ? accountsDemo : signaSessionApi;
export const catalogApi = isDemo ? catalogDemo : signaSessionApi;
export const reviewApi = isDemo ? reviewDemo : signaSessionApi;

export const sessionApi = isDemo
  ? {
      async login(): Promise<Admin> {
        return {
          id: demoAdminId,
          username: demoAdminId,
          fullName: 'Quản trị viên',
          email: demoAdminEmail,
          role: 'ADMIN',
          sessionId: 'demo-session',
        };
      },
      async logout() {},
    }
  : signaSessionApi;

function sorted<T extends { createdAt: string }>(rows: T[], sort: string) {
  return [...rows].sort((a, b) =>
    sort === 'oldest'
      ? a.createdAt.localeCompare(b.createdAt)
      : b.createdAt.localeCompare(a.createdAt),
  );
}

export const demoContributors = {
  async users(f: Filters) {
    const rows = stats(readDemo()).filter((u) => matches(f.query, u.custId));
    rows.sort((a, b) =>
      f.sort === 'pending' ? b.pending - a.pending : b.approval - a.approval,
    );
    return paginate(rows, f.page, f.size);
  },
  async user(username: string) {
    return userInfo(readDemo(), username);
  },
  async history(username: string, page: number) {
    return paginate(
      sorted(
        readDemo().uploads.filter((u) => u.createdBy === username),
        'newest',
      ),
      page,
      6,
    );
  },
  async duplicates(row: Upload) {
    return nearbyApproved(readDemo().uploads, row);
  },
  async decide(id: string, decision: 'APPROVE' | 'REJECT') {
    const db = readDemo();
    decideUpload(db, id, decision);
    writeDemo(db);
  },
  async remove(id: string) {
    const db = readDemo();
    const row = db.uploads.find((u) => u.id === id);
    if (!row || row.status === 'DELETED')
      throw new Error('Biển báo đã bị xóa hoặc không tồn tại.');
    row.status = 'DELETED';
    writeDemo(db);
  },
};
