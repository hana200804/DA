import { useState } from 'react';
import {
  ArrowUpRight,
  Check,
  Copy,
  MapPin,
  ShieldCheck,
  Trash2,
  X,
} from 'lucide-react';
import { demoContributors } from '../api';
import { Badge, Evidence, Modal, SignGraphic, useLoad } from '../components';
import { dateLabel, errorMessage, percentage } from '../domain';
import type { Upload } from '../types';

interface DetailProps {
  row: Upload;
  onClose: () => void;
  onDone: (message: string) => void;
}
export function ContributorUploadDetail({ row, onClose, onDone }: DetailProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [confirm, setConfirm] = useState<
    'APPROVE' | 'REJECT' | 'DELETE' | null
  >(null);
  const duplicates = useLoad(() => demoContributors.duplicates(row), [row.id]);
  async function execute() {
    if (!confirm) return;
    setBusy(true);
    setError('');
    try {
      if (confirm === 'DELETE') await demoContributors.remove(row.id);
      else await demoContributors.decide(row.id, confirm);
      onDone(
        confirm === 'DELETE'
          ? 'Đã xóa biển báo khỏi dữ liệu hiển thị.'
          : confirm === 'APPROVE'
            ? 'Đã chấp nhận yêu cầu.'
            : 'Đã từ chối yêu cầu.',
      );
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal
      title="Chi tiết biển báo đăng tải"
      eyebrow={row.id}
      onClose={onClose}
      wide
      busy={busy}
    >
      <div className="review-layout">
        <div>
          <Evidence
            src={row.photoBase64}
            bbox={row.bbox}
            code={row.trafficSignId}
            demo
          />
          <div className="photo-caption">
            <span>Ảnh biển báo</span>
            <span>
              {row.bbox ? 'Có vùng nhận diện AI' : 'Không có vùng nhận diện'}
            </span>
          </div>
        </div>
        <div>
          <div className="review-sign-title">
            <SignGraphic code={row.trafficSignId} />
            <div>
              <span className="code">{row.trafficSignId}</span>
              <h3>{row.trafficSignName || 'Biển báo được đăng tải'}</h3>
            </div>
          </div>
          <div className="confidence">
            <span>Độ tin cậy AI</span>
            <b>{percentage(row.accuracyAI).toFixed(1)}%</b>
            <div>
              <i style={{ width: `${percentage(row.accuracyAI)}%` }} />
            </div>
          </div>
          <dl className="details-list">
            <div>
              <dt>Địa chỉ</dt>
              <dd>{row.fullAddress || 'Chưa có địa chỉ'}</dd>
            </div>
            <div>
              <dt>Tọa độ</dt>
              <dd>
                {row.latitude.toFixed(5)}, {row.longitude.toFixed(5)}{' '}
                <a
                  className="text-button"
                  target="_blank"
                  rel="noreferrer"
                  href={`https://www.openstreetmap.org/?mlat=${row.latitude}&mlon=${row.longitude}#map=18/${row.latitude}/${row.longitude}`}
                  aria-label="Xem vị trí trên bản đồ"
                >
                  <ArrowUpRight size={15} />
                </a>
              </dd>
            </div>
            <div>
              <dt>Người đăng</dt>
              <dd>@{row.createdBy}</dd>
            </div>
            <div>
              <dt>Ngày ghi nhận</dt>
              <dd>{dateLabel(row.createdAt, true)}</dd>
            </div>
            <div>
              <dt>Trạng thái</dt>
              <dd>
                <Badge status={row.status} />
              </dd>
            </div>
          </dl>
        </div>
      </div>
      <section className="duplicates">
        <h3>
          <Copy size={17} /> Biển báo đã duyệt ở vị trí tương tự
        </h3>
        {duplicates.loading ? (
          <p className="muted">Đang kiểm tra biển báo trùng…</p>
        ) : duplicates.error ? (
          <div className="inline-error">
            {duplicates.error}{' '}
            <button className="text-button" onClick={duplicates.refresh}>
              Thử lại
            </button>
          </div>
        ) : duplicates.data?.length ? (
          <div className="duplicate-list">
            {duplicates.data.map((d) => (
              <div key={d.id}>
                <SignGraphic code={d.trafficSignId} />
                <div>
                  <b>{d.trafficSignId}</b>
                  <p>{d.fullAddress}</p>
                  <small>
                    {d.latitude.toFixed(5)}, {d.longitude.toFixed(5)}
                  </small>
                </div>
                <Badge status="APPROVAL" />
              </div>
            ))}
          </div>
        ) : (
          <div className="notice">
            <ShieldCheck size={17} /> Chưa tìm thấy biển báo đã duyệt ở vị trí
            tương tự.
          </div>
        )}
      </section>
      {error && (
        <div className="inline-error" role="alert">
          {error}
        </div>
      )}
      {confirm ? (
        <div className="confirm-box" role="alert">
          <strong>
            {confirm === 'DELETE'
              ? 'Xóa biển báo này?'
              : confirm === 'REJECT'
                ? 'Từ chối yêu cầu này?'
                : 'Phê duyệt biển báo này?'}
          </strong>
          <p>
            {confirm === 'DELETE'
              ? 'Biển báo liên quan sẽ bị loại khỏi dữ liệu hiển thị cho người dùng.'
              : confirm === 'REJECT'
                ? 'Yêu cầu sẽ được chuyển sang trạng thái từ chối.'
                : 'Biển báo sẽ được chuyển sang trạng thái đã duyệt.'}
          </p>
          <div>
            <button
              className="button"
              disabled={busy}
              onClick={() => setConfirm(null)}
            >
              Quay lại
            </button>
            <button
              className={`button ${confirm === 'APPROVE' ? 'primary' : 'danger'}`}
              disabled={busy}
              onClick={execute}
            >
              {busy ? 'Đang xử lý…' : 'Xác nhận'}
            </button>
          </div>
        </div>
      ) : (
        <div className="modal-actions">
          <button className="button" onClick={onClose}>
            Đóng
          </button>
          {row.status === 'PENDING' && (
            <>
              <button
                className="button danger-outline"
                onClick={() => setConfirm('REJECT')}
              >
                <X size={17} />
                Từ chối
              </button>
              <button
                className="button primary"
                disabled={!!duplicates.error || duplicates.loading}
                onClick={() => setConfirm('APPROVE')}
              >
                <Check size={17} />
                Phê duyệt
              </button>
            </>
          )}
          {row.status !== 'DELETED' && (
            <button
              className="button danger-outline"
              onClick={() => setConfirm('DELETE')}
            >
              <Trash2 size={16} />
              Xóa biển báo
            </button>
          )}
        </div>
      )}
    </Modal>
  );
}
