import {
  AdminNotification,
  AppThemeMode,
  CashierUser,
  CategoryColor,
  Customer,
  Expense,
  ImportedProductRow,
  PaymentMethod,
  Product,
  ProductUnit,
  ProductUnitInput,
  ProductWithUnits,
  PRODUCT_TAG_PALETTE,
  Purchase,
  PurchaseItem,
  PurchaseLineInput,
  PurchaseWithItems,
  StoreProfile,
  Transaction,
  TransactionItem,
  TransactionStatus,
  TransactionWithItems,
  UserRole,
  USER_ROLE_META,
} from '../types/pos';
import { formatDateTime, formatReceiptDateCode, formatRupiah } from '../utils/currency';

export interface AdimbaDbState {
  nextId: number;
  products: Product[];
  productUnits: ProductUnit[];
  categoryColors: CategoryColor[];
  customers: Customer[];
  transactions: Transaction[];
  transactionItems: TransactionItem[];
  expenses: Expense[];
  purchases: Purchase[];
  purchaseItems: PurchaseItem[];
  cashierUsers: CashierUser[];
  adminNotifications: AdminNotification[];
  storeProfile: StoreProfile;
}

const STORAGE_KEY = 'adimba_pos_db_v1';

export function createDefaultStoreProfile(): StoreProfile {
  return {
    id: 1,
    storeName: 'ADIMBA Retail',
    storeAddress: 'Jl. Merdeka No. 12, Indonesia',
    storePhone: '0812-0000-0000',
    receiptFooter: 'Terima kasih telah berbelanja!',
    receiptPrefix: 'ADM',
    themeMode: 'SYSTEM',
    activeRole: 'ADMIN',
    activeUserName: 'Admin',
    adminPin: '1234',
    kasirPin: '1234',
    soPin: '1234',
    adminUsername: 'admin',
    kasirUsername: 'kasir',
    soUsername: 'so',
    isLoggedIn: false,
    defaultStarterSeeded: false,
  };
}

export function createInitialDbState(): AdimbaDbState {
  const now = Date.now();
  const profile = createDefaultStoreProfile();
  return {
    nextId: 10,
    products: [],
    productUnits: [],
    categoryColors: [
      { categoryName: 'Sembako', colorIndex: 0 },
      { categoryName: 'Minuman', colorIndex: 2 },
      { categoryName: 'Snack', colorIndex: 1 },
      { categoryName: 'Kebutuhan', colorIndex: 3 },
      { categoryName: 'Lainnya', colorIndex: 4 },
    ],
    customers: [],
    transactions: [],
    transactionItems: [],
    expenses: [],
    purchases: [],
    purchaseItems: [],
    cashierUsers: [
      {
        id: 1,
        name: 'Kasir',
        username: profile.kasirUsername,
        pin: profile.kasirPin,
        createdAt: now,
      },
    ],
    adminNotifications: [],
    storeProfile: {
      ...profile,
      defaultStarterSeeded: true,
    },
  };
}

export function loadDbState(): AdimbaDbState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      const initial = createInitialDbState();
      saveDbState(initial);
      return initial;
    }
    const parsed = JSON.parse(raw) as Partial<AdimbaDbState>;
    const defaults = createInitialDbState();
    return {
      nextId: typeof parsed.nextId === 'number' ? parsed.nextId : defaults.nextId,
      products: Array.isArray(parsed.products) ? parsed.products : [],
      productUnits: Array.isArray(parsed.productUnits) ? parsed.productUnits : [],
      categoryColors:
        Array.isArray(parsed.categoryColors) && parsed.categoryColors.length > 0
          ? parsed.categoryColors
          : defaults.categoryColors,
      customers: Array.isArray(parsed.customers) ? parsed.customers : [],
      transactions: Array.isArray(parsed.transactions) ? parsed.transactions : [],
      transactionItems: Array.isArray(parsed.transactionItems) ? parsed.transactionItems : [],
      expenses: Array.isArray(parsed.expenses) ? parsed.expenses : [],
      purchases: Array.isArray(parsed.purchases) ? parsed.purchases : [],
      purchaseItems: Array.isArray(parsed.purchaseItems) ? parsed.purchaseItems : [],
      cashierUsers:
        Array.isArray(parsed.cashierUsers) && parsed.cashierUsers.length > 0
          ? parsed.cashierUsers
          : defaults.cashierUsers,
      adminNotifications: Array.isArray(parsed.adminNotifications)
        ? parsed.adminNotifications
        : [],
      storeProfile: {
        ...createDefaultStoreProfile(),
        ...(parsed.storeProfile ?? {}),
      },
    };
  } catch {
    return createInitialDbState();
  }
}

export function saveDbState(state: AdimbaDbState): boolean {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    return true;
  } catch {
    return false;
  }
}

function modPalette(idx: number): number {
  const n = PRODUCT_TAG_PALETTE.length;
  return ((idx % n) + n) % n;
}

export function resolveUniqueCategoryColor(
  categories: CategoryColor[],
  categoryName: string,
  requestedIndex: number
): number {
  const usedByOthers = new Set(
    categories
      .filter((c) => c.categoryName.toLowerCase() !== categoryName.toLowerCase())
      .map((c) => modPalette(c.colorIndex))
  );
  const normalized = modPalette(requestedIndex);
  if (!usedByOthers.has(normalized)) return normalized;
  for (let i = 0; i < PRODUCT_TAG_PALETTE.length; i++) {
    if (!usedByOthers.has(i)) return i;
  }
  return normalized;
}

export function deriveActiveProductsWithUnits(db: AdimbaDbState): ProductWithUnits[] {
  const unitMap = new Map<number, ProductUnit[]>();
  for (const unit of db.productUnits) {
    const arr = unitMap.get(unit.productId) ?? [];
    arr.push(unit);
    unitMap.set(unit.productId, arr);
  }
  return db.products
    .filter((p) => p.isActive)
    .sort((a, b) => a.name.localeCompare(b.name, 'id-ID'))
    .map((product) => {
      const scale = Math.max(1, product.stockScale);
      const rawUnits = unitMap.get(product.id) ?? [];
      const resolvedUnits: ProductUnit[] = rawUnits.map((u) => {
        const storedBuy = typeof u.purchasePrice === 'number' ? u.purchasePrice : 0;
        const fallbackBuy =
          storedBuy > 0
            ? storedBuy
            : product.purchasePrice > 0
              ? Math.max(
                  1,
                  Math.round(
                    (product.purchasePrice * Math.max(1, u.conversionFactor)) / scale
                  )
                )
              : 0;
        return {
          ...u,
          purchasePrice: fallbackBuy,
        };
      });
      const fallback: ProductUnit = {
        id: 0,
        productId: product.id,
        unitName: 'Pcs',
        price: product.price,
        purchasePrice: Math.max(0, product.purchasePrice),
        conversionFactor: scale,
      };
      return {
        product,
        units: resolvedUnits.length > 0 ? resolvedUnits : [fallback],
      };
    });
}

export function deriveTransactionsWithItems(db: AdimbaDbState): TransactionWithItems[] {
  const itemMap = new Map<number, TransactionItem[]>();
  for (const item of db.transactionItems) {
    const arr = itemMap.get(item.transactionId) ?? [];
    arr.push(item);
    itemMap.set(item.transactionId, arr);
  }
  return [...db.transactions]
    .sort((a, b) => b.createdAt - a.createdAt)
    .map((transaction) => ({
      transaction,
      items: itemMap.get(transaction.id) ?? [],
    }));
}

export function derivePurchasesWithItems(db: AdimbaDbState): PurchaseWithItems[] {
  const itemMap = new Map<number, PurchaseItem[]>();
  for (const item of db.purchaseItems) {
    const arr = itemMap.get(item.purchaseId) ?? [];
    arr.push(item);
    itemMap.set(item.purchaseId, arr);
  }
  return [...db.purchases]
    .sort((a, b) => b.createdAt - a.createdAt)
    .map((purchase) => ({
      purchase,
      items: itemMap.get(purchase.id) ?? [],
    }));
}

function startOfDayMillis(timeMillis: number): number {
  const d = new Date(timeMillis);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}

export function computeUnitPurchasePrice(product: Product, unit: ProductUnit): number {
  if (unit.purchasePrice > 0) return Math.trunc(unit.purchasePrice);
  if (product.purchasePrice <= 0) return 0;
  const scale = Math.max(1, product.stockScale);
  const factor = Math.max(1, unit.conversionFactor);
  return Math.max(0, Math.round((product.purchasePrice * factor) / scale));
}

export function dbSaveCategory(
  db: AdimbaDbState,
  oldName: string | null,
  newName: string,
  colorIndex: number
): AdimbaDbState {
  const cleanNew = newName.trim();
  if (!cleanNew) throw new Error('Nama kategori wajib diisi');

  const cleanOld = oldName?.trim() || null;
  const lookupForConflict = cleanOld ?? cleanNew;

  const usedByOthers = new Set(
    db.categoryColors
      .filter(
        (c) =>
          c.categoryName.toLowerCase() !== lookupForConflict.toLowerCase() &&
          c.categoryName.toLowerCase() !== cleanNew.toLowerCase()
      )
      .map((c) => modPalette(c.colorIndex))
  );
  const normalizedRequested = modPalette(colorIndex);
  let finalColor = normalizedRequested;
  if (usedByOthers.has(normalizedRequested)) {
    for (let i = 0; i < PRODUCT_TAG_PALETTE.length; i++) {
      if (!usedByOthers.has(i)) {
        finalColor = i;
        break;
      }
    }
  }

  let nextCategories = [...db.categoryColors];
  let nextProducts = [...db.products];

  if (cleanOld && cleanOld.toLowerCase() !== cleanNew.toLowerCase()) {
    nextCategories = nextCategories.filter(
      (c) => c.categoryName.toLowerCase() !== cleanOld.toLowerCase()
    );
    nextProducts = nextProducts.map((p) =>
      p.category.toLowerCase() === cleanOld.toLowerCase()
        ? { ...p, category: cleanNew, colorTagIndex: finalColor }
        : p
    );
  } else {
    nextProducts = nextProducts.map((p) =>
      p.category.toLowerCase() === cleanNew.toLowerCase()
        ? { ...p, colorTagIndex: finalColor }
        : p
    );
  }

  nextCategories = nextCategories.filter(
    (c) => c.categoryName.toLowerCase() !== cleanNew.toLowerCase()
  );
  nextCategories.push({ categoryName: cleanNew, colorIndex: finalColor });
  nextCategories.sort((a, b) => a.categoryName.localeCompare(b.categoryName, 'id-ID'));

  return {
    ...db,
    categoryColors: nextCategories,
    products: nextProducts,
  };
}

export function dbDeleteCategory(db: AdimbaDbState, categoryName: string): AdimbaDbState {
  const cleanTarget = categoryName.trim();
  if (!cleanTarget) return db;

  const fallbackName = 'Lainnya';
  let nextCategories = db.categoryColors.filter(
    (c) => c.categoryName.toLowerCase() !== cleanTarget.toLowerCase()
  );
  let nextProducts = db.products;

  if (cleanTarget.toLowerCase() !== fallbackName.toLowerCase()) {
    let existingFallback = nextCategories.find(
      (c) => c.categoryName.toLowerCase() === fallbackName.toLowerCase()
    );
    if (!existingFallback) {
      const fallbackColor = resolveUniqueCategoryColor(nextCategories, fallbackName, 4);
      existingFallback = { categoryName: fallbackName, colorIndex: fallbackColor };
      nextCategories = [...nextCategories, existingFallback];
    }
    const fallbackColor = existingFallback.colorIndex;
    nextProducts = db.products.map((p) =>
      p.category.toLowerCase() === cleanTarget.toLowerCase()
        ? { ...p, category: fallbackName, colorTagIndex: fallbackColor }
        : p
    );
  }

  return {
    ...db,
    categoryColors: nextCategories,
    products: nextProducts,
  };
}

export function dbSaveProductWithUnits(
  db: AdimbaDbState,
  params: {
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
  }
): { db: AdimbaDbState; productId: number } {
  const safeScale = Math.max(1, params.stockScale);
  const cleanedCategory = params.category.trim() || 'Lainnya';
  const namedUnits = params.units.filter((u) => u.unitName.trim().length > 0);
  if (namedUnits.length === 0) {
    throw new Error('Minimal Satuan Default harus diisi');
  }
  if (namedUnits.some((u) => u.purchasePrice <= 0)) {
    throw new Error('Harga beli wajib diisi (> 0) untuk setiap satuan produk');
  }
  if (namedUnits.some((u) => u.price <= 0)) {
    throw new Error('Harga jual wajib diisi (> 0) untuk setiap satuan produk');
  }

  const normalizedUnits = namedUnits.map((u, idx) => ({
    unitName: u.unitName.trim(),
    price: Math.max(1, Math.trunc(u.price)),
    purchasePrice: Math.max(1, Math.trunc(u.purchasePrice)),
    conversionFactor: idx === 0 ? safeScale : Math.max(1, Math.trunc(u.conversionFactor)),
  }));

  const defaultPrice = normalizedUnits[0].price;
  const defaultPurchasePrice = normalizedUnits[0].purchasePrice;
  const now = Date.now();

  const nextCategories = [...db.categoryColors];
  const existingCategory = nextCategories.find(
    (c) => c.categoryName.toLowerCase() === cleanedCategory.toLowerCase()
  );
  let resolvedCatColorIdx: number;
  if (existingCategory) {
    resolvedCatColorIdx = existingCategory.colorIndex;
  } else {
    resolvedCatColorIdx = resolveUniqueCategoryColor(
      nextCategories,
      cleanedCategory,
      params.colorTagIndex
    );
    nextCategories.push({
      categoryName: cleanedCategory,
      colorIndex: resolvedCatColorIdx,
    });
  }

  let nextId = db.nextId;
  const existingProduct = params.existingId
    ? db.products.find((p) => p.id === params.existingId)
    : undefined;
  const productId = existingProduct ? existingProduct.id : nextId++;

  const nextProduct: Product = {
    id: productId,
    name: params.name.trim(),
    sku: params.sku.trim().toUpperCase(),
    category: cleanedCategory,
    price: defaultPrice,
    purchasePrice: defaultPurchasePrice,
    stock: Math.max(0, Math.trunc(params.stock)),
    stockScale: safeScale,
    minStock: Math.max(0, Math.trunc(params.minStock)),
    colorTagIndex: resolvedCatColorIdx,
    imagePath: params.imagePath.trim(),
    isActive: true,
    createdAt: existingProduct?.createdAt ?? now,
    updatedAt: now,
  };

  const nextProducts = existingProduct
    ? db.products.map((p) => (p.id === productId ? nextProduct : p))
    : [...db.products, nextProduct];

  const remainingUnits = db.productUnits.filter((u) => u.productId !== productId);
  const newUnits: ProductUnit[] = normalizedUnits.map((u) => ({
    id: nextId++,
    productId,
    unitName: u.unitName,
    price: u.price,
    purchasePrice: u.purchasePrice,
    conversionFactor: u.conversionFactor,
  }));

  return {
    productId,
    db: {
      ...db,
      nextId,
      categoryColors: nextCategories,
      products: nextProducts,
      productUnits: [...remainingUnits, ...newUnits],
    },
  };
}

export function dbCommitQuickStockChanges(
  db: AdimbaDbState,
  deltasByProductId: Record<number, number>
): { db: AdimbaDbState; updatedCount: number } {
  const now = Date.now();
  let updatedCount = 0;
  const nextProducts = db.products.map((p) => {
    const delta = deltasByProductId[p.id] ?? 0;
    if (delta === 0) return p;
    const scale = Math.max(1, p.stockScale);
    const nextStock = Math.max(0, p.stock + delta * scale);
    if (nextStock !== p.stock) {
      updatedCount++;
      return { ...p, stock: nextStock, updatedAt: now };
    }
    return p;
  });

  return {
    updatedCount,
    db: updatedCount > 0 ? { ...db, products: nextProducts } : db,
  };
}

export function dbImportProductsFromExcel(
  db: AdimbaDbState,
  rows: ImportedProductRow[]
): { db: AdimbaDbState; insertedCount: number; updatedCount: number; skippedCount: number } {
  let state = db;
  let insertedCount = 0;
  let updatedCount = 0;
  let skippedCount = 0;

  for (const row of rows) {
    const cleanName = row.name.trim();
    const cleanUnits = row.units.filter(
      (u) => u.unitName.trim() && u.price > 0 && u.purchasePrice > 0
    );
    if (!cleanName || cleanUnits.length === 0 || cleanUnits.length !== row.units.length) {
      skippedCount++;
      continue;
    }

    const cleanCategory = row.category.trim() || 'Lainnya';
    const cleanSku = row.sku.trim().toUpperCase();
    const existing =
      (cleanSku
        ? state.products.find((p) => p.isActive && p.sku.toUpperCase() === cleanSku)
        : undefined) ??
      state.products.find(
        (p) => p.isActive && p.name.toLowerCase() === cleanName.toLowerCase()
      );

    if (existing) {
      updatedCount++;
    } else {
      insertedCount++;
    }

    const saved = dbSaveProductWithUnits(state, {
      existingId: existing ? existing.id : null,
      name: cleanName,
      sku: cleanSku || existing?.sku || '',
      category: cleanCategory,
      purchasePrice: cleanUnits[0].purchasePrice,
      stock: Math.max(0, row.stock),
      minStock: Math.max(0, row.minStock),
      imagePath: existing?.imagePath ?? '',
      colorTagIndex: row.categoryColorIndex,
      units: cleanUnits,
      stockScale: Math.max(1, row.stockScale),
    });
    state = saved.db;
  }

  return { db: state, insertedCount, updatedCount, skippedCount };
}

export function dbCompleteCheckout(
  db: AdimbaDbState,
  params: {
    lines: { product: Product; unit: ProductUnit; quantity: number }[];
    discountAmount: number;
    paymentMethod: PaymentMethod;
    amountReceived: number;
    customerId: number | null;
    customerName: string;
    notes: string;
    createdAt?: number;
  }
): { db: AdimbaDbState; result: TransactionWithItems } {
  if (params.lines.length === 0) {
    throw new Error('Keranjang kosong');
  }

  const createdAt = params.createdAt ?? Date.now();
  const profile = db.storeProfile;
  const dayStart = startOfDayMillis(createdAt);
  const dayEnd = dayStart + 86_400_000;
  const dailySeq =
    db.transactions.filter((t) => t.createdAt >= dayStart && t.createdAt < dayEnd).length +
    1;
  const dateCode = formatReceiptDateCode(createdAt);
  const receiptNumber = `${profile.receiptPrefix}-${dateCode}-${String(dailySeq).padStart(4, '0')}`;

  const subtotal = params.lines.reduce((acc, l) => acc + l.unit.price * l.quantity, 0);
  const safeDiscount = Math.max(0, Math.min(subtotal, Math.trunc(params.discountAmount)));
  const totalAmount = Math.max(0, subtotal - safeDiscount);

  const isKasbon = params.paymentMethod === 'KASBON';
  let resolvedCustomerName = params.customerName.trim() || 'Pelanggan Umum';
  let nextCustomers = db.customers;

  if (isKasbon) {
    if (params.customerId == null) {
      throw new Error('Metode Kasbon wajib memilih pelanggan terdaftar');
    }
    const cust = db.customers.find((c) => c.id === params.customerId);
    if (!cust) {
      throw new Error('Pelanggan Kasbon tidak ditemukan di data Pelanggan');
    }
    resolvedCustomerName = cust.name;
    nextCustomers = db.customers.map((c) =>
      c.id === cust.id
        ? { ...c, kasbonBalance: Math.max(0, c.kasbonBalance + totalAmount), updatedAt: createdAt }
        : c
    );
  }

  const txStatus: TransactionStatus = isKasbon ? 'UNPAID' : 'COMPLETED';
  const effectiveCash = isKasbon
    ? 0
    : params.paymentMethod === 'TUNAI'
      ? params.amountReceived
      : totalAmount;
  const changeAmount =
    isKasbon || params.paymentMethod !== 'TUNAI'
      ? 0
      : Math.max(0, effectiveCash - totalAmount);

  const resolvedCashierName =
    profile.activeUserName.trim() || USER_ROLE_META[profile.activeRole].label;

  let nextId = db.nextId;
  const txId = nextId++;

  const txEntity: Transaction = {
    id: txId,
    receiptNumber,
    subtotal,
    discountAmount: safeDiscount,
    totalAmount,
    paymentMethod: params.paymentMethod,
    amountReceived: effectiveCash,
    changeAmount,
    customerId: params.customerId,
    customerName: resolvedCustomerName,
    notes: params.notes.trim(),
    cashierName: resolvedCashierName,
    status: txStatus,
    createdAt,
  };

  const itemEntities: TransactionItem[] = params.lines.map((line) => ({
    id: nextId++,
    transactionId: txId,
    productId: line.product.id,
    productName: line.product.name,
    unitName: line.unit.unitName,
    conversionFactor: line.unit.conversionFactor,
    unitPrice: line.unit.price,
    unitPurchasePrice: computeUnitPurchasePrice(line.product, line.unit),
    quantity: line.quantity,
    lineTotal: line.unit.price * line.quantity,
  }));

  const deductMap = new Map<number, number>();
  for (const line of params.lines) {
    const qty = line.quantity * Math.max(1, line.unit.conversionFactor);
    deductMap.set(line.product.id, (deductMap.get(line.product.id) ?? 0) + qty);
  }

  const now = Date.now();
  const nextProducts = db.products.map((p) => {
    const deduct = deductMap.get(p.id);
    if (!deduct) return p;
    return { ...p, stock: Math.max(0, p.stock - deduct), updatedAt: now };
  });

  return {
    result: { transaction: txEntity, items: itemEntities },
    db: {
      ...db,
      nextId,
      customers: nextCustomers,
      products: nextProducts,
      transactions: [...db.transactions, txEntity],
      transactionItems: [...db.transactionItems, ...itemEntities],
    },
  };
}

export function dbUpdateTransactionWithItems(
  db: AdimbaDbState,
  params: {
    transactionId: number;
    newLines: { product: Product; unit: ProductUnit; quantity: number }[];
    discountAmount: number;
    paymentMethod: PaymentMethod;
    amountReceived: number;
    customerId: number | null;
    customerName: string;
    notes: string;
    actorRole: UserRole;
    newCreatedAt?: number;
  }
): { db: AdimbaDbState; result: TransactionWithItems | null } {
  if (params.newLines.length === 0) {
    throw new Error('Transaksi minimal harus memiliki 1 barang');
  }

  const oldTx = db.transactions.find((t) => t.id === params.transactionId);
  if (!oldTx) return { db, result: null };
  const oldItems = db.transactionItems.filter((i) => i.transactionId === params.transactionId);
  const now = Date.now();

  const stockDeltaMap = new Map<number, number>();
  if (oldTx.status !== 'VOIDED') {
    for (const oldItem of oldItems) {
      const restore = oldItem.quantity * Math.max(1, oldItem.conversionFactor);
      stockDeltaMap.set(oldItem.productId, (stockDeltaMap.get(oldItem.productId) ?? 0) + restore);
    }
  }

  let nextCustomers = db.customers;
  if (oldTx.status === 'UNPAID' && oldTx.customerId != null) {
    nextCustomers = nextCustomers.map((c) =>
      c.id === oldTx.customerId
        ? { ...c, kasbonBalance: Math.max(0, c.kasbonBalance - oldTx.totalAmount), updatedAt: now }
        : c
    );
  }

  const subtotal = params.newLines.reduce((acc, l) => acc + l.unit.price * l.quantity, 0);
  const safeDiscount = Math.max(0, Math.min(subtotal, Math.trunc(params.discountAmount)));
  const totalAmount = Math.max(0, subtotal - safeDiscount);

  const isKasbon = params.paymentMethod === 'KASBON';
  let resolvedCustomerName = params.customerName.trim() || 'Pelanggan Umum';

  if (oldTx.status !== 'VOIDED' && isKasbon) {
    if (params.customerId == null) {
      throw new Error('Metode Kasbon wajib memilih pelanggan terdaftar');
    }
    const cust = nextCustomers.find((c) => c.id === params.customerId);
    if (!cust) {
      throw new Error('Pelanggan Kasbon tidak ditemukan');
    }
    resolvedCustomerName = cust.name;
    nextCustomers = nextCustomers.map((c) =>
      c.id === cust.id
        ? { ...c, kasbonBalance: Math.max(0, c.kasbonBalance + totalAmount), updatedAt: now }
        : c
    );
  }

  const nextStatus: TransactionStatus =
    oldTx.status === 'VOIDED' ? 'VOIDED' : isKasbon ? 'UNPAID' : 'COMPLETED';
  const effectiveCash = isKasbon
    ? 0
    : params.paymentMethod === 'TUNAI'
      ? params.amountReceived
      : totalAmount;
  const changeAmount =
    isKasbon || params.paymentMethod !== 'TUNAI'
      ? 0
      : Math.max(0, effectiveCash - totalAmount);

  const updatedTx: Transaction = {
    ...oldTx,
    createdAt: params.newCreatedAt ?? oldTx.createdAt,
    subtotal,
    discountAmount: safeDiscount,
    totalAmount,
    paymentMethod: params.paymentMethod,
    amountReceived: effectiveCash,
    changeAmount,
    customerId: params.customerId,
    customerName: resolvedCustomerName,
    notes: params.notes.trim(),
    status: nextStatus,
  };

  let nextId = db.nextId;
  const newItemEntities: TransactionItem[] = params.newLines.map((line) => ({
    id: nextId++,
    transactionId: params.transactionId,
    productId: line.product.id,
    productName: line.product.name,
    unitName: line.unit.unitName,
    conversionFactor: line.unit.conversionFactor,
    unitPrice: line.unit.price,
    unitPurchasePrice: computeUnitPurchasePrice(line.product, line.unit),
    quantity: line.quantity,
    lineTotal: line.unit.price * line.quantity,
  }));

  if (updatedTx.status !== 'VOIDED') {
    for (const line of params.newLines) {
      const deduct = line.quantity * Math.max(1, line.unit.conversionFactor);
      stockDeltaMap.set(line.product.id, (stockDeltaMap.get(line.product.id) ?? 0) - deduct);
    }
  }

  const nextProducts = db.products.map((p) => {
    const delta = stockDeltaMap.get(p.id);
    if (!delta) return p;
    return { ...p, stock: Math.max(0, p.stock + delta), updatedAt: now };
  });

  const actorLabel = USER_ROLE_META[params.actorRole].label;
  const notification: AdminNotification = {
    id: nextId++,
    eventType: 'EDIT_TRANSACTION',
    title: `Transaksi Diedit (${actorLabel})`,
    message: `Nota ${oldTx.receiptNumber} diperbarui dari ${formatRupiah(oldTx.totalAmount)} menjadi ${formatRupiah(totalAmount)} (${params.newLines.length} jenis barang).`,
    actorRole: params.actorRole,
    createdAt: now,
    isRead: false,
  };

  return {
    result: { transaction: updatedTx, items: newItemEntities },
    db: {
      ...db,
      nextId,
      customers: nextCustomers,
      products: nextProducts,
      transactions: db.transactions.map((t) =>
        t.id === params.transactionId ? updatedTx : t
      ),
      transactionItems: [
        ...db.transactionItems.filter((i) => i.transactionId !== params.transactionId),
        ...newItemEntities,
      ],
      adminNotifications: [notification, ...db.adminNotifications],
    },
  };
}

export function dbVoidTransaction(
  db: AdimbaDbState,
  transactionId: number,
  actorRole: UserRole
): AdimbaDbState {
  const existing = db.transactions.find((t) => t.id === transactionId);
  if (!existing || existing.status === 'VOIDED') return db;

  const items = db.transactionItems.filter((i) => i.transactionId === transactionId);
  const now = Date.now();

  let nextCustomers = db.customers;
  if (existing.status === 'UNPAID' && existing.customerId != null) {
    nextCustomers = nextCustomers.map((c) =>
      c.id === existing.customerId
        ? { ...c, kasbonBalance: Math.max(0, c.kasbonBalance - existing.totalAmount), updatedAt: now }
        : c
    );
  }

  const restoreMap = new Map<number, number>();
  for (const item of items) {
    const qty = item.quantity * Math.max(1, item.conversionFactor);
    restoreMap.set(item.productId, (restoreMap.get(item.productId) ?? 0) + qty);
  }

  const nextProducts = db.products.map((p) => {
    const restore = restoreMap.get(p.id);
    if (!restore) return p;
    return { ...p, stock: p.stock + restore, updatedAt: now };
  });

  const actorLabel = USER_ROLE_META[actorRole].label;
  let nextId = db.nextId;
  const notification: AdminNotification = {
    id: nextId++,
    eventType: 'VOID_BY_KASIR',
    title: `Pembatalan Transaksi oleh ${actorLabel}`,
    message: `Nota ${existing.receiptNumber} (${formatRupiah(existing.totalAmount)}) dibatalkan oleh ${actorLabel}. Stok otomatis dikembalikan.`,
    actorRole,
    createdAt: now,
    isRead: false,
  };

  return {
    ...db,
    nextId,
    customers: nextCustomers,
    products: nextProducts,
    transactions: db.transactions.map((t) =>
      t.id === transactionId ? { ...t, status: 'VOIDED' } : t
    ),
    adminNotifications: [notification, ...db.adminNotifications],
  };
}

export function dbDeleteTransaction(
  db: AdimbaDbState,
  transactionId: number,
  actorRole: UserRole
): AdimbaDbState {
  const existing = db.transactions.find((t) => t.id === transactionId);
  if (!existing) return db;

  const items = db.transactionItems.filter((i) => i.transactionId === transactionId);
  const now = Date.now();

  let nextProducts = db.products;
  if (existing.status !== 'VOIDED') {
    const restoreMap = new Map<number, number>();
    for (const item of items) {
      const qty = item.quantity * Math.max(1, item.conversionFactor);
      restoreMap.set(item.productId, (restoreMap.get(item.productId) ?? 0) + qty);
    }
    nextProducts = db.products.map((p) => {
      const restore = restoreMap.get(p.id);
      if (!restore) return p;
      return { ...p, stock: p.stock + restore, updatedAt: now };
    });
  }

  let nextCustomers = db.customers;
  if (existing.status === 'UNPAID' && existing.customerId != null) {
    nextCustomers = nextCustomers.map((c) =>
      c.id === existing.customerId
        ? { ...c, kasbonBalance: Math.max(0, c.kasbonBalance - existing.totalAmount), updatedAt: now }
        : c
    );
  }

  const actorLabel = USER_ROLE_META[actorRole].label;
  let nextId = db.nextId;
  const notification: AdminNotification = {
    id: nextId++,
    eventType: 'DELETE_TRANSACTION',
    title: `Riwayat Transaksi Dihapus (${actorLabel})`,
    message: `Nota ${existing.receiptNumber} senilai ${formatRupiah(existing.totalAmount)} telah dihapus dari riwayat.`,
    actorRole,
    createdAt: now,
    isRead: false,
  };

  return {
    ...db,
    nextId,
    customers: nextCustomers,
    products: nextProducts,
    transactions: db.transactions.filter((t) => t.id !== transactionId),
    transactionItems: db.transactionItems.filter((i) => i.transactionId !== transactionId),
    adminNotifications: [notification, ...db.adminNotifications],
  };
}

export function dbCreatePurchase(
  db: AdimbaDbState,
  params: {
    supplierName: string;
    createdAt: number;
    notes: string;
    lines: PurchaseLineInput[];
    invoiceImagePath: string;
    actorRole: UserRole;
  }
): { db: AdimbaDbState; result: PurchaseWithItems } {
  if (params.lines.length === 0) {
    throw new Error('Pilih minimal 1 barang untuk restock');
  }

  const dayStart = startOfDayMillis(params.createdAt);
  const seq = db.purchases.filter((p) => p.createdAt >= dayStart).length + 1;
  const dateCode = formatReceiptDateCode(params.createdAt);
  const purchaseNumber = `PO-${dateCode}-${String(seq).padStart(4, '0')}`;
  const totalAmount = params.lines.reduce(
    (acc, l) => acc + Math.max(0, l.unitCost) * Math.max(1, l.quantity),
    0
  );

  let nextId = db.nextId;
  const purchaseId = nextId++;
  const purchase: Purchase = {
    id: purchaseId,
    purchaseNumber,
    supplierName: params.supplierName.trim() || 'Supplier Umum',
    totalAmount,
    notes: params.notes.trim(),
    invoiceImagePath: params.invoiceImagePath.trim(),
    createdAt: params.createdAt,
    actorRole: params.actorRole,
  };

  const itemEntities: PurchaseItem[] = params.lines.map((line) => {
    const qty = Math.max(1, Math.trunc(line.quantity));
    const unitCost = Math.max(0, Math.trunc(line.unitCost));
    return {
      id: nextId++,
      purchaseId,
      productId: line.product.id,
      productName: line.product.name,
      unitName: line.unitName.trim(),
      conversionFactor: Math.max(1, Math.trunc(line.conversionFactor)),
      unitCost,
      quantity: qty,
      lineTotal: unitCost * qty,
    };
  });

  const addMap = new Map<number, number>();
  for (const line of params.lines) {
    const added = Math.max(1, Math.trunc(line.quantity)) * Math.max(1, Math.trunc(line.conversionFactor));
    addMap.set(line.product.id, (addMap.get(line.product.id) ?? 0) + added);
  }

  const now = Date.now();
  const nextProducts = db.products.map((p) => {
    const add = addMap.get(p.id);
    if (!add) return p;
    return { ...p, stock: p.stock + add, updatedAt: now };
  });

  return {
    result: { purchase, items: itemEntities },
    db: {
      ...db,
      nextId,
      products: nextProducts,
      purchases: [...db.purchases, purchase],
      purchaseItems: [...db.purchaseItems, ...itemEntities],
    },
  };
}

export function dbDeletePurchase(db: AdimbaDbState, purchaseId: number): AdimbaDbState {
  const existing = db.purchases.find((p) => p.id === purchaseId);
  if (!existing) return db;
  const items = db.purchaseItems.filter((i) => i.purchaseId === purchaseId);
  const now = Date.now();

  const revertMap = new Map<number, number>();
  for (const item of items) {
    const qty = item.quantity * Math.max(1, item.conversionFactor);
    revertMap.set(item.productId, (revertMap.get(item.productId) ?? 0) + qty);
  }

  const nextProducts = db.products.map((p) => {
    const revert = revertMap.get(p.id);
    if (!revert) return p;
    return { ...p, stock: Math.max(0, p.stock - revert), updatedAt: now };
  });

  return {
    ...db,
    products: nextProducts,
    purchases: db.purchases.filter((p) => p.id !== purchaseId),
    purchaseItems: db.purchaseItems.filter((i) => i.purchaseId !== purchaseId),
  };
}

export function dbSeedStarterCatalog(db: AdimbaDbState): { db: AdimbaDbState; count: number } {
  if (db.products.some((p) => p.isActive)) {
    return { db, count: 0 };
  }

  const starter: {
    name: string;
    sku: string;
    category: string;
    purchasePrice: number;
    stock: number;
    minStock: number;
    colorTagIndex: number;
    units: ProductUnitInput[];
  }[] = [
    {
      name: 'Beras Pandan Wangi Premium 5 Kg',
      sku: 'SMB-001',
      category: 'Sembako',
      purchasePrice: 64000,
      stock: 45,
      minStock: 10,
      colorTagIndex: 0,
      units: [
        { unitName: 'Sak 5 Kg', price: 74000, purchasePrice: 64000, conversionFactor: 1 },
        { unitName: 'Karung 25 Kg', price: 355000, purchasePrice: 315000, conversionFactor: 5 },
      ],
    },
    {
      name: 'Minyak Goreng Sawit Refill 2 Liter',
      sku: 'SMB-002',
      category: 'Sembako',
      purchasePrice: 31000,
      stock: 60,
      minStock: 12,
      colorTagIndex: 0,
      units: [
        { unitName: 'Pouch 2L', price: 36000, purchasePrice: 31000, conversionFactor: 1 },
        { unitName: 'Dus 6 Pouch', price: 210000, purchasePrice: 183000, conversionFactor: 6 },
      ],
    },
    {
      name: 'Gula Pasir Kristal Putih 1 Kg',
      sku: 'SMB-003',
      category: 'Sembako',
      purchasePrice: 15000,
      stock: 8,
      minStock: 10,
      colorTagIndex: 0,
      units: [
        { unitName: 'Bungkus 1 Kg', price: 17500, purchasePrice: 15000, conversionFactor: 1 },
        { unitName: 'Bal 10 Kg', price: 168000, purchasePrice: 147000, conversionFactor: 10 },
      ],
    },
    {
      name: 'Air Mineral Pegunungan 600 ml',
      sku: 'MNM-001',
      category: 'Minuman',
      purchasePrice: 2800,
      stock: 120,
      minStock: 24,
      colorTagIndex: 2,
      units: [
        { unitName: 'Botol', price: 4000, purchasePrice: 2800, conversionFactor: 1 },
        { unitName: 'Pack 6', price: 22000, purchasePrice: 16000, conversionFactor: 6 },
        { unitName: 'Dus 24', price: 82000, purchasePrice: 62000, conversionFactor: 24 },
      ],
    },
    {
      name: 'Susu UHT Full Cream Keluarga 1 L',
      sku: 'MNM-002',
      category: 'Minuman',
      purchasePrice: 17500,
      stock: 48,
      minStock: 12,
      colorTagIndex: 2,
      units: [
        { unitName: 'Kotak 1 L', price: 21000, purchasePrice: 17500, conversionFactor: 1 },
        { unitName: 'Dus 12 Kotak', price: 240000, purchasePrice: 204000, conversionFactor: 12 },
      ],
    },
    {
      name: 'Deterjen Cair Konsentrat 750 ml',
      sku: 'RTG-001',
      category: 'Kebutuhan',
      purchasePrice: 15500,
      stock: 4,
      minStock: 6,
      colorTagIndex: 3,
      units: [
        { unitName: 'Pouch', price: 19500, purchasePrice: 15500, conversionFactor: 1 },
        { unitName: 'Karton 12', price: 222000, purchasePrice: 180000, conversionFactor: 12 },
      ],
    },
    {
      name: 'Biskuit Mentega Kaleng 300 g',
      sku: 'SNK-001',
      category: 'Snack',
      purchasePrice: 22500,
      stock: 30,
      minStock: 6,
      colorTagIndex: 1,
      units: [
        { unitName: 'Kaleng', price: 28000, purchasePrice: 22500, conversionFactor: 1 },
        { unitName: 'Karton 6', price: 160000, purchasePrice: 132000, conversionFactor: 6 },
      ],
    },
    {
      name: 'Teh Celup Wangi Kotak Isi 25',
      sku: 'MNM-003',
      category: 'Minuman',
      purchasePrice: 7500,
      stock: 75,
      minStock: 15,
      colorTagIndex: 2,
      units: [
        { unitName: 'Kotak', price: 9500, purchasePrice: 7500, conversionFactor: 1 },
        { unitName: 'Slop 5', price: 45000, purchasePrice: 36500, conversionFactor: 5 },
        { unitName: 'Karton 20', price: 175000, purchasePrice: 142000, conversionFactor: 20 },
      ],
    },
  ];

  let state = db;
  for (const item of starter) {
    state = dbSaveProductWithUnits(state, {
      existingId: null,
      name: item.name,
      sku: item.sku,
      category: item.category,
      purchasePrice: item.purchasePrice,
      stock: item.stock,
      minStock: item.minStock,
      imagePath: '',
      colorTagIndex: item.colorTagIndex,
      units: item.units,
      stockScale: 1,
    }).db;
  }

  return { db: state, count: starter.length };
}

export function dbSeedStarterCustomers(db: AdimbaDbState): { db: AdimbaDbState; count: number } {
  if (db.customers.length > 0) return { db, count: 0 };
  const now = Date.now();
  let nextId = db.nextId;
  const seeded: Customer[] = [
    {
      id: nextId++,
      name: 'Ibu Siti Aminah',
      phone: '0812-3456-7890',
      address: 'Jl. Melati No. 4',
      kasbonBalance: 0,
      notes: 'Pelanggan tetap sembako',
      createdAt: now,
      updatedAt: now,
    },
    {
      id: nextId++,
      name: 'Pak Hendra Warung',
      phone: '0856-9876-5432',
      address: 'Gg. Kamboja RT 02',
      kasbonBalance: 0,
      notes: 'Belanja grosir mingguan',
      createdAt: now,
      updatedAt: now,
    },
  ];
  return {
    count: seeded.length,
    db: { ...db, nextId, customers: seeded },
  };
}

export function dbSaveStoreProfile(
  db: AdimbaDbState,
  profile: StoreProfile
): AdimbaDbState {
  const clean: StoreProfile = {
    ...profile,
    id: 1,
    storeName: profile.storeName.trim() || 'ADIMBA Retail',
    storeAddress: profile.storeAddress.trim(),
    storePhone: profile.storePhone.trim(),
    receiptFooter: profile.receiptFooter.trim() || 'Terima kasih telah berbelanja!',
    receiptPrefix:
      profile.receiptPrefix.trim().toUpperCase().slice(0, 5) || 'ADM',
    themeMode: (profile.themeMode || 'SYSTEM') as AppThemeMode,
    activeRole: profile.activeRole || 'ADMIN',
    activeUserName: profile.activeUserName.trim() || 'Admin',
    adminUsername: profile.adminUsername.trim() || 'admin',
    adminPin: profile.adminPin.trim(),
    kasirUsername: profile.kasirUsername.trim() || 'kasir',
    kasirPin: profile.kasirPin.trim(),
    soUsername: profile.soUsername.trim() || 'so',
    soPin: profile.soPin.trim(),
  };
  return { ...db, storeProfile: clean };
}

export function dbAddPastNotification(
  db: AdimbaDbState,
  result: TransactionWithItems,
  createdAt: number,
  actorRole: UserRole
): AdimbaDbState {
  let nextId = db.nextId;
  const actorLabel = USER_ROLE_META[actorRole].label;
  const notification: AdminNotification = {
    id: nextId++,
    eventType: 'ADD_PAST_TRANSACTION',
    title: `Transaksi Lampau Ditambahkan (${actorLabel})`,
    message: `Nota ${result.transaction.receiptNumber} (${formatRupiah(result.transaction.totalAmount)}) ditambahkan untuk tanggal ${formatDateTime(createdAt)}.`,
    actorRole,
    createdAt: Date.now(),
    isRead: false,
  };
  return {
    ...db,
    nextId,
    adminNotifications: [notification, ...db.adminNotifications],
  };
}
