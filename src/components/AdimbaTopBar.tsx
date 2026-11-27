import React from 'react';
import {
  Bell,
  Monitor,
  Moon,
  Settings,
  ShieldCheck,
  Sun,
  UserCog,
  Warehouse,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { APP_THEME_META, USER_ROLE_META } from '../types/pos';

interface AdimbaTopBarProps {
  onOpenRoleSwitcher: () => void;
  onOpenInbox: () => void;
  onOpenSettings: () => void;
}

export const AdimbaTopBar: React.FC<AdimbaTopBarProps> = ({
  onOpenRoleSwitcher,
  onOpenInbox,
  onOpenSettings,
}) => {
  const {
    storeProfile,
    activeRole,
    unreadNotificationCount,
    cycleThemeMode,
  } = usePos();

  const roleDisplayName =
    activeRole === 'KASIR' && storeProfile.activeUserName.trim()
      ? storeProfile.activeUserName.trim()
      : USER_ROLE_META[activeRole].label;

  const RoleIcon =
    activeRole === 'ADMIN'
      ? ShieldCheck
      : activeRole === 'SO'
        ? Warehouse
        : UserCog;

  const ThemeIcon =
    storeProfile.themeMode === 'DARK'
      ? Moon
      : storeProfile.themeMode === 'LIGHT'
        ? Sun
        : Monitor;

  const roleBadgeStyle =
    activeRole === 'ADMIN'
      ? 'bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
      : activeRole === 'SO'
        ? 'bg-[var(--pos-tertiary-container)] text-[var(--pos-on-tertiary-container)]'
        : 'bg-[var(--pos-secondary-container)] text-[var(--pos-on-secondary-container)]';

  return (
    <header className="sticky top-0 z-30 border-b border-[var(--pos-outline-variant)] bg-[var(--pos-surface)]/95 backdrop-blur">
      <div className="flex h-15 items-center justify-between gap-3 px-4 lg:px-6">
        <div className="flex min-w-0 items-center gap-3">
          <img
            src="/images/adimba_launcher_icon.jpg"
            alt="ADIMBA Logo"
            className="h-9 w-9 shrink-0 rounded-xl border border-[var(--pos-outline-variant)] object-cover"
          />
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h1 className="truncate text-base font-extrabold tracking-tight text-[var(--pos-on-surface)] sm:text-lg">
                {storeProfile.storeName}
              </h1>
              <span className="hidden items-center gap-1 rounded-md bg-[var(--pos-success-container)] px-2 py-0.5 text-[11px] font-bold text-[var(--pos-success)] sm:inline-flex">
                <span className="h-1.5 w-1.5 rounded-full bg-[var(--pos-success)]" />
                Offline Aktif
              </span>
            </div>
            <p className="hidden truncate text-xs text-[var(--pos-on-surface-variant)] sm:block">
              ADIMBA POS Retail • {storeProfile.storeAddress || '100% Offline Lokal'}
            </p>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
          <button
            type="button"
            onClick={onOpenRoleSwitcher}
            className={`inline-flex items-center gap-1.5 rounded-xl px-2.5 py-1.5 text-xs font-bold transition hover:opacity-90 sm:px-3 ${roleBadgeStyle}`}
            title="Ganti Role / Akun"
          >
            <RoleIcon className="h-3.5 w-3.5" />
            <span className="max-w-[110px] truncate">{roleDisplayName}</span>
          </button>

          {activeRole === 'ADMIN' && (
            <button
              type="button"
              onClick={onOpenInbox}
              className="relative rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-2 text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container-high)]"
              title="Kotak Masuk Admin"
              aria-label="Kotak Masuk Admin"
            >
              <Bell className="h-4 w-4" />
              {unreadNotificationCount > 0 && (
                <span className="absolute -top-1 -right-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-[var(--pos-error)] px-1 text-[10px] font-bold text-white">
                  {unreadNotificationCount > 99 ? '99+' : unreadNotificationCount}
                </span>
              )}
            </button>
          )}

          <button
            type="button"
            onClick={cycleThemeMode}
            className="rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-2 text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container-high)]"
            title={`Tema: ${APP_THEME_META[storeProfile.themeMode].label}`}
            aria-label="Ganti Tema Tampilan"
          >
            <ThemeIcon className="h-4 w-4" />
          </button>

          <button
            type="button"
            onClick={onOpenSettings}
            className="rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-2 text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container-high)]"
            title="Pengaturan Toko & Tampilan"
            aria-label="Pengaturan"
          >
            <Settings className="h-4 w-4" />
          </button>
        </div>
      </div>
    </header>
  );
};
