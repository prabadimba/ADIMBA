import React from 'react';
import { Check, LogOut, ShieldCheck, UserCog, Warehouse } from 'lucide-react';
import { usePos } from '../store/PosContext';
import { USER_ROLE_META } from '../types/pos';
import { Modal } from './Modal';

interface RoleSwitcherDialogProps {
  open: boolean;
  onClose: () => void;
}

export const RoleSwitcherDialog: React.FC<RoleSwitcherDialogProps> = ({
  open,
  onClose,
}) => {
  const {
    activeRole,
    storeProfile,
    cashierUsers,
    requestSwitchAccount,
    logout,
  } = usePos();

  const currentUserName = storeProfile.activeUserName.trim();

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Ganti Akun / Role"
      subtitle="Pilih akun tujuan untuk beralih sesi dengan verifikasi PIN"
      maxWidthClass="max-w-md"
      footer={
        <div className="flex items-center justify-between gap-2">
          <button
            type="button"
            onClick={() => {
              onClose();
              logout();
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--pos-error)]/30 bg-[var(--pos-error-container)] px-3.5 py-2 text-xs font-bold text-[var(--pos-error)] transition hover:opacity-90"
          >
            <LogOut className="h-3.5 w-3.5" />
            Keluar (Logout)
          </button>
          <button
            type="button"
            onClick={onClose}
            className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-xs font-semibold text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container)]"
          >
            Tutup
          </button>
        </div>
      }
    >
      <div className="space-y-2.5">
        {/* Admin */}
        <button
          type="button"
          onClick={() => {
            onClose();
            requestSwitchAccount('ADMIN', storeProfile.adminUsername);
          }}
          className={`flex w-full items-center justify-between gap-3 rounded-2xl border p-3.5 text-left transition ${
            activeRole === 'ADMIN'
              ? 'border-[var(--pos-primary)] bg-[var(--pos-primary-container)]/50'
              : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] hover:border-[var(--pos-outline)]'
          }`}
        >
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]">
              <ShieldCheck className="h-5 w-5" />
            </div>
            <div>
              <div className="text-sm font-bold text-[var(--pos-on-surface)]">
                Admin ({storeProfile.adminUsername})
              </div>
              <div className="text-xs text-[var(--pos-on-surface-variant)]">
                {USER_ROLE_META.ADMIN.tagline}
              </div>
            </div>
          </div>
          {activeRole === 'ADMIN' && (
            <Check className="h-4 w-4 shrink-0 text-[var(--pos-primary)]" />
          )}
        </button>

        {/* Cashier users */}
        {cashierUsers.map((cashier) => {
          const isActive =
            activeRole === 'KASIR' &&
            currentUserName.toLowerCase() === cashier.name.toLowerCase();
          return (
            <button
              key={cashier.id}
              type="button"
              onClick={() => {
                onClose();
                requestSwitchAccount('KASIR', cashier.username);
              }}
              className={`flex w-full items-center justify-between gap-3 rounded-2xl border p-3.5 text-left transition ${
                isActive
                  ? 'border-[var(--pos-secondary)] bg-[var(--pos-secondary-container)]/50'
                  : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] hover:border-[var(--pos-outline)]'
              }`}
            >
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[var(--pos-secondary-container)] text-[var(--pos-on-secondary-container)]">
                  <UserCog className="h-5 w-5" />
                </div>
                <div>
                  <div className="text-sm font-bold text-[var(--pos-on-surface)]">
                    Kasir: {cashier.name} ({cashier.username})
                  </div>
                  <div className="text-xs text-[var(--pos-on-surface-variant)]">
                    {USER_ROLE_META.KASIR.tagline}
                  </div>
                </div>
              </div>
              {isActive && (
                <Check className="h-4 w-4 shrink-0 text-[var(--pos-secondary)]" />
              )}
            </button>
          );
        })}

        {/* SO */}
        <button
          type="button"
          onClick={() => {
            onClose();
            requestSwitchAccount('SO', storeProfile.soUsername);
          }}
          className={`flex w-full items-center justify-between gap-3 rounded-2xl border p-3.5 text-left transition ${
            activeRole === 'SO'
              ? 'border-[var(--pos-tertiary)] bg-[var(--pos-tertiary-container)]/50'
              : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] hover:border-[var(--pos-outline)]'
          }`}
        >
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[var(--pos-tertiary-container)] text-[var(--pos-on-tertiary-container)]">
              <Warehouse className="h-5 w-5" />
            </div>
            <div>
              <div className="text-sm font-bold text-[var(--pos-on-surface)]">
                SO / Gudang ({storeProfile.soUsername})
              </div>
              <div className="text-xs text-[var(--pos-on-surface-variant)]">
                {USER_ROLE_META.SO.tagline}
              </div>
            </div>
          </div>
          {activeRole === 'SO' && (
            <Check className="h-4 w-4 shrink-0 text-[var(--pos-tertiary)]" />
          )}
        </button>
      </div>
    </Modal>
  );
};
