import React, { useState } from 'react';
import {
  BarChart3,
  Calculator,
  Package,
  ReceiptText,
  Truck,
  Users,
  WalletCards,
  X,
} from 'lucide-react';
import { PosProvider, usePos } from './store/PosContext';
import { AdimbaDestination } from './types/pos';
import { AdimbaTopBar } from './components/AdimbaTopBar';
import { AdminInboxSheet } from './components/AdminInboxSheet';
import { EditTransactionSheet } from './components/EditTransactionSheet';
import { ReceiptDialog } from './components/ReceiptDialog';
import { RoleSwitcherDialog } from './components/RoleSwitcherDialog';
import { StoreSettingsSheet } from './components/StoreSettingsSheet';
import { KasirScreen } from './screens/KasirScreen';
import { LaporanScreen } from './screens/LaporanScreen';
import { LoginScreen } from './screens/LoginScreen';
import { PelangganScreen } from './screens/PelangganScreen';
import { PembelianScreen } from './screens/PembelianScreen';
import { PengeluaranScreen } from './screens/PengeluaranScreen';
import { ProdukScreen } from './screens/ProdukScreen';
import { RiwayatScreen } from './screens/RiwayatScreen';

const DESTINATION_META: Record<
  AdimbaDestination,
  { label: string; icon: React.ComponentType<{ className?: string }> }
> = {
  PELANGGAN: { label: 'Pelanggan', icon: Users },
  PRODUK: { label: 'Produk', icon: Package },
  RIWAYAT: { label: 'Riwayat', icon: ReceiptText },
  KASIR: { label: 'Kasir', icon: Calculator },
  PENGELUARAN: { label: 'Pengeluaran', icon: WalletCards },
  PEMBELIAN: { label: 'Pembelian', icon: Truck },
  LAPORAN: { label: 'Laporan', icon: BarChart3 },
};

const AdimbaShell: React.FC = () => {
  const {
    isLoggedIn,
    activeDestination,
    setActiveDestination,
    allowedDestinations,
    editingTransaction,
    setEditingTransaction,
    snackbarMessage,
    clearSnackbar,
  } = usePos();

  const [roleSwitcherOpen, setRoleSwitcherOpen] = useState(false);
  const [inboxOpen, setInboxOpen] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);

  if (!isLoggedIn) {
    return (
      <>
        <LoginScreen />
        {snackbarMessage && (
          <div className="fixed right-4 bottom-4 left-4 z-50 mx-auto flex max-w-md items-center justify-between gap-3 rounded-2xl bg-slate-900 px-4 py-3 text-xs font-semibold text-white shadow-2xl dark:bg-slate-800">
            <span>{snackbarMessage}</span>
            <button
              type="button"
              onClick={clearSnackbar}
              className="rounded p-0.5 text-slate-300 hover:text-white"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        )}
      </>
    );
  }

  const renderScreen = () => {
    switch (activeDestination) {
      case 'KASIR':
        return <KasirScreen />;
      case 'PRODUK':
        return <ProdukScreen />;
      case 'PELANGGAN':
        return <PelangganScreen />;
      case 'RIWAYAT':
        return <RiwayatScreen />;
      case 'PENGELUARAN':
        return <PengeluaranScreen />;
      case 'PEMBELIAN':
        return <PembelianScreen />;
      case 'LAPORAN':
        return <LaporanScreen />;
    }
  };

  return (
    <div className="flex h-screen flex-col overflow-hidden bg-[var(--pos-bg)] text-[var(--pos-on-surface)]">
      <AdimbaTopBar
        onOpenRoleSwitcher={() => setRoleSwitcherOpen(true)}
        onOpenInbox={() => setInboxOpen(true)}
        onOpenSettings={() => setSettingsOpen(true)}
      />

      <div className="flex flex-1 overflow-hidden">
        {/* Desktop Navigation Rail */}
        <nav
          aria-label="Navigasi Utama"
          className="hidden w-20 shrink-0 flex-col items-center gap-1.5 overflow-y-auto border-r border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] px-2 py-3 md:flex lg:w-24"
        >
          {allowedDestinations.map((dest) => {
            const meta = DESTINATION_META[dest];
            const Icon = meta.icon;
            const active = activeDestination === dest;
            const isKasirCenter = dest === 'KASIR';

            return (
              <button
                key={dest}
                type="button"
                onClick={() => setActiveDestination(dest)}
                className={`flex w-full flex-col items-center justify-center gap-1 rounded-2xl px-1.5 py-2.5 text-center transition ${
                  active
                    ? isKasirCenter
                      ? 'bg-[var(--pos-primary)] text-[var(--pos-on-primary)] shadow-sm'
                      : 'bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
                    : 'text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-on-surface)]'
                }`}
              >
                <Icon className="h-5 w-5" />
                <span className="line-clamp-1 text-[10px] font-bold">
                  {meta.label}
                </span>
              </button>
            );
          })}
        </nav>

        {/* Main Workspace */}
        <main className="flex-1 overflow-y-auto">{renderScreen()}</main>
      </div>

      {/* Mobile Bottom Navigation */}
      <nav
        aria-label="Navigasi Mobile"
        className="flex shrink-0 items-center justify-around overflow-x-auto border-t border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] px-1 py-1.5 md:hidden"
      >
        {allowedDestinations.map((dest) => {
          const meta = DESTINATION_META[dest];
          const Icon = meta.icon;
          const active = activeDestination === dest;
          return (
            <button
              key={dest}
              type="button"
              onClick={() => setActiveDestination(dest)}
              className={`flex min-w-[54px] flex-col items-center gap-0.5 rounded-xl px-2 py-1.5 transition ${
                active
                  ? 'bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
                  : 'text-[var(--pos-on-surface-variant)]'
              }`}
            >
              <Icon className="h-4 w-4" />
              <span className="text-[10px] font-bold">{meta.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Modals & Sheets */}
      <ReceiptDialog />

      <EditTransactionSheet
        open={editingTransaction !== null}
        existingTransaction={editingTransaction}
        onClose={() => setEditingTransaction(null)}
      />

      <RoleSwitcherDialog
        open={roleSwitcherOpen}
        onClose={() => setRoleSwitcherOpen(false)}
      />

      <AdminInboxSheet open={inboxOpen} onClose={() => setInboxOpen(false)} />

      <StoreSettingsSheet
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
      />

      {/* Snackbar */}
      {snackbarMessage && (
        <div className="fixed right-4 bottom-20 left-4 z-50 mx-auto flex max-w-md items-center justify-between gap-3 rounded-2xl bg-slate-900 px-4 py-3 text-xs font-semibold text-white shadow-2xl md:bottom-5 dark:bg-slate-800">
          <span>{snackbarMessage}</span>
          <button
            type="button"
            onClick={clearSnackbar}
            className="rounded p-0.5 text-slate-300 hover:text-white"
            aria-label="Tutup notifikasi"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}
    </div>
  );
};

export function App() {
  return (
    <PosProvider>
      <AdimbaShell />
    </PosProvider>
  );
}

export default App;
