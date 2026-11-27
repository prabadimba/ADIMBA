export type UserRole = 'ADMIN' | 'KASIR' | 'SO';

export const USER_ROLE_META: Record<
  UserRole,
  { storageKey: UserRole; label: string; tagline: string }
> = {
  ADMIN: {
    storageKey: 'ADMIN',
    label: 'Admin',
    tagline: 'Akses penuh: Produk, Pembelian, Kasir, Riwayat & Laporan',
  },
  KASIR: {
    storageKey: 'KASIR',
    label: 'Kasir',
    tagline: 'Kasir, Pelanggan, Pengeluaran, Riwayat & Lihat Produk',
  },
  SO: {
    storageKey: 'SO',
    label: 'SO / Gudang',
    tagline: 'Stock Opname, Manajemen Produk & Pembelian Barang',
  },
};

export type AppThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK';

export const APP_THEME_META: Record<AppThemeMode, { label: string }> = {
  SYSTEM: { label: 'Sesuai Sistem' },
  LIGHT: { label: 'Terang' },
  DARK: { label: 'Gelap' },
};

export type PaymentMethod = 'TUNAI' | 'QRIS' | 'EWALLET' | 'TRANSFER' | 'KASBON';

export const PAYMENT_METHODS_ALL: PaymentMethod[] = [
  'TUNAI',
  'QRIS',
  'EWALLET',
  'TRANSFER',
  'KASBON',
];

export const PAYMENT_METHODS_NON_KASBON: PaymentMethod[] = [
  'TUNAI',
  'QRIS',
  'EWALLET',
  'TRANSFER',
];

export function paymentDisplayLabel(method: string): string {
  switch (method) {
    case 'TUNAI':
      return 'Tunai';
    case 'QRIS':
      return 'QRIS';
    case 'EWALLET':
      return 'e-Wallet';
    case 'TRANSFER':
      return 'Transfer Bank';
    case 'KASBON':
      return 'Kasbon (Hutang)';
    default:
      return method;
  }
}

export type TransactionStatus = 'COMPLETED' | 'VOIDED' | 'UNPAID';

export const EXPENSE_CATEGORIES: string[] = [
  'Operasional',
  'Listrik & Air',
  'Perlengkapan',
  'Transportasi',
  'Gaji',
  'Dapur',
  'Lainnya',
];

export type ReportPeriod = 'TODAY' | 'SEVEN_DAYS' | 'THIRTY_DAYS' | 'ALL';

export const REPORT_PERIOD_LABELS: Record<ReportPeriod, string> = {
  TODAY: 'Hari Ini',
  SEVEN_DAYS: '7 Hari',
  THIRTY_DAYS: '30 Hari',
  ALL: 'Semua',
};

export const PRODUCT_TAG_PALETTE: string[] = [
  '#1E40AF', // 0: Royal Cobalt
  '#D97706', // 1: Amber
  '#0F766E', // 2: Teal
  '#7C3AED', // 3: Violet
  '#BE123C', // 4: Crimson
  '#3F6212', // 5: Olive Green
  '#0284C7', // 6: Sky Blue
  '#EA580C', // 7: Deep Orange
  '#4338CA', // 8: Indigo
  '#DB2777', // 9: Rose
  '#78350F', // 10: Espresso Brown
  '#334155', // 11: Charcoal Slate
];

export type AdimbaDestination =
  | 'PELANGGAN'
  | 'PRODUK'
  | 'RIWAYAT'
  | 'KASIR'
  | 'PENGELUARAN'
  | 'PEMBELIAN'
  | 'LAPORAN';

export function destinationsForRole(role: UserRole): AdimbaDestination[] {
  switch (role) {
    case 'ADMIN':
      return [
        'PELANGGAN',
        'PRODUK',
        'RIWAYAT',
        'KASIR',
        'PENGELUARAN',
        'PEMBELIAN',
        'LAPORAN',
      ];
    case 'KASIR':
      return ['PRODUK', 'RIWAYAT', 'KASIR', 'PELANGGAN', 'PENGELUARAN'];
    case 'SO':
      return ['PRODUK', 'PEMBELIAN'];
  }
}

export interface Product {
  id: number;
  name: string;
  sku: string;
  category: string;
  price: number;
  purchasePrice: number;
  stock: number;
  stockScale: number;
  minStock: number;
  colorTagIndex: number;
  imagePath: string;
  isActive: boolean;
  createdAt: number;
  updatedAt: number;
}

export interface ProductUnit {
  id: number;
  productId: number;
  unitName: string;
  price: number;
  purchasePrice: number;
  conversionFactor: number;
}

export interface ProductWithUnits {
  product: Product;
  units: ProductUnit[];
}

export interface CategoryColor {
  categoryName: string;
  colorIndex: number;
}

export interface Customer {
  id: number;
  name: string;
  phone: string;
  address: string;
  kasbonBalance: number;
  notes: string;
  createdAt: number;
  updatedAt: number;
}

export interface Transaction {
  id: number;
  receiptNumber: string;
  subtotal: number;
  discountAmount: number;
  totalAmount: number;
  paymentMethod: PaymentMethod;
  amountReceived: number;
  changeAmount: number;
  customerId: number | null;
  customerName: string;
  notes: string;
  cashierName: string;
  status: TransactionStatus;
  createdAt: number;
}

export interface TransactionItem {
  id: number;
  transactionId: number;
  productId: number;
  productName: string;
  unitName: string;
  conversionFactor: number;
  unitPrice: number;
  unitPurchasePrice: number;
  quantity: number;
  lineTotal: number;
}

export interface TransactionWithItems {
  transaction: Transaction;
  items: TransactionItem[];
}

export interface Expense {
  id: number;
  title: string;
  category: string;
  amount: number;
  notes: string;
  createdAt: number;
  actorRole: UserRole;
}

export interface Purchase {
  id: number;
  purchaseNumber: string;
  supplierName: string;
  totalAmount: number;
  notes: string;
  invoiceImagePath: string;
  createdAt: number;
  actorRole: UserRole;
}

export interface PurchaseItem {
  id: number;
  purchaseId: number;
  productId: number;
  productName: string;
  unitName: string;
  conversionFactor: number;
  unitCost: number;
  quantity: number;
  lineTotal: number;
}

export interface PurchaseWithItems {
  purchase: Purchase;
  items: PurchaseItem[];
}

export interface StoreProfile {
  id: number;
  storeName: string;
  storeAddress: string;
  storePhone: string;
  receiptFooter: string;
  receiptPrefix: string;
  themeMode: AppThemeMode;
  activeRole: UserRole;
  activeUserName: string;
  adminPin: string;
  kasirPin: string;
  soPin: string;
  adminUsername: string;
  kasirUsername: string;
  soUsername: string;
  isLoggedIn: boolean;
  defaultStarterSeeded: boolean;
}

export interface CashierUser {
  id: number;
  name: string;
  username: string;
  pin: string;
  createdAt: number;
}

export interface AdminNotification {
  id: number;
  title: string;
  message: string;
  actorRole: string;
  eventType: string;
  createdAt: number;
  isRead: boolean;
}

export interface CartItem {
  product: Product;
  selectedUnit: ProductUnit;
  quantity: number;
  availableUnits: ProductUnit[];
  stockScale: number;
}

export interface ProductUnitInput {
  unitName: string;
  price: number;
  purchasePrice: number;
  conversionFactor: number;
}

export interface EditableTxLineInput {
  productId: number;
  productName: string;
  unitName: string;
  conversionFactor: number;
  unitPrice: number;
  quantity: number;
}

export interface PurchaseLineInput {
  product: Product;
  unitName: string;
  conversionFactor: number;
  unitCost: number;
  quantity: number;
}

export interface ImportedProductRow {
  sku: string;
  name: string;
  category: string;
  categoryColorIndex: number;
  purchasePrice: number;
  stock: number;
  stockScale: number;
  minStock: number;
  units: ProductUnitInput[];
}

export interface UnitConversionDraft {
  value: number;
  referenceIndex: number;
  isInverted: boolean;
}

export interface NormalizedConversionResult {
  stockScale: number;
  unitFactors: number[];
}

export interface TopSellingProduct {
  productName: string;
  quantitySold: number;
  revenue: number;
}

export interface SalesAnalytics {
  period: ReportPeriod;
  totalRevenue: number;
  totalCogs: number;
  grossProfit: number;
  netProfit: number;
  completedCount: number;
  voidedCount: number;
  unpaidKasbonCount: number;
  unpaidKasbonTotal: number;
  totalExpenses: number;
  totalPurchases: number;
  totalItemsSold: number;
  averageBasket: number;
  paymentBreakdown: Partial<Record<PaymentMethod, number>>;
  topProducts: TopSellingProduct[];
}

export type CheckoutStep = 'CART' | 'PAYMENT';

export type LoginResult =
  | { ok: true; role: UserRole; userName: string }
  | { ok: false; message: string };

export type InvoicePaperSize = 'A6' | 'A5';
