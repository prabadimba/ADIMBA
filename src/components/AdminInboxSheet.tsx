import React from 'react';
import { BellOff, CheckCheck, Trash2 } from 'lucide-react';
import { usePos } from '../store/PosContext';
import { formatDateTime } from '../utils/currency';
import { Modal } from './Modal';

interface AdminInboxSheetProps {
  open: boolean;
  onClose: () => void;
}

export const AdminInboxSheet: React.FC<AdminInboxSheetProps> = ({
  open,
  onClose,
}) => {
  const {
    adminNotifications,
    unreadNotificationCount,
    markNotificationRead,
    markAllNotificationsRead,
    deleteNotification,
    clearAllNotifications,
  } = usePos();

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Kotak Masuk Admin"
      subtitle={
        unreadNotificationCount > 0
          ? `${unreadNotificationCount} notifikasi belum dibaca`
          : 'Pantau pembatalan, edit transaksi, dan aktivitas penting'
      }
      maxWidthClass="max-w-xl"
      footer={
        adminNotifications.length > 0 ? (
          <div className="flex items-center justify-between gap-2">
            <button
              type="button"
              onClick={markAllNotificationsRead}
              className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary-container)] px-3.5 py-2 text-xs font-bold text-[var(--pos-on-primary-container)] transition hover:opacity-90"
            >
              <CheckCheck className="h-3.5 w-3.5" />
              Tandai Semua Dibaca
            </button>
            <button
              type="button"
              onClick={clearAllNotifications}
              className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-error-container)] px-3.5 py-2 text-xs font-bold text-[var(--pos-error)] transition hover:opacity-90"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Bersihkan Semua
            </button>
          </div>
        ) : undefined
      }
    >
      {adminNotifications.length === 0 ? (
        <div className="flex flex-col items-center justify-center py-10 text-center">
          <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-[var(--pos-surface-container)] text-[var(--pos-on-surface-variant)]">
            <BellOff className="h-6 w-6" />
          </div>
          <p className="text-sm font-semibold text-[var(--pos-on-surface)]">
            Belum ada notifikasi aktivitas
          </p>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Pembatalan atau perubahan transaksi akan tercatat otomatis di sini.
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {adminNotifications.map((item) => (
            <div
              key={item.id}
              onClick={() => {
                if (!item.isRead) markNotificationRead(item.id);
              }}
              className={`cursor-pointer rounded-2xl border p-3.5 transition ${
                item.isRead
                  ? 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)]/50'
                  : 'border-[var(--pos-primary)]/40 bg-[var(--pos-primary-container)]/30'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    {!item.isRead && (
                      <span className="h-2 w-2 shrink-0 rounded-full bg-[var(--pos-primary)]" />
                    )}
                    <h4 className="truncate text-sm font-bold text-[var(--pos-on-surface)]">
                      {item.title}
                    </h4>
                  </div>
                  <p className="mt-1 text-xs leading-relaxed text-[var(--pos-on-surface-variant)]">
                    {item.message}
                  </p>
                  <p className="mt-1.5 text-[11px] font-medium text-[var(--pos-on-surface-variant)]">
                    {formatDateTime(item.createdAt)}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    deleteNotification(item.id);
                  }}
                  className="rounded-lg p-1.5 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-error-container)] hover:text-[var(--pos-error)]"
                  title="Hapus notifikasi"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </Modal>
  );
};
