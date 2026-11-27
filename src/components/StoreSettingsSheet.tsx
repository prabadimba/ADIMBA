import React, { useState } from 'react';
import {
  Check,
  Monitor,
  Moon,
  Palette,
  Plus,
  Sun,
  Trash2,
  UserPlus,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  AppThemeMode,
  APP_THEME_META,
  CategoryColor,
  PRODUCT_TAG_PALETTE,
  StoreProfile,
} from '../types/pos';
import { ConfirmDialog, Modal } from './Modal';

interface StoreSettingsSheetProps {
  open: boolean;
  onClose: () => void;
}

export const StoreSettingsSheet: React.FC<StoreSettingsSheetProps> = ({
  open,
  onClose,
}) => {
  if (!open) return null;
  return <StoreSettingsContent onClose={onClose} />;
};

const StoreSettingsContent: React.FC<{ onClose: () => void }> = ({
  onClose,
}) => {
  const {
    storeProfile,
    activeRole,
    managedCategories,
    cashierUsers,
    saveStoreProfile,
    updateThemeMode,
    saveCategory,
    deleteCategory,
    addCashierUser,
    deleteCashierUser,
  } = usePos();

  const isKasir = activeRole === 'KASIR';
  const isAdmin = activeRole === 'ADMIN';

  const [draft, setDraft] = useState<StoreProfile>(storeProfile);
  const [newCatName, setNewCatName] = useState('');
  const [newCatColor, setNewCatColor] = useState(0);
  const [editingCat, setEditingCat] = useState<CategoryColor | null>(null);
  const [editCatName, setEditCatName] = useState('');
  const [editCatColor, setEditCatColor] = useState(0);
  const [deleteCatTarget, setDeleteCatTarget] = useState<string | null>(null);

  const [newCashierName, setNewCashierName] = useState('');
  const [newCashierUser, setNewCashierUser] = useState('');
  const [newCashierPin, setNewCashierPin] = useState('');

  const handleSave = () => {
    if (isKasir) {
      updateThemeMode(draft.themeMode);
      onClose();
      return;
    }
    saveStoreProfile(draft);
    onClose();
  };

  const handleCreateCategory = () => {
    if (!newCatName.trim()) return;
    saveCategory(null, newCatName, newCatColor);
    setNewCatName('');
    setNewCatColor((newCatColor + 1) % PRODUCT_TAG_PALETTE.length);
  };

  const handleSaveEditedCategory = () => {
    if (!editingCat || !editCatName.trim()) return;
    saveCategory(editingCat.categoryName, editCatName, editCatColor);
    setEditingCat(null);
  };

  const handleAddCashier = () => {
    if (!newCashierName.trim() || !newCashierUser.trim()) return;
    addCashierUser(newCashierName, newCashierUser, newCashierPin);
    setNewCashierName('');
    setNewCashierUser('');
    setNewCashierPin('');
  };

  const themeOptions: { mode: AppThemeMode; icon: React.ReactNode }[] = [
    { mode: 'SYSTEM', icon: <Monitor className="h-4 w-4" /> },
    { mode: 'LIGHT', icon: <Sun className="h-4 w-4" /> },
    { mode: 'DARK', icon: <Moon className="h-4 w-4" /> },
  ];

  return (
    <>
      <Modal
        open={true}
        onClose={onClose}
        title={isKasir ? 'Tampilan Aplikasi' : 'Pengaturan Toko, Akun & Kategori'}
        subtitle={
          isKasir
            ? 'Kasir hanya dapat menyesuaikan mode terang / gelap aplikasi'
            : 'Semua data tersimpan lokal 100% di browser perangkat ini'
        }
        maxWidthClass="max-w-2xl"
        footer={
          <div className="flex justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-sm font-semibold text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container)]"
            >
              Batal
            </button>
            <button
              type="button"
              onClick={handleSave}
              className="rounded-xl bg-[var(--pos-primary)] px-5 py-2 text-sm font-semibold text-[var(--pos-on-primary)] transition hover:opacity-90"
            >
              Simpan Pengaturan
            </button>
          </div>
        }
      >
        <div className="space-y-6">
          {/* Theme Mode Selector */}
          <section className="space-y-2.5">
            <h3 className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
              Tampilan Aplikasi
            </h3>
            <div className="grid grid-cols-3 gap-2.5">
              {themeOptions.map(({ mode, icon }) => {
                const selected = draft.themeMode === mode;
                return (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => {
                      setDraft((d) => ({ ...d, themeMode: mode }));
                      updateThemeMode(mode);
                    }}
                    className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-xs font-bold transition ${
                      selected
                        ? 'border-[var(--pos-primary)] bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
                        : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)] hover:border-[var(--pos-outline)]'
                    }`}
                  >
                    {icon}
                    <span>{APP_THEME_META[mode].label}</span>
                  </button>
                );
              })}
            </div>
          </section>

          {!isKasir && (
            <>
              {/* Store Profile */}
              <section className="space-y-3 border-t border-[var(--pos-outline-variant)] pt-5">
                <h3 className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
                  Identitas Toko & Nota
                </h3>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                      Nama Toko
                    </label>
                    <input
                      type="text"
                      value={draft.storeName}
                      onChange={(e) =>
                        setDraft((d) => ({ ...d, storeName: e.target.value }))
                      }
                      className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                      Telepon Toko
                    </label>
                    <input
                      type="text"
                      value={draft.storePhone}
                      onChange={(e) =>
                        setDraft((d) => ({ ...d, storePhone: e.target.value }))
                      }
                      className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                    />
                  </div>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                    Alamat Toko
                  </label>
                  <input
                    type="text"
                    value={draft.storeAddress}
                    onChange={(e) =>
                      setDraft((d) => ({ ...d, storeAddress: e.target.value }))
                    }
                    className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                  />
                </div>
                <div className="grid gap-3 sm:grid-cols-3">
                  <div className="sm:col-span-2">
                    <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                      Pesan Footer Struk
                    </label>
                    <input
                      type="text"
                      value={draft.receiptFooter}
                      onChange={(e) =>
                        setDraft((d) => ({ ...d, receiptFooter: e.target.value }))
                      }
                      className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                      Prefix Nota (Max 5)
                    </label>
                    <input
                      type="text"
                      maxLength={5}
                      value={draft.receiptPrefix}
                      onChange={(e) =>
                        setDraft((d) => ({
                          ...d,
                          receiptPrefix: e.target.value.toUpperCase().slice(0, 5),
                        }))
                      }
                      className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm font-bold uppercase text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                    />
                  </div>
                </div>
              </section>

              {/* Category & Color Management (Admin only) */}
              {isAdmin && (
                <section className="space-y-3 border-t border-[var(--pos-outline-variant)] pt-5">
                  <div className="flex items-center gap-2">
                    <Palette className="h-4 w-4 text-[var(--pos-primary)]" />
                    <h3 className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
                      Kategori Produk & Warna Tag Unik
                    </h3>
                  </div>

                  <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
                    <div className="flex flex-wrap items-center gap-2">
                      <input
                        type="text"
                        placeholder="Nama kategori baru…"
                        value={newCatName}
                        onChange={(e) => setNewCatName(e.target.value)}
                        className="min-w-[160px] flex-1 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
                      />
                      <button
                        type="button"
                        onClick={handleCreateCategory}
                        disabled={!newCatName.trim()}
                        className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-primary)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-primary)] disabled:opacity-40"
                      >
                        <Plus className="h-3.5 w-3.5" />
                        Tambah
                      </button>
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      {PRODUCT_TAG_PALETTE.map((hex, idx) => (
                        <button
                          key={hex}
                          type="button"
                          onClick={() => setNewCatColor(idx)}
                          className={`flex h-6 w-6 items-center justify-center rounded-full border-2 transition ${
                            newCatColor === idx
                              ? 'scale-110 border-[var(--pos-on-surface)]'
                              : 'border-transparent opacity-80 hover:opacity-100'
                          }`}
                          style={{ backgroundColor: hex }}
                          aria-label={`Warna ${idx + 1}`}
                        >
                          {newCatColor === idx && (
                            <Check className="h-3.5 w-3.5 text-white" />
                          )}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="space-y-2">
                    {managedCategories.map((cat) => {
                      const hex =
                        PRODUCT_TAG_PALETTE[
                          cat.colorIndex % PRODUCT_TAG_PALETTE.length
                        ];
                      const isEditingThis =
                        editingCat?.categoryName === cat.categoryName;
                      const isProtected =
                        cat.categoryName.toLowerCase() === 'lainnya';

                      return (
                        <div
                          key={cat.categoryName}
                          className="rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-2.5"
                        >
                          {isEditingThis ? (
                            <div className="space-y-2">
                              <div className="flex items-center gap-2">
                                <input
                                  type="text"
                                  value={editCatName}
                                  disabled={isProtected}
                                  onChange={(e) => setEditCatName(e.target.value)}
                                  className="flex-1 rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-2.5 py-1 text-sm disabled:opacity-60"
                                />
                                <button
                                  type="button"
                                  onClick={handleSaveEditedCategory}
                                  className="rounded-lg bg-[var(--pos-primary)] px-3 py-1 text-xs font-bold text-[var(--pos-on-primary)]"
                                >
                                  Simpan
                                </button>
                                <button
                                  type="button"
                                  onClick={() => setEditingCat(null)}
                                  className="rounded-lg px-2 py-1 text-xs font-semibold text-[var(--pos-on-surface-variant)]"
                                >
                                  Batal
                                </button>
                              </div>
                              <div className="flex flex-wrap gap-1.5">
                                {PRODUCT_TAG_PALETTE.map((pHex, idx) => (
                                  <button
                                    key={pHex}
                                    type="button"
                                    onClick={() => setEditCatColor(idx)}
                                    className={`flex h-5 w-5 items-center justify-center rounded-full border-2 ${
                                      editCatColor === idx
                                        ? 'border-[var(--pos-on-surface)]'
                                        : 'border-transparent'
                                    }`}
                                    style={{ backgroundColor: pHex }}
                                  >
                                    {editCatColor === idx && (
                                      <Check className="h-3 w-3 text-white" />
                                    )}
                                  </button>
                                ))}
                              </div>
                            </div>
                          ) : (
                            <div className="flex items-center justify-between gap-2">
                              <div className="flex items-center gap-2.5">
                                <span
                                  className="h-4 w-4 rounded-full"
                                  style={{ backgroundColor: hex }}
                                />
                                <span className="text-sm font-semibold text-[var(--pos-on-surface)]">
                                  {cat.categoryName}
                                </span>
                              </div>
                              <div className="flex items-center gap-1">
                                <button
                                  type="button"
                                  onClick={() => {
                                    setEditingCat(cat);
                                    setEditCatName(cat.categoryName);
                                    setEditCatColor(cat.colorIndex);
                                  }}
                                  className="rounded-lg px-2.5 py-1 text-xs font-semibold text-[var(--pos-primary)] hover:bg-[var(--pos-primary-container)]/50"
                                >
                                  Ubah
                                </button>
                                {!isProtected && (
                                  <button
                                    type="button"
                                    onClick={() => setDeleteCatTarget(cat.categoryName)}
                                    className="rounded-lg p-1 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                                    title="Hapus kategori"
                                  >
                                    <Trash2 className="h-3.5 w-3.5" />
                                  </button>
                                )}
                              </div>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </section>
              )}

              {/* Account Credentials & Multi-Cashier (Admin only) */}
              {isAdmin && (
                <section className="space-y-4 border-t border-[var(--pos-outline-variant)] pt-5">
                  <h3 className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
                    Akun & PIN Login
                  </h3>

                  <div className="grid gap-3 sm:grid-cols-2">
                    <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
                      <div className="text-xs font-bold text-[var(--pos-primary)]">
                        Akun Admin
                      </div>
                      <input
                        type="text"
                        placeholder="Username Admin"
                        value={draft.adminUsername}
                        onChange={(e) =>
                          setDraft((d) => ({ ...d, adminUsername: e.target.value }))
                        }
                        className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm"
                      />
                      <input
                        type="password"
                        placeholder="PIN Admin"
                        value={draft.adminPin}
                        onChange={(e) =>
                          setDraft((d) => ({ ...d, adminPin: e.target.value }))
                        }
                        className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm"
                      />
                    </div>

                    <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
                      <div className="text-xs font-bold text-[var(--pos-tertiary)]">
                        Akun SO / Gudang
                      </div>
                      <input
                        type="text"
                        placeholder="Username SO"
                        value={draft.soUsername}
                        onChange={(e) =>
                          setDraft((d) => ({ ...d, soUsername: e.target.value }))
                        }
                        className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm"
                      />
                      <input
                        type="password"
                        placeholder="PIN SO"
                        value={draft.soPin}
                        onChange={(e) =>
                          setDraft((d) => ({ ...d, soPin: e.target.value }))
                        }
                        className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm"
                      />
                    </div>
                  </div>

                  {/* Multi-Cashier Users */}
                  <div className="space-y-2.5 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3.5">
                    <div className="flex items-center gap-2">
                      <UserPlus className="h-4 w-4 text-[var(--pos-secondary)]" />
                      <span className="text-xs font-bold text-[var(--pos-on-surface)]">
                        Daftar User Kasir ({cashierUsers.length})
                      </span>
                    </div>

                    <div className="grid gap-2 sm:grid-cols-3">
                      <input
                        type="text"
                        placeholder="Nama Kasir"
                        value={newCashierName}
                        onChange={(e) => setNewCashierName(e.target.value)}
                        className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="Username"
                        value={newCashierUser}
                        onChange={(e) => setNewCashierUser(e.target.value)}
                        className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm"
                      />
                      <div className="flex gap-1.5">
                        <input
                          type="password"
                          placeholder="PIN"
                          value={newCashierPin}
                          onChange={(e) => setNewCashierPin(e.target.value)}
                          className="min-w-0 flex-1 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm"
                        />
                        <button
                          type="button"
                          onClick={handleAddCashier}
                          disabled={!newCashierName.trim() || !newCashierUser.trim()}
                          className="rounded-xl bg-[var(--pos-primary)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-primary)] disabled:opacity-40"
                        >
                          +
                        </button>
                      </div>
                    </div>

                    <div className="space-y-1.5">
                      {cashierUsers.map((u) => (
                        <div
                          key={u.id}
                          className="flex items-center justify-between rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] px-3 py-2"
                        >
                          <div>
                            <div className="text-xs font-bold text-[var(--pos-on-surface)]">
                              {u.name}
                            </div>
                            <div className="font-mono-num text-[11px] text-[var(--pos-on-surface-variant)]">
                              @{u.username} • PIN: {'•'.repeat(Math.max(4, u.pin.length))}
                            </div>
                          </div>
                          {cashierUsers.length > 1 && (
                            <button
                              type="button"
                              onClick={() => deleteCashierUser(u)}
                              className="rounded-lg p-1.5 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                              title="Hapus user kasir"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                            </button>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                </section>
              )}
            </>
          )}
        </div>
      </Modal>

      <ConfirmDialog
        open={deleteCatTarget !== null}
        onClose={() => setDeleteCatTarget(null)}
        onConfirm={() => {
          if (deleteCatTarget) deleteCategory(deleteCatTarget);
        }}
        title="Hapus Kategori?"
        message={`Kategori "${deleteCatTarget ?? ''}" akan dihapus. Semua produk dalam kategori ini akan dipindahkan ke "Lainnya".`}
        confirmLabel="Hapus Kategori"
        destructive
      />
    </>
  );
};
