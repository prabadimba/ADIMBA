import * as XLSX from 'xlsx';
import {
  ImportedProductRow,
  ProductUnitInput,
  ProductWithUnits,
  UnitConversionDraft,
} from '../types/pos';
import { resolveConversionsRelativeToDefault } from './unitConversion';
import { formatFileStamp } from './currency';

const EXCEL_HEADERS = [
  'SKU',
  'Nama Barang',
  'Kategori',
  'Warna Kategori (0-11)',
  'Stok Dasar',
  'Stok Minimal',
  'Status Stok',
  'Satuan 1 (Default)',
  'Harga Beli 1',
  'Harga Jual 1',
  'Konversi 1',
  'Satuan 2',
  'Harga Beli 2',
  'Harga Jual 2',
  'Konversi 2',
  'Satuan 3',
  'Harga Beli 3',
  'Harga Jual 3',
  'Konversi 3',
  'Nilai Stok (Rp)',
];

function numberCellForScaledValue(rawValue: number, scale: number): number {
  const safeScale = Math.max(1, scale);
  if (safeScale === 1 || rawValue % safeScale === 0) {
    return Math.trunc(rawValue / safeScale);
  }
  return Number((rawValue / safeScale).toFixed(4));
}

function ratioCellRelativeToScale(conversionFactor: number, scale: number): number {
  const safeScale = Math.max(1, scale);
  const safeFactor = Math.max(1, conversionFactor);
  if (safeFactor % safeScale === 0) {
    return Math.trunc(safeFactor / safeScale);
  }
  return Number((safeFactor / safeScale).toFixed(4));
}

export function exportProductsToXlsx(
  products: ProductWithUnits[],
  categoryColors: Record<string, number>
): void {
  const rows: (string | number)[][] = [EXCEL_HEADERS];

  for (const item of products) {
    const p = item.product;
    const scale = Math.max(1, p.stockScale);
    const units = item.units;
    const catColor = categoryColors[p.category.toLowerCase()] ?? p.colorTagIndex;
    const stockStatus =
      p.stock <= 0 ? 'HABIS' : p.stock <= p.minStock ? 'MENIPIS' : 'AMAN';
    const u1 = units[0];
    const u2 = units[1];
    const u3 = units[2];
    const defaultUnitStockValue = Math.round((p.stock / scale) * (u1?.price ?? p.price));

    rows.push([
      p.sku,
      p.name,
      p.category,
      catColor,
      numberCellForScaledValue(p.stock, scale),
      numberCellForScaledValue(p.minStock, scale),
      stockStatus,
      u1?.unitName ?? 'Pcs',
      u1 ? Math.max(0, u1.purchasePrice) : Math.max(0, p.purchasePrice),
      u1?.price ?? p.price,
      1,
      u2?.unitName ?? '',
      u2 ? Math.max(0, u2.purchasePrice) : '',
      u2 ? u2.price : '',
      u2 ? ratioCellRelativeToScale(u2.conversionFactor, scale) : '',
      u3?.unitName ?? '',
      u3 ? Math.max(0, u3.purchasePrice) : '',
      u3 ? u3.price : '',
      u3 ? ratioCellRelativeToScale(u3.conversionFactor, scale) : '',
      defaultUnitStockValue,
    ]);
  }

  const ws = XLSX.utils.aoa_to_sheet(rows);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, 'Audit_Produk_ADIMBA');
  XLSX.writeFile(wb, `ADIMBA_Produk_${formatFileStamp()}.xlsx`);
}

interface ParsedExcelUnit {
  unitName: string;
  purchasePrice: number;
  price: number;
  draft: UnitConversionDraft;
}

function parseConversionDraft(
  rawFactorInput: string,
  forceDefaultBase: boolean
): UnitConversionDraft {
  if (forceDefaultBase) {
    return { value: 1, referenceIndex: -1, isInverted: false };
  }

  const rawFactorStr = rawFactorInput.trim().replace(',', '.');
  if (rawFactorStr.includes('/')) {
    const parts = rawFactorStr.split('/');
    const num = parseInt(parts[0] ?? '1', 10) || 1;
    const den = parseInt(parts[1] ?? '1', 10) || 1;
    if (num <= 1 && den > 1) {
      return { value: den, referenceIndex: 0, isInverted: true };
    }
    return {
      value: Math.max(1, Math.trunc(num / Math.max(1, den))),
      referenceIndex: 0,
      isInverted: false,
    };
  }

  const numeric = parseFloat(rawFactorStr);
  if (Number.isFinite(numeric) && numeric > 0 && numeric < 1) {
    const inv = Math.max(1, Math.round(1 / numeric));
    return { value: inv, referenceIndex: 0, isInverted: true };
  }
  return {
    value: Math.max(1, Number.isFinite(numeric) ? Math.round(numeric) : 1),
    referenceIndex: 0,
    isInverted: false,
  };
}

function parseUnitBlock(
  cols: string[],
  startIndex: number,
  perUnitBuyCol: boolean,
  forceDefaultBase: boolean
): { unit: ParsedExcelUnit | null; invalidBuyPrice: boolean } {
  const unitName = (cols[startIndex] ?? '').trim();
  if (!unitName) return { unit: null, invalidBuyPrice: false };

  if (perUnitBuyCol) {
    const rawBuy = Number((cols[startIndex + 1] ?? '').toString().replace(',', '.'));
    const rawSell = Number((cols[startIndex + 2] ?? '').toString().replace(',', '.'));
    const purchasePrice = Number.isFinite(rawBuy) ? Math.trunc(rawBuy) : 0;
    const price = Number.isFinite(rawSell) ? Math.trunc(rawSell) : 0;
    if (price <= 0) return { unit: null, invalidBuyPrice: false };
    if (purchasePrice <= 0) return { unit: null, invalidBuyPrice: true };

    return {
      unit: {
        unitName,
        purchasePrice,
        price,
        draft: parseConversionDraft(cols[startIndex + 3] ?? '1', forceDefaultBase),
      },
      invalidBuyPrice: false,
    };
  }

  const rawSell = Number((cols[startIndex + 1] ?? '').toString().replace(',', '.'));
  const price = Number.isFinite(rawSell) ? Math.trunc(rawSell) : 0;
  if (price <= 0) return { unit: null, invalidBuyPrice: false };

  return {
    unit: {
      unitName,
      purchasePrice: 0,
      price,
      draft: parseConversionDraft(cols[startIndex + 2] ?? '1', forceDefaultBase),
    },
    invalidBuyPrice: false,
  };
}

export async function importProductsFromXlsxFile(
  file: File
): Promise<ImportedProductRow[]> {
  const buffer = await file.arrayBuffer();
  const wb = XLSX.read(buffer, { type: 'array' });
  const sheetName = wb.SheetNames[0];
  if (!sheetName) return [];
  const ws = wb.Sheets[sheetName];
  const table = XLSX.utils.sheet_to_json<unknown[]>(ws, {
    header: 1,
    defval: '',
  });
  if (table.length <= 1) return [];

  const headerRow = (table[0] ?? []).map((v) => String(v ?? '').toLowerCase());
  const isPerUnitBuyLayout =
    headerRow[8]?.includes('harga beli') ||
    headerRow.some((h) => h.includes('harga beli 1'));
  const hasLegacyPurchasePriceCol =
    !isPerUnitBuyLayout && (headerRow[7] ?? '').includes('harga beli');
  const unitStartOffset = hasLegacyPurchasePriceCol ? 8 : 7;
  const blockStride = isPerUnitBuyLayout ? 4 : 3;

  const results: ImportedProductRow[] = [];

  for (let r = 1; r < table.length; r++) {
    const cols = (table[r] ?? []).map((v) => String(v ?? ''));
    if (cols.every((c) => !c.trim())) continue;

    const sku = (cols[0] ?? '').trim();
    const name = (cols[1] ?? '').trim();
    if (!name) continue;

    const category = (cols[2] ?? 'Lainnya').trim() || 'Lainnya';
    const rawColor = parseFloat(cols[3] ?? '0');
    const colorIndex = Number.isFinite(rawColor)
      ? Math.max(0, Math.min(11, Math.trunc(rawColor)))
      : 0;

    const rawStockDouble = Math.max(
      0,
      parseFloat((cols[4] ?? '0').replace(',', '.')) || 0
    );
    const rawMinStockDouble = Math.max(
      0,
      parseFloat((cols[5] ?? '5').replace(',', '.')) || 5
    );

    const legacyPurchasePrice = hasLegacyPurchasePriceCol
      ? Math.max(0, Math.trunc(parseFloat(cols[7] ?? '0') || 0))
      : 0;

    const blockResults = [
      parseUnitBlock(cols, unitStartOffset, isPerUnitBuyLayout, true),
      parseUnitBlock(cols, unitStartOffset + blockStride, isPerUnitBuyLayout, false),
      parseUnitBlock(cols, unitStartOffset + blockStride * 2, isPerUnitBuyLayout, false),
    ];

    if (blockResults.some((b) => b.invalidBuyPrice)) {
      continue;
    }

    const parsedUnits = blockResults
      .map((b) => b.unit)
      .filter((t): t is ParsedExcelUnit => t !== null);

    if (parsedUnits.length === 0) continue;

    const normalized = resolveConversionsRelativeToDefault(
      parsedUnits.map((t) => t.draft)
    );

    const units: ProductUnitInput[] = parsedUnits.map((t, idx) => {
      const factor = normalized.unitFactors[idx] ?? 1;
      const resolvedBuy =
        t.purchasePrice > 0
          ? t.purchasePrice
          : legacyPurchasePrice > 0
            ? Math.max(
                1,
                Math.round((legacyPurchasePrice * factor) / Math.max(1, normalized.stockScale))
              )
            : 0;
      return {
        unitName: t.unitName,
        price: t.price,
        purchasePrice: resolvedBuy,
        conversionFactor: factor,
      };
    });

    if (units.some((u) => u.purchasePrice <= 0)) {
      continue;
    }

    const stock = Math.max(0, Math.round(rawStockDouble * normalized.stockScale));
    const minStock = Math.max(
      0,
      Math.round(rawMinStockDouble * normalized.stockScale)
    );

    results.push({
      sku,
      name,
      category,
      categoryColorIndex: colorIndex,
      purchasePrice: units[0].purchasePrice,
      stock,
      stockScale: normalized.stockScale,
      minStock,
      units,
    });
  }

  return results;
}
