import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import {
  AdimbaDestination,
  AdminNotification,
  AppThemeMode,
  APP_THEME_META,
  CartItem,
  CashierUser,
  CategoryColor,
  CheckoutStep,
  Customer,
  destinationsForRole,
  EditableTxLineInput,
  Expense,
  LoginResult,
  PaymentMethod,
  Product,
  ProductUnit,
  ProductUnitInput,
  ProductWithUnits,
  PurchaseLineInput,
  PurchaseWithItems,
  ReportPeriod,
  SalesAnalytics,
  StoreProfile,
  TransactionWithItems,
  UserRole,
  USER_ROLE_META,
} from '../types/pos';
import { computeSalesAnalytics } from '../utils/analytics';
import { formatRupiah } from '../utils/currency';
import { calculateEffectiveDiscount } from '../utils/discount';
import { exportProductsToXlsx, importProductsFromXlsxFile } from '../utils/excel';
import {
  AdimbaDbState,
  dbAddPastNotification,
  dbCommitQuickStockChanges,
  dbCompleteCheckout,
  dbCreatePurchase,
  dbDeleteCategory,
  dbDeletePurchase,
  dbDeleteTransaction,
  dbImportProductsFromExcel,
  dbSaveCategory,
  dbSaveProductWithUnits,
  dbSaveStoreProfile,
  dbSeedStarterCatalog,
  dbSeedStarterCustomers,
  dbUpdateTransactionWithItems,
  dbVoidTransaction,
  deriveActiveProductsWithUnits,
  derivePurchasesWithItems,
  deriveTransactionsWithItems,
  loadDbState,
  saveDbState,
} from './posDatabase';

const SESSION_AUTH_KEY = 'adimba_session_auth_v1';

interface PendingAccountSwitch {
  role: UserRole;
  targetUsername: string | null;
}

interface PosContextValue {
  // Auth & Session
  isLoggedIn: boolean;
  activeRole: UserRole;
  activeDestination: AdimbaDestination;
  setActiveDestination: (dest: AdimbaDestination) => void;
  allowedDestinations: AdimbaDestination[];
  pendingSwitchAccount: PendingAccountSwitch | null;
  loginWithCredentials: (username: string, pin: string) => LoginResult;
  requestSwitchAccount: (role: UserRole, targetUsername?: string | null) => void;
  clearPendingSwitchAccount: () => void;
  logout: () => void;

  // Core Data
  storeProfile: StoreProfile;
  productsWithUnits: ProductWithUnits[];
  categoryColorsMap: Record<string, number>;
  managedCategories: CategoryColor[];
  cashierUsers: CashierUser[];
  transactionsWithItems: TransactionWithItems[];
  customers: Customer[];
  expenses: Expense[];
  purchasesWithItems: PurchaseWithItems[];
  adminNotifications: AdminNotification[];
  unreadNotificationCount: number;

  // Kasir Screen State
  kasirSearchQuery: string;
  setKasirSearchQuery: (q: string) => void;
  kasirCategoryFilter: string;
  setKasirCategoryFilter: (cat: string) => void;
  kasirAlphabetFilter: string;
  setKasirAlphabetFilter: (letter: string) => void;
  cartItems: CartItem[];
  checkoutStep: CheckoutStep;
  setCheckoutStep: (step: CheckoutStep) => void;
  discountText: string;
  setDiscountText: (val: string) => void;
  isTanpaPersenanDiscount: boolean;
  setTanpaPersenanDiscount: (enabled: boolean) => void;
  paymentMethod: PaymentMethod;
  setPaymentMethod: (method: PaymentMethod) => void;
  cashReceivedText: string;
  setCashReceivedText: (val: string) => void;
  selectedCustomerId: number | null;
  customerNameText: string;
  setCustomerNameText: (name: string) => void;
  selectCustomerForCheckout: (customer: Customer | null) => void;
  transactionNotes: string;
  setTransactionNotes: (notes: string) => void;
  cartSubtotal: number;
  cartDiscount: number;
  cartTotal: number;
  cartTotalQty: number;
  addToCart: (productWithUnits: ProductWithUnits, unit: ProductUnit) => void;
  incrementCartItem: (productId: number, unitName: string) => void;
  decrementCartItem: (productId: number, unitName: string) => void;
  removeCartItem: (productId: number, unitName: string) => void;
  clearCart: () => void;
  submitCheckout: () => TransactionWithItems | null;
  copyTransactionToCart: (txWithItems: TransactionWithItems) => boolean;

  // Modals / Receipts / Edit TX
  latestReceipt: TransactionWithItems | null;
  setLatestReceipt: (tx: TransactionWithItems | null) => void;
  editingTransaction: TransactionWithItems | null;
  setEditingTransaction: (tx: TransactionWithItems | null) => void;
  openKasbonTransactionForEdit: (txWithItems: TransactionWithItems) => void;

  // Produk Screen State
  produkSearchQuery: string;
  setProdukSearchQuery: (q: string) => void;
  produkCategoryFilter: string;
  setProdukCategoryFilter: (cat: string) => void;
  pendingStockDeltas: Record<number, number>;
  stageQuickStockDelta: (productId: number, delta: number) => void;
  discardPendingStockChanges: () => void;
  commitPendingStockChanges: () => void;
  saveProduct: (params: {
    existingId: number | null;
    name: string;
    sku: string;
    category: string;
    purchasePrice?: number;
    stock: number;
    minStock: number;
    imagePath: string;
    colorTagIndex: number;
    units: ProductUnitInput[];
    stockScale: number;
  }) => boolean;
  archiveProduct: (productId: number, name: string) => void;
  seedStarterCatalog: () => void;
  exportCatalogExcel: () => void;
  importCatalogExcel: (file: File) => Promise<void>;

  // Categories
  saveCategory: (oldName: string | null, newName: string, colorIndex: number) => void;
  deleteCategory: (categoryName: string) => void;

  // Customers & Kasbon
  saveCustomer: (params: {
    existingId: number | null;
    name: string;
    phone: string;
    address: string;
    kasbonBalance: number;
    notes: string;
  }) => void;
  deleteCustomer: (customerId: number, name: string) => void;
  payCustomerKasbon: (customerId: number, paidAmount: number) => void;
  seedStarterCustomers: () => void;

  // Transactions (Riwayat)
  voidTransaction: (transactionId: number) => void;
  deleteTransaction: (transactionId: number) => void;
  updateTransaction: (params: {
    transactionId: number;
    lines: EditableTxLineInput[];
    discountAmount: number;
    paymentMethod: PaymentMethod;
    amountReceived: number;
    customerId: number | null;
    customerName: string;
    notes: string;
    newCreatedAt?: number;
  }) => void;
  addPastTransaction: (params: {
    lines: EditableTxLineInput[];
    discountAmount: number;
    paymentMethod: PaymentMethod;
    amountReceived: number;
    customerId: number | null;
    customerName: string;
    notes: string;
    createdAt: number;
  }) => void;

  // Expenses & Purchases
  saveExpense: (params: {
    existingId: number | null;
    title: string;
    category: string;
    amount: number;
    notes: string;
    createdAt: number;
  }) => void;
  deleteExpense: (expenseId: number) => void;
  createPurchase: (params: {
    supplierName: string;
    createdAt: number;
    notes: string;
    lines: PurchaseLineInput[];
    invoiceImagePath: string;
  }) => void;
  deletePurchase: (purchaseId: number) => void;

  // Laporan
  selectedReportPeriod: ReportPeriod;
  setSelectedReportPeriod: (period: ReportPeriod) => void;
  salesAnalytics: SalesAnalytics;

  // Settings, Cashiers & Notifications
  saveStoreProfile: (profile: StoreProfile) => void;
  updateThemeMode: (mode: AppThemeMode) => void;
  cycleThemeMode: () => void;
  addCashierUser: (name: string, username: string, pin: string) => void;
  deleteCashierUser: (user: CashierUser) => void;
  markNotificationRead: (id: number) => void;
  markAllNotificationsRead: () => void;
  deleteNotification: (id: number) => void;
  clearAllNotifications: () => void;

  // Toast / Snackbar
  snackbarMessage: string | null;
  showSnackbar: (msg: string) => void;
  clearSnackbar: () => void;
}

const PosContext = createContext<PosContextValue | null>(null);

export const PosProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [db, setDb] = useState<AdimbaDbState>(() => loadDbState());
  const [isLoggedIn, setIsLoggedIn] = useState<boolean>(() => {
    try {
      return sessionStorage.getItem(SESSION_AUTH_KEY) === 'true';
    } catch {
      return false;
    }
  });
  const [activeDestination, setActiveDestination] = useState<AdimbaDestination>(() => {
    const initialRole = loadDbState().storeProfile.activeRole;
    return initialRole === 'SO' ? 'PRODUK' : 'KASIR';
  });
  const [pendingSwitchAccount, setPendingSwitchAccount] =
    useState<PendingAccountSwitch | null>(null);

  // Kasir screen state
  const [kasirSearchQuery, setKasirSearchQuery] = useState('');
  const [kasirCategoryFilter, setKasirCategoryFilter] = useState('Semua');
  const [kasirAlphabetFilter, setKasirAlphabetFilter] = useState('ALL');
  const [cartItems, setCartItems] = useState<CartItem[]>([]);
  const [checkoutStep, setCheckoutStep] = useState<CheckoutStep>('CART');
  const [discountText, setDiscountText] = useState('');
  const [isTanpaPersenanDiscount, setIsTanpaPersenanDiscount] = useState(false);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('TUNAI');
  const [cashReceivedText, setCashReceivedText] = useState('');
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | null>(null);
  const [customerNameText, setCustomerNameText] = useState('');
  const [transactionNotes, setTransactionNotes] = useState('');

  // Produk screen state
  const [produkSearchQuery, setProdukSearchQuery] = useState('');
  const [produkCategoryFilter, setProdukCategoryFilter] = useState('Semua');
  const [pendingStockDeltas, setPendingStockDeltas] = useState<Record<number, number>>({});

  // Shared dialog/sheet states
  const [latestReceipt, setLatestReceipt] = useState<TransactionWithItems | null>(null);
  const [editingTransaction, setEditingTransaction] =
    useState<TransactionWithItems | null>(null);
  const [selectedReportPeriod, setSelectedReportPeriod] =
    useState<ReportPeriod>('TODAY');
  const [snackbarMessage, setSnackbarMessage] = useState<string | null>(null);

  const updateDb = useCallback((updater: (prev: AdimbaDbState) => AdimbaDbState) => {
    setDb((prev) => {
      const next = updater(prev);
      saveDbState(next);
      return next;
    });
  }, []);

  const showSnackbar = useCallback((msg: string) => {
    setSnackbarMessage(msg);
  }, []);

  const clearSnackbar = useCallback(() => {
    setSnackbarMessage(null);
  }, []);

  useEffect(() => {
    if (!snackbarMessage) return;
    const timer = window.setTimeout(() => {
      setSnackbarMessage(null);
    }, 3500);
    return () => window.clearTimeout(timer);
  }, [snackbarMessage]);

  // Apply light/dark theme to <html>
  useEffect(() => {
    const mode = db.storeProfile.themeMode;
    const root = document.documentElement;
    const media = window.matchMedia('(prefers-color-scheme: dark)');

    const applyTheme = () => {
      const shouldDark = mode === 'DARK' || (mode === 'SYSTEM' && media.matches);
      root.classList.toggle('dark', shouldDark);
    };

    applyTheme();
    if (mode === 'SYSTEM') {
      media.addEventListener('change', applyTheme);
      return () => media.removeEventListener('change', applyTheme);
    }
    return undefined;
  }, [db.storeProfile.themeMode]);

  const activeRole = db.storeProfile.activeRole;
  const allowedDestinations = useMemo(
    () => destinationsForRole(activeRole),
    [activeRole]
  );

  const effectiveDestination: AdimbaDestination = allowedDestinations.includes(
    activeDestination
  )
    ? activeDestination
    : activeRole === 'SO'
      ? 'PRODUK'
      : 'KASIR';

  // Derived data
  const productsWithUnits = useMemo(() => deriveActiveProductsWithUnits(db), [db]);
  const transactionsWithItems = useMemo(() => deriveTransactionsWithItems(db), [db]);
  const purchasesWithItems = useMemo(() => derivePurchasesWithItems(db), [db]);
  const categoryColorsMap = useMemo(() => {
    const map: Record<string, number> = {};
    for (const c of db.categoryColors) {
      map[c.categoryName.toLowerCase()] = c.colorIndex;
    }
    return map;
  }, [db.categoryColors]);
  const managedCategories = useMemo(
    () =>
      [...db.categoryColors].sort((a, b) =>
        a.categoryName.localeCompare(b.categoryName, 'id-ID')
      ),
    [db.categoryColors]
  );
  const customers = useMemo(
    () => [...db.customers].sort((a, b) => a.name.localeCompare(b.name, 'id-ID')),
    [db.customers]
  );
  const expenses = useMemo(
    () => [...db.expenses].sort((a, b) => b.createdAt - a.createdAt),
    [db.expenses]
  );
  const cashierUsers = useMemo(
    () => [...db.cashierUsers].sort((a, b) => a.name.localeCompare(b.name, 'id-ID')),
    [db.cashierUsers]
  );
  const adminNotifications = useMemo(
    () => [...db.adminNotifications].sort((a, b) => b.createdAt - a.createdAt),
    [db.adminNotifications]
  );
  const unreadNotificationCount = useMemo(
    () => db.adminNotifications.filter((n) => !n.isRead).length,
    [db.adminNotifications]
  );

  const salesAnalytics = useMemo(
    () =>
      computeSalesAnalytics({
        allTransactions: transactionsWithItems,
        allExpenses: expenses,
        allPurchases: purchasesWithItems,
        allProducts: productsWithUnits,
        period: selectedReportPeriod,
      }),
    [transactionsWithItems, expenses, purchasesWithItems, productsWithUnits, selectedReportPeriod]
  );

  // Cart totals
  const cartSubtotal = useMemo(
    () =>
      cartItems.reduce(
        (sum, item) => sum + item.selectedUnit.price * item.quantity,
        0
      ),
    [cartItems]
  );
  const manualDiscountNumeric = useMemo(() => {
    const digits = discountText.replace(/\D/g, '');
    return digits ? parseInt(digits, 10) : 0;
  }, [discountText]);
  const cartDiscount = useMemo(
    () =>
      calculateEffectiveDiscount(
        cartSubtotal,
        manualDiscountNumeric,
        isTanpaPersenanDiscount
      ),
    [cartSubtotal, manualDiscountNumeric, isTanpaPersenanDiscount]
  );
  const cartTotal = Math.max(0, cartSubtotal - cartDiscount);
  const cartTotalQty = useMemo(
    () => cartItems.reduce((sum, item) => sum + item.quantity, 0),
    [cartItems]
  );

  // Auth actions
  const loginWithCredentials = useCallback(
    (username: string, pin: string): LoginResult => {
      const cleanUser = username.trim().toLowerCase();
      const cleanPin = pin.trim();
      const profile = db.storeProfile;

      if (!cleanUser) {
        return { ok: false, message: 'Masukkan username Anda' };
      }

      let matchedRole: UserRole | null = null;
      let matchedName = '';

      if (cleanUser === profile.adminUsername.trim().toLowerCase()) {
        if (cleanPin !== profile.adminPin) {
          return { ok: false, message: 'PIN Admin salah' };
        }
        matchedRole = 'ADMIN';
        matchedName = 'Admin';
      } else if (cleanUser === profile.soUsername.trim().toLowerCase()) {
        if (cleanPin !== profile.soPin) {
          return { ok: false, message: 'PIN SO / Gudang salah' };
        }
        matchedRole = 'SO';
        matchedName = 'SO / Gudang';
      } else {
        const matchedCashier = db.cashierUsers.find(
          (c) => c.username.trim().toLowerCase() === cleanUser
        );
        if (matchedCashier) {
          if (cleanPin !== matchedCashier.pin) {
            return { ok: false, message: `PIN untuk Kasir "${matchedCashier.name}" salah` };
          }
          matchedRole = 'KASIR';
          matchedName = matchedCashier.name;
        } else if (cleanUser === profile.kasirUsername.trim().toLowerCase()) {
          if (cleanPin !== profile.kasirPin) {
            return { ok: false, message: 'PIN Kasir salah' };
          }
          matchedRole = 'KASIR';
          matchedName = 'Kasir';
        }
      }

      if (!matchedRole) {
        return { ok: false, message: `Username "${username.trim()}" tidak ditemukan` };
      }

      updateDb((prev) => ({
        ...prev,
        storeProfile: {
          ...prev.storeProfile,
          activeRole: matchedRole,
          activeUserName: matchedName,
        },
      }));

      try {
        sessionStorage.setItem(SESSION_AUTH_KEY, 'true');
      } catch {
        // Ignore sessionStorage restriction
      }
      setIsLoggedIn(true);
      setPendingSwitchAccount(null);
      setActiveDestination(matchedRole === 'SO' ? 'PRODUK' : 'KASIR');
      showSnackbar(`Masuk sebagai ${matchedName} (${USER_ROLE_META[matchedRole].label})`);
      return { ok: true, role: matchedRole, userName: matchedName };
    },
    [db.storeProfile, db.cashierUsers, updateDb, showSnackbar]
  );

  const requestSwitchAccount = useCallback(
    (role: UserRole, targetUsername: string | null = null) => {
      const profile = db.storeProfile;
      const defaultUser =
        targetUsername ??
        (role === 'ADMIN'
          ? profile.adminUsername
          : role === 'SO'
            ? profile.soUsername
            : db.cashierUsers[0]?.username ?? profile.kasirUsername);
      setPendingSwitchAccount({ role, targetUsername: defaultUser });
      try {
        sessionStorage.removeItem(SESSION_AUTH_KEY);
      } catch {
        // ignore
      }
      setIsLoggedIn(false);
    },
    [db.storeProfile, db.cashierUsers]
  );

  const clearPendingSwitchAccount = useCallback(() => {
    setPendingSwitchAccount(null);
  }, []);

  const logout = useCallback(() => {
    setPendingSwitchAccount(null);
    try {
      sessionStorage.removeItem(SESSION_AUTH_KEY);
    } catch {
      // ignore
    }
    setIsLoggedIn(false);
    showSnackbar('Anda telah keluar. Silakan login kembali.');
  }, [showSnackbar]);

  // Cart & Checkout actions
  const addToCart = useCallback(
    (productWithUnits: ProductWithUnits, unit: ProductUnit) => {
      const prod = productWithUnits.product;
      const factor = Math.max(1, unit.conversionFactor);

      setCartItems((prev) => {
        const currentReserved = prev
          .filter((i) => i.product.id === prod.id)
          .reduce(
            (sum, i) => sum + i.quantity * Math.max(1, i.selectedUnit.conversionFactor),
            0
          );

        if (currentReserved + factor > prod.stock) {
          showSnackbar(
            `Stok ${prod.name} tidak mencukupi untuk 1 ${unit.unitName}`
          );
          return prev;
        }

        const existingIdx = prev.findIndex(
          (i) => i.product.id === prod.id && i.selectedUnit.unitName === unit.unitName
        );
        if (existingIdx >= 0) {
          return prev.map((item, idx) =>
            idx === existingIdx ? { ...item, quantity: item.quantity + 1 } : item
          );
        }
        return [
          ...prev,
          {
            product: prod,
            selectedUnit: unit,
            quantity: 1,
            availableUnits: productWithUnits.units,
            stockScale: prod.stockScale,
          },
        ];
      });
    },
    [showSnackbar]
  );

  const incrementCartItem = useCallback(
    (productId: number, unitName: string) => {
      setCartItems((prev) => {
        const target = prev.find(
          (i) => i.product.id === productId && i.selectedUnit.unitName === unitName
        );
        if (!target) return prev;
        const currentReserved = prev
          .filter((i) => i.product.id === productId)
          .reduce(
            (sum, i) => sum + i.quantity * Math.max(1, i.selectedUnit.conversionFactor),
            0
          );
        const factor = Math.max(1, target.selectedUnit.conversionFactor);
        if (currentReserved + factor > target.product.stock) {
          showSnackbar(`Stok ${target.product.name} tidak mencukupi`);
          return prev;
        }
        return prev.map((item) =>
          item.product.id === productId && item.selectedUnit.unitName === unitName
            ? { ...item, quantity: item.quantity + 1 }
            : item
        );
      });
    },
    [showSnackbar]
  );

  const decrementCartItem = useCallback((productId: number, unitName: string) => {
    setCartItems((prev) =>
      prev
        .map((item) =>
          item.product.id === productId && item.selectedUnit.unitName === unitName
            ? { ...item, quantity: item.quantity - 1 }
            : item
        )
        .filter((item) => item.quantity > 0)
    );
  }, []);

  const removeCartItem = useCallback((productId: number, unitName: string) => {
    setCartItems((prev) =>
      prev.filter(
        (item) =>
          !(item.product.id === productId && item.selectedUnit.unitName === unitName)
      )
    );
  }, []);

  const clearCart = useCallback(() => {
    setCartItems([]);
    setCheckoutStep('CART');
    setDiscountText('');
    setIsTanpaPersenanDiscount(false);
    setCashReceivedText('');
    setSelectedCustomerId(null);
    setCustomerNameText('');
    setTransactionNotes('');
    setPaymentMethod('TUNAI');
  }, []);

  const selectCustomerForCheckout = useCallback((customer: Customer | null) => {
    if (customer) {
      setSelectedCustomerId(customer.id);
      setCustomerNameText(customer.name);
    } else {
      setSelectedCustomerId(null);
      setCustomerNameText('');
    }
  }, []);

  const setTanpaPersenanDiscount = useCallback((enabled: boolean) => {
    setIsTanpaPersenanDiscount(enabled);
    if (enabled) {
      setDiscountText('');
    }
  }, []);

  const submitCheckout = useCallback((): TransactionWithItems | null => {
    if (cartItems.length === 0) {
      showSnackbar('Keranjang belanja masih kosong');
      return null;
    }

    if (paymentMethod === 'KASBON' && selectedCustomerId == null) {
      showSnackbar('Untuk metode Kasbon, wajib pilih pelanggan terdaftar terlebih dahulu');
      return null;
    }

    const cashNumeric = cashReceivedText.replace(/\D/g, '')
      ? parseInt(cashReceivedText.replace(/\D/g, ''), 10)
      : cartTotal;

    if (paymentMethod === 'TUNAI' && cashNumeric < cartTotal) {
      showSnackbar('Uang tunai yang diterima kurang dari total tagihan');
      return null;
    }

    // Refresh product snapshots from latest db state
    const lines = cartItems.map((item) => {
      const latestProd = db.products.find((p) => p.id === item.product.id) ?? item.product;
      return {
        product: latestProd,
        unit: item.selectedUnit,
        quantity: item.quantity,
      };
    });

    try {
      const { db: nextDb, result } = dbCompleteCheckout(db, {
        lines,
        discountAmount: cartDiscount,
        paymentMethod,
        amountReceived: cashNumeric,
        customerId: selectedCustomerId,
        customerName: customerNameText,
        notes: transactionNotes,
      });
      saveDbState(nextDb);
      setDb(nextDb);
      setLatestReceipt(result);
      clearCart();
      showSnackbar(
        result.transaction.status === 'UNPAID'
          ? `Kasbon ${result.transaction.receiptNumber} dicatat untuk ${result.transaction.customerName}`
          : `Transaksi ${result.transaction.receiptNumber} berhasil disimpan`
      );
      return result;
    } catch (e) {
      showSnackbar(e instanceof Error ? e.message : 'Gagal menyelesaikan transaksi');
      return null;
    }
  }, [
    cartItems,
    paymentMethod,
    selectedCustomerId,
    cashReceivedText,
    cartTotal,
    db,
    cartDiscount,
    customerNameText,
    transactionNotes,
    clearCart,
    showSnackbar,
  ]);

  const copyTransactionToCart = useCallback(
    (txWithItems: TransactionWithItems): boolean => {
      if (activeRole === 'SO') {
        showSnackbar('Akun SO tidak memiliki akses ke Kasir');
        return false;
      }

      const catalogMap = new Map<number, ProductWithUnits>();
      for (const pw of productsWithUnits) {
        catalogMap.set(pw.product.id, pw);
      }

      const nextCart: CartItem[] = [];
      const reservedByProduct = new Map<number, number>();
      const skippedNames: string[] = [];

      for (const item of txWithItems.items) {
        const pw = catalogMap.get(item.productId);
        if (!pw) {
          skippedNames.push(item.productName);
          continue;
        }
        const matchedUnit =
          pw.units.find(
            (u) => u.unitName.toLowerCase() === item.unitName.toLowerCase()
          ) ?? pw.units[0];
        const factor = Math.max(1, matchedUnit.conversionFactor);
        const alreadyReserved = reservedByProduct.get(pw.product.id) ?? 0;
        const remainingBase = Math.max(0, pw.product.stock - alreadyReserved);
        const maxPossibleQty = Math.trunc(remainingBase / factor);
        const qtyToAdd = Math.min(item.quantity, maxPossibleQty);

        if (qtyToAdd <= 0) {
          skippedNames.push(item.productName);
          continue;
        }

        reservedByProduct.set(pw.product.id, alreadyReserved + qtyToAdd * factor);
        const existingIdx = nextCart.findIndex(
          (c) =>
            c.product.id === pw.product.id &&
            c.selectedUnit.unitName === matchedUnit.unitName
        );
        if (existingIdx >= 0) {
          nextCart[existingIdx] = {
            ...nextCart[existingIdx],
            quantity: nextCart[existingIdx].quantity + qtyToAdd,
          };
        } else {
          nextCart.push({
            product: pw.product,
            selectedUnit: matchedUnit,
            quantity: qtyToAdd,
            availableUnits: pw.units,
            stockScale: pw.product.stockScale,
          });
        }
      }

      if (nextCart.length === 0) {
        showSnackbar('Produk pada transaksi ini tidak tersedia / stok habis');
        return false;
      }

      setCartItems(nextCart);
      setCheckoutStep('CART');
      setActiveDestination('KASIR');

      if (skippedNames.length > 0) {
        showSnackbar(
          `${nextCart.length} barang disalin ke keranjang. Dilewati (stok habis/tidak ada): ${skippedNames.join(', ')}`
        );
      } else {
        showSnackbar(
          `Daftar produk (${nextCart.length} jenis) disalin ke keranjang Kasir`
        );
      }
      return true;
    },
    [activeRole, productsWithUnits, showSnackbar]
  );

  // Produk actions
  const stageQuickStockDelta = useCallback(
    (productId: number, delta: number) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Kasir hanya dapat melihat data produk');
        return;
      }
      const prod = db.products.find((p) => p.id === productId);
      if (!prod) return;
      const scale = Math.max(1, prod.stockScale);
      setPendingStockDeltas((prev) => {
        const currentDelta = prev[productId] ?? 0;
        const nextDelta = currentDelta + delta;
        if (prod.stock + nextDelta * scale < 0) {
          return prev;
        }
        const copy = { ...prev };
        if (nextDelta === 0) {
          delete copy[productId];
        } else {
          copy[productId] = nextDelta;
        }
        return copy;
      });
    },
    [activeRole, db.products, showSnackbar]
  );

  const discardPendingStockChanges = useCallback(() => {
    setPendingStockDeltas({});
  }, []);

  const commitPendingStockChanges = useCallback(() => {
    if (activeRole === 'KASIR') return;
    let updatedCount = 0;
    updateDb((prev) => {
      const res = dbCommitQuickStockChanges(prev, pendingStockDeltas);
      updatedCount = res.updatedCount;
      return res.db;
    });
    setPendingStockDeltas({});
    if (updatedCount > 0) {
      showSnackbar(`Stok ${updatedCount} produk berhasil disimpan`);
    }
  }, [activeRole, pendingStockDeltas, updateDb, showSnackbar]);

  const saveProduct = useCallback(
    (params: {
      existingId: number | null;
      name: string;
      sku: string;
      category: string;
      purchasePrice?: number;
      stock: number;
      minStock: number;
      imagePath: string;
      colorTagIndex: number;
      units: ProductUnitInput[];
      stockScale: number;
    }): boolean => {
      if (activeRole === 'KASIR') {
        showSnackbar('Kasir hanya dapat melihat data produk');
        return false;
      }
      try {
        const nextDb = dbSaveProductWithUnits(db, params).db;
        saveDbState(nextDb);
        setDb(nextDb);
        showSnackbar(
          params.existingId
            ? `Produk "${params.name.trim()}" diperbarui`
            : `Produk "${params.name.trim()}" ditambahkan`
        );
        return true;
      } catch (e) {
        showSnackbar(e instanceof Error ? e.message : 'Gagal menyimpan produk');
        return false;
      }
    },
    [activeRole, db, showSnackbar]
  );

  const archiveProduct = useCallback(
    (productId: number, name: string) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Kasir hanya dapat melihat data produk');
        return;
      }
      updateDb((prev) => ({
        ...prev,
        products: prev.products.map((p) =>
          p.id === productId ? { ...p, isActive: false, updatedAt: Date.now() } : p
        ),
      }));
      showSnackbar(`Produk "${name}" dihapus dari katalog`);
    },
    [activeRole, updateDb, showSnackbar]
  );

  const seedStarterCatalog = useCallback(() => {
    if (activeRole === 'KASIR') {
      showSnackbar('Kasir hanya dapat melihat data produk');
      return;
    }
    let count = 0;
    updateDb((prev) => {
      const res = dbSeedStarterCatalog(prev);
      count = res.count;
      return res.db;
    });
    showSnackbar(
      count > 0
        ? `${count} contoh produk retail ditambahkan`
        : 'Katalog sudah memiliki produk'
    );
  }, [activeRole, updateDb, showSnackbar]);

  const exportCatalogExcel = useCallback(() => {
    if (productsWithUnits.length === 0) {
      showSnackbar('Belum ada produk untuk diekspor ke Excel');
      return;
    }
    exportProductsToXlsx(productsWithUnits, categoryColorsMap);
    showSnackbar(`Berhasil mengekspor ${productsWithUnits.length} produk ke file .xlsx`);
  }, [productsWithUnits, categoryColorsMap, showSnackbar]);

  const importCatalogExcel = useCallback(
    async (file: File) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Kasir tidak dapat mengimpor produk');
        return;
      }
      try {
        const rows = await importProductsFromXlsxFile(file);
        if (rows.length === 0) {
          showSnackbar(
            'File Excel kosong, format kolom tidak sesuai, atau Harga Beli per satuan belum diisi (> 0)'
          );
          return;
        }
        let summary = { insertedCount: 0, updatedCount: 0, skippedCount: 0 };
        updateDb((prev) => {
          const res = dbImportProductsFromExcel(prev, rows);
          summary = {
            insertedCount: res.insertedCount,
            updatedCount: res.updatedCount,
            skippedCount: res.skippedCount,
          };
          return res.db;
        });
        showSnackbar(
          `Import Excel: ${summary.insertedCount} produk baru, ${summary.updatedCount} diperbarui` +
            (summary.skippedCount > 0 ? `, ${summary.skippedCount} dilewati` : '')
        );
      } catch (e) {
        showSnackbar(
          e instanceof Error ? `Gagal import Excel: ${e.message}` : 'Gagal import Excel'
        );
      }
    },
    [activeRole, updateDb, showSnackbar]
  );

  // Categories
  const saveCategory = useCallback(
    (oldName: string | null, newName: string, colorIndex: number) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat mengubah kategori & warna');
        return;
      }
      try {
        updateDb((prev) => dbSaveCategory(prev, oldName, newName, colorIndex));
        showSnackbar(`Kategori "${newName.trim()}" disimpan`);
      } catch (e) {
        showSnackbar(e instanceof Error ? e.message : 'Gagal menyimpan kategori');
      }
    },
    [activeRole, updateDb, showSnackbar]
  );

  const deleteCategory = useCallback(
    (categoryName: string) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menghapus kategori');
        return;
      }
      updateDb((prev) => dbDeleteCategory(prev, categoryName));
      showSnackbar(`Kategori "${categoryName}" dihapus`);
    },
    [activeRole, updateDb, showSnackbar]
  );

  // Customers & Kasbon
  const saveCustomer = useCallback(
    (params: {
      existingId: number | null;
      name: string;
      phone: string;
      address: string;
      kasbonBalance: number;
      notes: string;
    }) => {
      const cleanName = params.name.trim();
      if (!cleanName) {
        showSnackbar('Nama pelanggan wajib diisi');
        return;
      }
      updateDb((prev) => {
        const now = Date.now();
        let nextId = prev.nextId;
        if (params.existingId != null) {
          return {
            ...prev,
            customers: prev.customers.map((c) =>
              c.id === params.existingId
                ? {
                    ...c,
                    name: cleanName,
                    phone: params.phone.trim(),
                    address: params.address.trim(),
                    kasbonBalance: Math.max(0, Math.trunc(params.kasbonBalance)),
                    notes: params.notes.trim(),
                    updatedAt: now,
                  }
                : c
            ),
          };
        }
        const newCustomer: Customer = {
          id: nextId++,
          name: cleanName,
          phone: params.phone.trim(),
          address: params.address.trim(),
          kasbonBalance: Math.max(0, Math.trunc(params.kasbonBalance)),
          notes: params.notes.trim(),
          createdAt: now,
          updatedAt: now,
        };
        return {
          ...prev,
          nextId,
          customers: [...prev.customers, newCustomer],
        };
      });
      showSnackbar(
        params.existingId
          ? `Data "${cleanName}" diperbarui`
          : `Pelanggan "${cleanName}" ditambahkan`
      );
    },
    [updateDb, showSnackbar]
  );

  const deleteCustomer = useCallback(
    (customerId: number, name: string) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menghapus pelanggan');
        return;
      }
      updateDb((prev) => ({
        ...prev,
        customers: prev.customers.filter((c) => c.id !== customerId),
      }));
      showSnackbar(`Pelanggan "${name}" dihapus`);
    },
    [activeRole, updateDb, showSnackbar]
  );

  const payCustomerKasbon = useCallback(
    (customerId: number, paidAmount: number) => {
      if (paidAmount <= 0) return;
      updateDb((prev) => {
        const cust = prev.customers.find((c) => c.id === customerId);
        if (!cust) return prev;
        const now = Date.now();
        const nextBalance = Math.max(0, cust.kasbonBalance - paidAmount);
        const nextCustomers = prev.customers.map((c) =>
          c.id === customerId ? { ...c, kasbonBalance: nextBalance, updatedAt: now } : c
        );
        const nextTransactions =
          nextBalance === 0
            ? prev.transactions.map((t) =>
                t.customerId === customerId && t.status === 'UNPAID'
                  ? { ...t, status: 'COMPLETED' as const }
                  : t
              )
            : prev.transactions;
        return {
          ...prev,
          customers: nextCustomers,
          transactions: nextTransactions,
        };
      });
      showSnackbar(`Pembayaran Kasbon ${formatRupiah(paidAmount)} dicatat`);
    },
    [updateDb, showSnackbar]
  );

  const seedStarterCustomers = useCallback(() => {
    let count = 0;
    updateDb((prev) => {
      const res = dbSeedStarterCustomers(prev);
      count = res.count;
      return res.db;
    });
    showSnackbar(
      count > 0
        ? `${count} contoh pelanggan ditambahkan`
        : 'Data pelanggan sudah tersedia'
    );
  }, [updateDb, showSnackbar]);

  // Transactions (Riwayat)
  const openKasbonTransactionForEdit = useCallback(
    (txWithItems: TransactionWithItems) => {
      if (txWithItems.transaction.status !== 'UNPAID') {
        setEditingTransaction(txWithItems);
        return;
      }
      const now = Date.now();
      setEditingTransaction({
        ...txWithItems,
        transaction: {
          ...txWithItems.transaction,
          createdAt: now,
        },
      });
    },
    []
  );

  const voidTransaction = useCallback(
    (transactionId: number) => {
      updateDb((prev) => dbVoidTransaction(prev, transactionId, activeRole));
      showSnackbar('Transaksi dibatalkan & stok produk dikembalikan');
    },
    [activeRole, updateDb, showSnackbar]
  );

  const deleteTransaction = useCallback(
    (transactionId: number) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menghapus transaksi');
        return;
      }
      updateDb((prev) => dbDeleteTransaction(prev, transactionId, activeRole));
      showSnackbar('Riwayat transaksi dihapus & stok disesuaikan');
    },
    [activeRole, updateDb, showSnackbar]
  );

  const resolveCheckoutLinesFromEditable = useCallback(
    (lines: EditableTxLineInput[]) => {
      const productMap = new Map<number, Product>();
      for (const p of db.products) productMap.set(p.id, p);

      return lines.map((line) => {
        const prod: Product = productMap.get(line.productId) ?? {
          id: line.productId,
          name: line.productName,
          sku: '',
          category: 'Lainnya',
          price: line.unitPrice,
          purchasePrice: 0,
          stock: 0,
          stockScale: 1,
          minStock: 0,
          colorTagIndex: 0,
          imagePath: '',
          isActive: true,
          createdAt: Date.now(),
          updatedAt: Date.now(),
        };
        const matchedUnit = db.productUnits.find(
          (u) =>
            u.productId === line.productId &&
            u.unitName.toLowerCase() === line.unitName.toLowerCase()
        );
        const unit: ProductUnit = {
          id: matchedUnit?.id ?? 0,
          productId: line.productId,
          unitName: line.unitName,
          price: line.unitPrice,
          purchasePrice: matchedUnit?.purchasePrice ?? 0,
          conversionFactor: line.conversionFactor,
        };
        return { product: prod, unit, quantity: line.quantity };
      });
    },
    [db.products, db.productUnits]
  );

  const updateTransaction = useCallback(
    (params: {
      transactionId: number;
      lines: EditableTxLineInput[];
      discountAmount: number;
      paymentMethod: PaymentMethod;
      amountReceived: number;
      customerId: number | null;
      customerName: string;
      notes: string;
      newCreatedAt?: number;
    }) => {
      const existingTx = db.transactions.find((t) => t.id === params.transactionId);
      const isKasbon =
        existingTx?.paymentMethod === 'KASBON' || existingTx?.status === 'UNPAID';
      if (activeRole === 'KASIR' && !isKasbon) {
        showSnackbar('Kasir hanya dapat mengedit transaksi Kasbon');
        return;
      }
      try {
        const mappedLines = resolveCheckoutLinesFromEditable(params.lines);
        let updatedResult: TransactionWithItems | null = null;
        updateDb((prev) => {
          const res = dbUpdateTransactionWithItems(prev, {
            transactionId: params.transactionId,
            newLines: mappedLines,
            discountAmount: params.discountAmount,
            paymentMethod: params.paymentMethod,
            amountReceived: params.amountReceived,
            customerId: params.customerId,
            customerName: params.customerName,
            notes: params.notes,
            actorRole: activeRole,
            newCreatedAt: params.newCreatedAt,
          });
          updatedResult = res.result;
          return res.db;
        });
        setEditingTransaction(null);
        if (updatedResult) {
          setLatestReceipt(updatedResult);
          showSnackbar('Transaksi berhasil diperbarui');
        }
      } catch (e) {
        showSnackbar(e instanceof Error ? e.message : 'Gagal memperbarui transaksi');
      }
    },
    [
      activeRole,
      db.transactions,
      resolveCheckoutLinesFromEditable,
      updateDb,
      showSnackbar,
    ]
  );

  const addPastTransaction = useCallback(
    (params: {
      lines: EditableTxLineInput[];
      discountAmount: number;
      paymentMethod: PaymentMethod;
      amountReceived: number;
      customerId: number | null;
      customerName: string;
      notes: string;
      createdAt: number;
    }) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menambahkan transaksi lampau');
        return;
      }
      try {
        const mappedLines = resolveCheckoutLinesFromEditable(params.lines);
        let createdResult: TransactionWithItems | null = null;
        updateDb((prev) => {
          const res = dbCompleteCheckout(prev, {
            lines: mappedLines,
            discountAmount: params.discountAmount,
            paymentMethod: params.paymentMethod,
            amountReceived: params.amountReceived,
            customerId: params.customerId,
            customerName: params.customerName,
            notes: params.notes,
            createdAt: params.createdAt,
          });
          createdResult = res.result;
          return dbAddPastNotification(res.db, res.result, params.createdAt, activeRole);
        });
        if (createdResult) {
          setLatestReceipt(createdResult);
          showSnackbar('Transaksi lampau berhasil ditambahkan');
        }
      } catch (e) {
        showSnackbar(
          e instanceof Error ? e.message : 'Gagal menambahkan transaksi lampau'
        );
      }
    },
    [activeRole, resolveCheckoutLinesFromEditable, updateDb, showSnackbar]
  );

  // Expenses & Purchases
  const saveExpense = useCallback(
    (params: {
      existingId: number | null;
      title: string;
      category: string;
      amount: number;
      notes: string;
      createdAt: number;
    }) => {
      const cleanTitle = params.title.trim();
      if (!cleanTitle) {
        showSnackbar('Nama pengeluaran wajib diisi');
        return;
      }
      updateDb((prev) => {
        let nextId = prev.nextId;
        if (params.existingId != null) {
          return {
            ...prev,
            expenses: prev.expenses.map((e) =>
              e.id === params.existingId
                ? {
                    ...e,
                    title: cleanTitle,
                    category: params.category.trim() || 'Operasional',
                    amount: Math.max(0, Math.trunc(params.amount)),
                    notes: params.notes.trim(),
                    createdAt: params.createdAt,
                    actorRole: activeRole,
                  }
                : e
            ),
          };
        }
        const newExp: Expense = {
          id: nextId++,
          title: cleanTitle,
          category: params.category.trim() || 'Operasional',
          amount: Math.max(0, Math.trunc(params.amount)),
          notes: params.notes.trim(),
          createdAt: params.createdAt,
          actorRole: activeRole,
        };
        return {
          ...prev,
          nextId,
          expenses: [...prev.expenses, newExp],
        };
      });
      showSnackbar(`Pengeluaran "${cleanTitle}" dicatat`);
    },
    [activeRole, updateDb, showSnackbar]
  );

  const deleteExpense = useCallback(
    (expenseId: number) => {
      updateDb((prev) => ({
        ...prev,
        expenses: prev.expenses.filter((e) => e.id !== expenseId),
      }));
      showSnackbar('Pengeluaran dihapus');
    },
    [updateDb, showSnackbar]
  );

  const createPurchase = useCallback(
    (params: {
      supplierName: string;
      createdAt: number;
      notes: string;
      lines: PurchaseLineInput[];
      invoiceImagePath: string;
    }) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Hanya Admin atau SO yang dapat mencatat pembelian restock');
        return;
      }
      try {
        let purchaseNo = '';
        updateDb((prev) => {
          const res = dbCreatePurchase(prev, {
            ...params,
            actorRole: activeRole,
          });
          purchaseNo = res.result.purchase.purchaseNumber;
          return res.db;
        });
        showSnackbar(`Pembelian ${purchaseNo} dicatat & stok bertambah`);
      } catch (e) {
        showSnackbar(e instanceof Error ? e.message : 'Gagal mencatat pembelian');
      }
    },
    [activeRole, updateDb, showSnackbar]
  );

  const deletePurchase = useCallback(
    (purchaseId: number) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Hanya Admin atau SO yang dapat menghapus pembelian');
        return;
      }
      updateDb((prev) => dbDeletePurchase(prev, purchaseId));
      showSnackbar('Catatan pembelian dihapus & stok disesuaikan');
    },
    [activeRole, updateDb, showSnackbar]
  );

  // Settings, Cashiers & Notifications
  const saveStoreProfile = useCallback(
    (profile: StoreProfile) => {
      if (activeRole === 'KASIR') {
        showSnackbar('Kasir hanya berwenang mengubah Tampilan Aplikasi');
        return;
      }
      updateDb((prev) => dbSaveStoreProfile(prev, profile));
      showSnackbar('Profil toko & akun tersimpan di perangkat');
    },
    [activeRole, updateDb, showSnackbar]
  );

  const updateThemeMode = useCallback(
    (mode: AppThemeMode) => {
      updateDb((prev) => ({
        ...prev,
        storeProfile: { ...prev.storeProfile, themeMode: mode },
      }));
      showSnackbar(`Tema tampilan: ${APP_THEME_META[mode].label}`);
    },
    [updateDb, showSnackbar]
  );

  const cycleThemeMode = useCallback(() => {
    const order: AppThemeMode[] = ['SYSTEM', 'LIGHT', 'DARK'];
    const idx = order.indexOf(db.storeProfile.themeMode);
    const next = order[(idx + 1) % order.length];
    updateThemeMode(next);
  }, [db.storeProfile.themeMode, updateThemeMode]);

  const addCashierUser = useCallback(
    (name: string, username: string, pin: string) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menambah user Kasir');
        return;
      }
      const cleanName = name.trim();
      const cleanUser = username.trim();
      const cleanPin = pin.trim();
      if (!cleanName) {
        showSnackbar('Nama kasir wajib diisi');
        return;
      }
      if (!cleanUser) {
        showSnackbar('Username kasir wajib diisi');
        return;
      }
      if (
        cleanUser.toLowerCase() === db.storeProfile.adminUsername.toLowerCase() ||
        cleanUser.toLowerCase() === db.storeProfile.soUsername.toLowerCase()
      ) {
        showSnackbar(
          `Username "${cleanUser}" sudah digunakan oleh akun Admin atau SO`
        );
        return;
      }
      if (
        db.cashierUsers.some(
          (c) => c.username.toLowerCase() === cleanUser.toLowerCase()
        )
      ) {
        showSnackbar(`Username kasir "${cleanUser}" sudah terdaftar`);
        return;
      }
      updateDb((prev) => {
        let nextId = prev.nextId;
        const newCashier: CashierUser = {
          id: nextId++,
          name: cleanName,
          username: cleanUser,
          pin: cleanPin,
          createdAt: Date.now(),
        };
        return {
          ...prev,
          nextId,
          cashierUsers: [...prev.cashierUsers, newCashier],
        };
      });
      showSnackbar(`User Kasir "${cleanName}" ditambahkan`);
    },
    [activeRole, db.storeProfile, db.cashierUsers, updateDb, showSnackbar]
  );

  const deleteCashierUser = useCallback(
    (user: CashierUser) => {
      if (activeRole !== 'ADMIN') {
        showSnackbar('Hanya Admin yang dapat menghapus user Kasir');
        return;
      }
      updateDb((prev) => ({
        ...prev,
        cashierUsers: prev.cashierUsers.filter((c) => c.id !== user.id),
      }));
      showSnackbar(`User Kasir "${user.name}" dihapus`);
    },
    [activeRole, updateDb, showSnackbar]
  );

  const markNotificationRead = useCallback(
    (id: number) => {
      updateDb((prev) => ({
        ...prev,
        adminNotifications: prev.adminNotifications.map((n) =>
          n.id === id ? { ...n, isRead: true } : n
        ),
      }));
    },
    [updateDb]
  );

  const markAllNotificationsRead = useCallback(() => {
    updateDb((prev) => ({
      ...prev,
      adminNotifications: prev.adminNotifications.map((n) => ({
        ...n,
        isRead: true,
      })),
    }));
  }, [updateDb]);

  const deleteNotification = useCallback(
    (id: number) => {
      updateDb((prev) => ({
        ...prev,
        adminNotifications: prev.adminNotifications.filter((n) => n.id !== id),
      }));
    },
    [updateDb]
  );

  const clearAllNotifications = useCallback(() => {
    updateDb((prev) => ({ ...prev, adminNotifications: [] }));
  }, [updateDb]);

  const value: PosContextValue = {
    isLoggedIn,
    activeRole,
    activeDestination: effectiveDestination,
    setActiveDestination,
    allowedDestinations,
    pendingSwitchAccount,
    loginWithCredentials,
    requestSwitchAccount,
    clearPendingSwitchAccount,
    logout,
    storeProfile: db.storeProfile,
    productsWithUnits,
    categoryColorsMap,
    managedCategories,
    cashierUsers,
    transactionsWithItems,
    customers,
    expenses,
    purchasesWithItems,
    adminNotifications,
    unreadNotificationCount,
    kasirSearchQuery,
    setKasirSearchQuery,
    kasirCategoryFilter,
    setKasirCategoryFilter,
    kasirAlphabetFilter,
    setKasirAlphabetFilter,
    cartItems,
    checkoutStep,
    setCheckoutStep,
    discountText,
    setDiscountText,
    isTanpaPersenanDiscount,
    setTanpaPersenanDiscount,
    paymentMethod,
    setPaymentMethod,
    cashReceivedText,
    setCashReceivedText,
    selectedCustomerId,
    customerNameText,
    setCustomerNameText,
    selectCustomerForCheckout,
    transactionNotes,
    setTransactionNotes,
    cartSubtotal,
    cartDiscount,
    cartTotal,
    cartTotalQty,
    addToCart,
    incrementCartItem,
    decrementCartItem,
    removeCartItem,
    clearCart,
    submitCheckout,
    copyTransactionToCart,
    latestReceipt,
    setLatestReceipt,
    editingTransaction,
    setEditingTransaction,
    openKasbonTransactionForEdit,
    produkSearchQuery,
    setProdukSearchQuery,
    produkCategoryFilter,
    setProdukCategoryFilter,
    pendingStockDeltas,
    stageQuickStockDelta,
    discardPendingStockChanges,
    commitPendingStockChanges,
    saveProduct,
    archiveProduct,
    seedStarterCatalog,
    exportCatalogExcel,
    importCatalogExcel,
    saveCategory,
    deleteCategory,
    saveCustomer,
    deleteCustomer,
    payCustomerKasbon,
    seedStarterCustomers,
    voidTransaction,
    deleteTransaction,
    updateTransaction,
    addPastTransaction,
    saveExpense,
    deleteExpense,
    createPurchase,
    deletePurchase,
    selectedReportPeriod,
    setSelectedReportPeriod,
    salesAnalytics,
    saveStoreProfile,
    updateThemeMode,
    cycleThemeMode,
    addCashierUser,
    deleteCashierUser,
    markNotificationRead,
    markAllNotificationsRead,
    deleteNotification,
    clearAllNotifications,
    snackbarMessage,
    showSnackbar,
    clearSnackbar,
  };

  return <PosContext.Provider value={value}>{children}</PosContext.Provider>;
};

export function usePos(): PosContextValue {
  const ctx = useContext(PosContext);
  if (!ctx) throw new Error('usePos must be used within PosProvider');
  return ctx;
}
