package com.example.utils

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.model.ImportedProductRow
import com.example.data.model.ProductUnitInput
import com.example.data.model.ProductWithUnits
import com.example.data.model.UnitConversionDraft
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val EXCEL_HEADERS = listOf(
    "SKU",
    "Nama Barang",
    "Kategori",
    "Warna Kategori (0-11)",
    "Stok Dasar",
    "Stok Minimal",
    "Status Stok",
    "Satuan 1 (Default)",
    "Harga Beli 1",
    "Harga Jual 1",
    "Konversi 1",
    "Satuan 2",
    "Harga Beli 2",
    "Harga Jual 2",
    "Konversi 2",
    "Satuan 3",
    "Harga Beli 3",
    "Harga Jual 3",
    "Konversi 3",
    "Nilai Stok (Rp)",
)

private sealed interface CellVal {
    data class Text(val value: String) : CellVal
    data class Num(val value: Number) : CellVal
    data object Empty : CellVal
}

private fun cellForScaledValue(rawValue: Int, scale: Int): CellVal.Num {
    val safeScale = maxOf(1, scale)
    return if (safeScale == 1 || rawValue % safeScale == 0) {
        CellVal.Num(rawValue / safeScale)
    } else {
        val rounded = ((rawValue.toDouble() / safeScale.toDouble()) * 10000.0).roundToLong() / 10000.0
        CellVal.Num(rounded)
    }
}

private fun ratioCellRelativeToScale(conversionFactor: Int, scale: Int): CellVal.Num {
    val safeScale = maxOf(1, scale)
    val safeFactor = maxOf(1, conversionFactor)
    return if (safeFactor % safeScale == 0) {
        CellVal.Num(safeFactor / safeScale)
    } else {
        val rounded = ((safeFactor.toDouble() / safeScale.toDouble()) * 10000.0).roundToLong() / 10000.0
        CellVal.Num(rounded)
    }
}

private fun colIndexToLetter(index: Int): String {
    var idx = index
    val sb = StringBuilder()
    while (idx >= 0) {
        sb.append(('A'.code + (idx % 26)).toChar())
        idx = (idx / 26) - 1
    }
    return sb.reverse().toString()
}

private fun letterToColIndex(cellRef: String): Int {
    var col = 0
    for (ch in cellRef) {
        if (ch in 'A'..'Z') {
            col = col * 26 + (ch.code - 'A'.code + 1)
        } else if (ch in 'a'..'z') {
            col = col * 26 + (ch.code - 'a'.code + 1)
        } else {
            break
        }
    }
    return (col - 1).coerceAtLeast(0)
}

private fun escapeXml(input: String): String = buildString(input.length) {
    for (ch in input) {
        when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> {
                val code = ch.code
                if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                    append(ch)
                }
            }
        }
    }
}

fun exportProductsToXlsxStream(
    outputStream: OutputStream,
    products: List<ProductWithUnits>,
    categoryColors: Map<String, Int>,
) {
    val rows = ArrayList<List<CellVal>>(products.size + 1)
    rows.add(EXCEL_HEADERS.map { CellVal.Text(it) })

    for (item in products) {
        val p = item.product
        val scale = maxOf(1, p.stockScale)
        val units = item.units
        val catColor = categoryColors[p.category.lowercase()] ?: p.colorTagIndex
        val stockStatus = when {
            p.stock <= 0 -> "HABIS"
            p.stock <= p.minStock -> "MENIPIS"
            else -> "AMAN"
        }
        val u1 = units.getOrNull(0)
        val u2 = units.getOrNull(1)
        val u3 = units.getOrNull(2)
        val defaultUnitStockValue = ((p.stock.toDouble() / scale.toDouble()) * (u1?.price ?: p.price).toDouble()).roundToLong()

        rows.add(
            listOf(
                CellVal.Text(p.sku),
                CellVal.Text(p.name),
                CellVal.Text(p.category),
                CellVal.Num(catColor),
                cellForScaledValue(p.stock, scale),
                cellForScaledValue(p.minStock, scale),
                CellVal.Text(stockStatus),
                CellVal.Text(u1?.unitName ?: "Pcs"),
                CellVal.Num(maxOf(0L, u1?.purchasePrice ?: p.purchasePrice)),
                CellVal.Num(u1?.price ?: p.price),
                CellVal.Num(1),
                u2?.let { CellVal.Text(it.unitName) } ?: CellVal.Empty,
                u2?.let { CellVal.Num(maxOf(0L, it.purchasePrice)) } ?: CellVal.Empty,
                u2?.let { CellVal.Num(it.price) } ?: CellVal.Empty,
                u2?.let { ratioCellRelativeToScale(it.conversionFactor, scale) } ?: CellVal.Empty,
                u3?.let { CellVal.Text(it.unitName) } ?: CellVal.Empty,
                u3?.let { CellVal.Num(maxOf(0L, it.purchasePrice)) } ?: CellVal.Empty,
                u3?.let { CellVal.Num(it.price) } ?: CellVal.Empty,
                u3?.let { ratioCellRelativeToScale(it.conversionFactor, scale) } ?: CellVal.Empty,
                CellVal.Num(defaultUnitStockValue),
            )
        )
    }

    val sheetXml = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, rowCells ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            rowCells.forEachIndexed { cIdx, cell ->
                val ref = "${colIndexToLetter(cIdx)}$rowNum"
                when (cell) {
                    is CellVal.Text -> {
                        append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is CellVal.Num -> {
                        append("""<c r="$ref" t="n"><v>${cell.value}</v></c>""")
                    }
                    CellVal.Empty -> Unit
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""".trimIndent()

    val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".trimIndent()

    val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Audit_Produk_ADIMBA" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>""".trimIndent()

    val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""".trimIndent()

    ZipOutputStream(outputStream).use { zip ->
        fun writeEntry(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
        writeEntry("[Content_Types].xml", contentTypesXml)
        writeEntry("_rels/.rels", rootRelsXml)
        writeEntry("xl/workbook.xml", workbookXml)
        writeEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
        writeEntry("xl/worksheets/sheet1.xml", sheetXml)
    }
}

private data class ParsedExcelUnit(
    val unitName: String,
    val purchasePrice: Long,
    val price: Long,
    val draft: UnitConversionDraft,
)

private data class UnitBlockResult(
    val unit: ParsedExcelUnit?,
    val invalidBuyPrice: Boolean,
)

private fun parseConversionDraft(
    rawFactorInput: String,
    forceDefaultBase: Boolean,
): UnitConversionDraft {
    if (forceDefaultBase) {
        return UnitConversionDraft(value = 1, referenceIndex = -1, isInverted = false)
    }

    val rawFactorStr = rawFactorInput.trim().replace(',', '.')
    if (rawFactorStr.contains('/')) {
        val parts = rawFactorStr.split('/')
        val num = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 1
        val den = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 1
        if (num <= 1 && den > 1) {
            return UnitConversionDraft(value = den, referenceIndex = 0, isInverted = true)
        }
        return UnitConversionDraft(
            value = maxOf(1, num / maxOf(1, den)),
            referenceIndex = 0,
            isInverted = false,
        )
    }

    val numeric = rawFactorStr.toDoubleOrNull()
    if (numeric != null && numeric > 0.0 && numeric < 1.0) {
        val inv = maxOf(1, (1.0 / numeric).roundToInt())
        return UnitConversionDraft(value = inv, referenceIndex = 0, isInverted = true)
    }
    return UnitConversionDraft(
        value = maxOf(1, numeric?.roundToInt() ?: 1),
        referenceIndex = 0,
        isInverted = false,
    )
}

private fun parseUnitBlock(
    cols: List<String>,
    startIndex: Int,
    perUnitBuyCol: Boolean,
    forceDefaultBase: Boolean,
): UnitBlockResult {
    val unitName = cols.getOrNull(startIndex)?.trim() ?: ""
    if (unitName.isEmpty()) return UnitBlockResult(null, invalidBuyPrice = false)

    if (perUnitBuyCol) {
        val rawBuy = cols.getOrNull(startIndex + 1)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val rawSell = cols.getOrNull(startIndex + 2)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val purchasePrice = rawBuy.toLong()
        val price = rawSell.toLong()
        if (price <= 0L) return UnitBlockResult(null, invalidBuyPrice = false)
        if (purchasePrice <= 0L) return UnitBlockResult(null, invalidBuyPrice = true)

        return UnitBlockResult(
            unit = ParsedExcelUnit(
                unitName = unitName,
                purchasePrice = purchasePrice,
                price = price,
                draft = parseConversionDraft(cols.getOrNull(startIndex + 3) ?: "1", forceDefaultBase),
            ),
            invalidBuyPrice = false,
        )
    }

    val rawSell = cols.getOrNull(startIndex + 1)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
    val price = rawSell.toLong()
    if (price <= 0L) return UnitBlockResult(null, invalidBuyPrice = false)

    return UnitBlockResult(
        unit = ParsedExcelUnit(
            unitName = unitName,
            purchasePrice = 0L,
            price = price,
            draft = parseConversionDraft(cols.getOrNull(startIndex + 2) ?: "1", forceDefaultBase),
        ),
        invalidBuyPrice = false,
    )
}

private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
    val list = ArrayList<String>()
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
    var event = parser.eventType
    var inSi = false
    val sb = StringBuilder()
    var inT = false
    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> {
                if (parser.name == "si") {
                    inSi = true
                    sb.clear()
                } else if (inSi && parser.name == "t") {
                    inT = true
                }
            }
            XmlPullParser.TEXT -> {
                if (inSi && inT) sb.append(parser.text)
            }
            XmlPullParser.END_TAG -> {
                if (parser.name == "t") {
                    inT = false
                } else if (parser.name == "si") {
                    list.add(sb.toString())
                    inSi = false
                }
            }
        }
        event = parser.next()
    }
    return list
}

private fun parseWorksheetRowsXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val rows = ArrayList<List<String>>()
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

    var event = parser.eventType
    var currentRow: MutableMap<Int, String>? = null
    var currentColIdx = 0
    var currentType = ""
    var inValue = false
    var inInlineText = false
    val textBuf = StringBuilder()

    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> when (parser.name) {
                "row" -> currentRow = HashMap()
                "c" -> {
                    val ref = parser.getAttributeValue(null, "r") ?: ""
                    currentColIdx = if (ref.isNotEmpty()) letterToColIndex(ref) else (currentRow?.size ?: 0)
                    currentType = parser.getAttributeValue(null, "t") ?: ""
                    textBuf.clear()
                }
                "v" -> {
                    inValue = true
                    textBuf.clear()
                }
                "t" -> {
                    if (currentType == "inlineStr") {
                        inInlineText = true
                    }
                }
            }
            XmlPullParser.TEXT -> {
                if (inValue || inInlineText) {
                    textBuf.append(parser.text)
                }
            }
            XmlPullParser.END_TAG -> when (parser.name) {
                "v" -> inValue = false
                "t" -> inInlineText = false
                "c" -> {
                    val raw = textBuf.toString()
                    val resolved = when (currentType) {
                        "s" -> {
                            val idx = raw.trim().toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                        }
                        else -> raw
                    }
                    currentRow?.set(currentColIdx, resolved)
                }
                "row" -> {
                    val map = currentRow
                    if (map != null && map.isNotEmpty()) {
                        val maxCol = map.keys.maxOrNull() ?: 0
                        val rowList = List(maxCol + 1) { idx -> map[idx] ?: "" }
                        rows.add(rowList)
                    }
                    currentRow = null
                }
            }
        }
        event = parser.next()
    }
    return rows
}

fun importProductsFromXlsxUri(context: Context, uri: Uri): List<ImportedProductRow> {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Tidak dapat membuka file Excel")
    return input.use { importProductsFromXlsxStream(it) }
}

fun importProductsFromXlsxStream(inputStream: InputStream): List<ImportedProductRow> {
    var sharedStringsBytes: ByteArray? = null
    var firstSheetBytes: ByteArray? = null
    var fallbackSheetBytes: ByteArray? = null

    ZipInputStream(inputStream).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val name = entry.name
            if (name == "xl/sharedStrings.xml") {
                sharedStringsBytes = zip.readBytes()
            } else if (name == "xl/worksheets/sheet1.xml") {
                firstSheetBytes = zip.readBytes()
            } else if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") && fallbackSheetBytes == null) {
                fallbackSheetBytes = zip.readBytes()
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }

    val sheetBytes = firstSheetBytes ?: fallbackSheetBytes ?: return emptyList()
    val sharedStrings = sharedStringsBytes?.let { parseSharedStringsXml(it) } ?: emptyList()
    val table = parseWorksheetRowsXml(sheetBytes, sharedStrings)
    if (table.size <= 1) return emptyList()

    val headerRow = table[0].map { it.lowercase() }
    val isPerUnitBuyLayout =
        (headerRow.getOrNull(8)?.contains("harga beli") == true) ||
            headerRow.any { it.contains("harga beli 1") }
    val hasLegacyPurchasePriceCol =
        !isPerUnitBuyLayout && (headerRow.getOrNull(7)?.contains("harga beli") == true)
    val unitStartOffset = if (hasLegacyPurchasePriceCol) 8 else 7
    val blockStride = if (isPerUnitBuyLayout) 4 else 3

    val results = ArrayList<ImportedProductRow>()

    for (r in 1 until table.size) {
        val cols = table[r]
        if (cols.all { it.isBlank() }) continue

        val sku = cols.getOrNull(0)?.trim() ?: ""
        val name = cols.getOrNull(1)?.trim() ?: ""
        if (name.isEmpty()) continue

        val category = (cols.getOrNull(2)?.trim() ?: "").ifEmpty { "Lainnya" }
        val rawColor = cols.getOrNull(3)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val colorIndex = rawColor.toInt().coerceIn(0, 11)

        val rawStockDouble = maxOf(
            0.0,
            cols.getOrNull(4)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0,
        )
        val rawMinStockDouble = maxOf(
            0.0,
            cols.getOrNull(5)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 5.0,
        )

        val legacyPurchasePrice = if (hasLegacyPurchasePriceCol) {
            maxOf(0L, cols.getOrNull(7)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.toLong() ?: 0L)
        } else {
            0L
        }

        val blockResults = listOf(
            parseUnitBlock(cols, unitStartOffset, isPerUnitBuyLayout, forceDefaultBase = true),
            parseUnitBlock(cols, unitStartOffset + blockStride, isPerUnitBuyLayout, forceDefaultBase = false),
            parseUnitBlock(cols, unitStartOffset + blockStride * 2, isPerUnitBuyLayout, forceDefaultBase = false),
        )

        if (blockResults.any { it.invalidBuyPrice }) continue

        val parsedUnits = blockResults.mapNotNull { it.unit }
        if (parsedUnits.isEmpty()) continue

        val normalized = resolveConversionsRelativeToDefault(parsedUnits.map { it.draft })

        val units = parsedUnits.mapIndexed { idx, t ->
            val factor = normalized.unitFactors.getOrNull(idx) ?: 1
            val resolvedBuy = when {
                t.purchasePrice > 0L -> t.purchasePrice
                legacyPurchasePrice > 0L -> maxOf(
                    1L,
                    ((legacyPurchasePrice.toDouble() * factor.toDouble()) / maxOf(1, normalized.stockScale).toDouble()).roundToLong()
                )
                else -> 0L
            }
            ProductUnitInput(
                unitName = t.unitName,
                price = t.price,
                purchasePrice = resolvedBuy,
                conversionFactor = factor,
            )
        }

        if (units.any { it.purchasePrice <= 0L }) continue

        val stock = maxOf(0, (rawStockDouble * normalized.stockScale.toDouble()).roundToInt())
        val minStock = maxOf(0, (rawMinStockDouble * normalized.stockScale.toDouble()).roundToInt())

        results.add(
            ImportedProductRow(
                sku = sku,
                name = name,
                category = category,
                categoryColorIndex = colorIndex,
                purchasePrice = units[0].purchasePrice,
                stock = stock,
                stockScale = normalized.stockScale,
                minStock = minStock,
                units = units,
            )
        )
    }

    return results
}
