import React, { useState } from 'react';
import {
  ArrowLeft,
  Eye,
  EyeOff,
  Lock,
  ShieldCheck,
  Store,
  UserCog,
  Warehouse,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { UserRole } from '../types/pos';

export const LoginScreen: React.FC = () => {
  const {
    storeProfile,
    cashierUsers,
    pendingSwitchAccount,
    clearPendingSwitchAccount,
    loginWithCredentials,
  } = usePos();

  const [username, setUsername] = useState(
    pendingSwitchAccount?.targetUsername ?? storeProfile.adminUsername
  );
  const [pin, setPin] = useState('');
  const [showPin, setShowPin] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleQuickRoleSelect = (role: UserRole, targetUsername: string) => {
    setUsername(targetUsername);
    setPin('');
    setError(null);
    void role;
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const res = loginWithCredentials(username, pin);
    if (!res.ok) {
      setError(res.message);
    } else {
      setError(null);
    }
  };

  const showDefaultHint =
    storeProfile.adminPin === '1234' &&
    storeProfile.kasirPin === '1234' &&
    storeProfile.soPin === '1234';

  return (
    <div className="flex min-h-screen items-center justify-center bg-[var(--pos-bg)] p-4">
      <div className="grid w-full max-w-4xl overflow-hidden rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] shadow-2xl md:grid-cols-2">
        {/* Brand Panel */}
        <div className="relative flex flex-col justify-between overflow-hidden bg-[#1E40AF] p-7 text-white">
          <img
            src="/images/img_umkm_banner.jpg"
            alt="UMKM Retail"
            className="absolute inset-0 h-full w-full object-cover opacity-20 mix-blend-luminosity"
          />
          <div className="relative z-10">
            <div className="flex items-center gap-3">
              <img
                src="/images/adimba_launcher_icon.jpg"
                alt="ADIMBA"
                className="h-12 w-12 rounded-2xl border border-white/25 object-cover shadow-md"
              />
              <div>
                <span className="text-xs font-bold tracking-widest text-blue-200 uppercase">
                  POS Retail Offline
                </span>
                <h1 className="text-2xl font-black tracking-tight">ADIMBA</h1>
              </div>
            </div>
            <div className="mt-6 flex items-center gap-2 rounded-xl bg-white/10 px-3 py-2 text-xs font-semibold backdrop-blur-sm">
              <Store className="h-4 w-4 text-blue-200" />
              <span className="truncate">{storeProfile.storeName}</span>
            </div>
          </div>

          <div className="relative z-10 mt-8 space-y-2">
            <h2 className="text-xl leading-snug font-bold">
              Kasir Cepat, Multi-Satuan, &amp; Pembukuan Lokal
            </h2>
            <p className="text-xs leading-relaxed text-blue-100">
              Kelola katalog stok, kasbon pelanggan, restock supplier, dan laporan laba rugi 100% offline langsung dari perangkat Anda.
            </p>
          </div>
        </div>

        {/* Login Form Panel */}
        <div className="flex flex-col justify-center p-6 sm:p-8">
          {pendingSwitchAccount && (
            <button
              type="button"
              onClick={clearPendingSwitchAccount}
              className="mb-4 inline-flex w-fit items-center gap-1.5 text-xs font-bold text-[var(--pos-primary)] hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Pilih akun lain
            </button>
          )}

          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            {pendingSwitchAccount
              ? 'Verifikasi Ganti Akun'
              : 'Masuk ke ADIMBA POS'}
          </h2>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Pilih akun atau masukkan username dan PIN Anda.
          </p>

          {/* Quick Role Chips */}
          <div className="mt-4 flex flex-wrap gap-1.5">
            <button
              type="button"
              onClick={() =>
                handleQuickRoleSelect('ADMIN', storeProfile.adminUsername)
              }
              className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                username.toLowerCase() ===
                storeProfile.adminUsername.toLowerCase()
                  ? 'border-[var(--pos-primary)] bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
                  : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)]'
              }`}
            >
              <ShieldCheck className="h-3.5 w-3.5" />
              Admin
            </button>

            {cashierUsers.map((c) => (
              <button
                key={c.id}
                type="button"
                onClick={() => handleQuickRoleSelect('KASIR', c.username)}
                className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                  username.toLowerCase() === c.username.toLowerCase()
                    ? 'border-[var(--pos-secondary)] bg-[var(--pos-secondary-container)] text-[var(--pos-on-secondary-container)]'
                    : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)]'
                }`}
              >
                <UserCog className="h-3.5 w-3.5" />
                {c.name}
              </button>
            ))}

            <button
              type="button"
              onClick={() =>
                handleQuickRoleSelect('SO', storeProfile.soUsername)
              }
              className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                username.toLowerCase() ===
                storeProfile.soUsername.toLowerCase()
                  ? 'border-[var(--pos-tertiary)] bg-[var(--pos-tertiary-container)] text-[var(--pos-on-tertiary-container)]'
                  : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)]'
              }`}
            >
              <Warehouse className="h-3.5 w-3.5" />
              SO / Gudang
            </button>
          </div>

          <form onSubmit={handleSubmit} className="mt-5 space-y-4">
            <div>
              <label className="mb-1.5 block text-xs font-bold text-[var(--pos-on-surface-variant)]">
                Username
              </label>
              <input
                type="text"
                autoComplete="username"
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value);
                  setError(null);
                }}
                placeholder="admin / kasir / so"
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3.5 py-2.5 text-sm font-semibold text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-bold text-[var(--pos-on-surface-variant)]">
                PIN Akses
              </label>
              <div className="relative">
                <Lock className="absolute top-3 left-3.5 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
                <input
                  type={showPin ? 'text' : 'password'}
                  inputMode="numeric"
                  autoComplete="current-password"
                  value={pin}
                  onChange={(e) => {
                    setPin(e.target.value);
                    setError(null);
                  }}
                  placeholder="Masukkan PIN…"
                  className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2.5 pr-10 pl-10 font-mono-num text-sm font-bold tracking-widest text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() => setShowPin((v) => !v)}
                  className="absolute top-2.5 right-3 text-[var(--pos-on-surface-variant)] hover:text-[var(--pos-on-surface)]"
                  aria-label={showPin ? 'Sembunyikan PIN' : 'Lihat PIN'}
                >
                  {showPin ? (
                    <EyeOff className="h-4 w-4" />
                  ) : (
                    <Eye className="h-4 w-4" />
                  )}
                </button>
              </div>
            </div>

            {error && (
              <div className="rounded-xl border border-[var(--pos-error)]/30 bg-[var(--pos-error-container)] px-3.5 py-2.5 text-xs font-semibold text-[var(--pos-error)]">
                {error}
              </div>
            )}

            <button
              type="submit"
              className="w-full rounded-xl bg-[var(--pos-primary)] py-3 text-sm font-bold text-[var(--pos-on-primary)] shadow-sm transition hover:opacity-95"
            >
              Masuk Sekarang
            </button>
          </form>

          {showDefaultHint && (
            <div className="mt-4 rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3 text-[11px] text-[var(--pos-on-surface-variant)]">
              <span className="font-bold text-[var(--pos-on-surface)]">
                PIN Bawaan:
              </span>{' '}
              <span className="font-mono-num font-bold">1234</span> untuk akun{' '}
              <span className="font-mono-num">admin</span>,{' '}
              <span className="font-mono-num">kasir</span>, atau{' '}
              <span className="font-mono-num">so</span> (dapat diubah di Pengaturan Admin).
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
