package com.example.util

import android.util.Xml
import com.example.data.local.entity.ProductWithUnits
import com.example.data.repository.ImportedProductRow
import com.example.data.repository.ProductUnitInput
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ProductExcelHelper {

    private val headers = listOf(
        "SKU",
        "Nama Barang",
        "Kategori",
        "Warna Kategori (0-11)",
        "Stok Dasar",
        "Stok Minimal",
        "Status Stok",
        "Harga Beli",
        "Satuan 1 (Default)",
        "Harga 1",
        "Konversi 1",
        "Satuan 2",
        "Harga 2",
        "Konversi 2",
        "Satuan 3",
        "Harga 3",
        "Konversi 3",
        "Nilai Stok (Rp)"
    )

    fun exportProductsToXlsx(
        products: List<ProductWithUnits>,
        categoryColors: Map<String, Int>,
        outputStream: OutputStream
    ) {
        val rows = mutableListOf<List<ExcelCell>>()
        rows.add(headers.map { ExcelCell.Text(it) })

        products.forEach { item ->
            val p = item.product
            val scale = p.stockScale.coerceAtLeast(1)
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
            val defaultUnitStockValue = kotlin.math.round(
                (p.stock.toDouble() / scale.toDouble()) * (u1?.price ?: p.price)
            ).toLong()

            rows.add(
                listOf(
                    ExcelCell.Text(p.sku),
                    ExcelCell.Text(p.name),
                    ExcelCell.Text(p.category),
                    ExcelCell.Num(catColor.toLong()),
                    numberCellForScaledValue(p.stock, scale),
                    numberCellForScaledValue(p.minStock, scale),
                    ExcelCell.Text(stockStatus),
                    ExcelCell.Num(p.purchasePrice.coerceAtLeast(0L)),
                    ExcelCell.Text(u1?.unitName ?: "Pcs"),
                    ExcelCell.Num(u1?.price ?: p.price),
                    ExcelCell.Num(1L),
                    ExcelCell.Text(u2?.unitName ?: ""),
                    if (u2 != null) ExcelCell.Num(u2.price) else ExcelCell.Text(""),
                    if (u2 != null) ratioCellRelativeToScale(u2.conversionFactor, scale) else ExcelCell.Text(""),
                    ExcelCell.Text(u3?.unitName ?: ""),
                    if (u3 != null) ExcelCell.Num(u3.price) else ExcelCell.Text(""),
                    if (u3 != null) ratioCellRelativeToScale(u3.conversionFactor, scale) else ExcelCell.Text(""),
                    ExcelCell.Num(defaultUnitStockValue)
                )
            )
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSheetXml(rows))
        }
    }

    fun importProductsFromXlsx(inputStream: InputStream): List<ImportedProductRow> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]
            ?.let { parseSharedStrings(it) }
            ?: emptyList()

        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") }?.value
            ?: return emptyList()

        val table = parseSheetRows(sheetBytes, sharedStrings)
        if (table.size <= 1) return emptyList()

        val headerRow = table.first()
        val hasPurchasePriceCol = headerRow.getOrNull(7)
            ?.contains("Harga Beli", ignoreCase = true) == true
        val unitStartOffset = if (hasPurchasePriceCol) 8 else 7

        return table.drop(1).mapNotNull { cols ->
            val sku = cols.getOrElse(0) { "" }.trim()
            val name = cols.getOrElse(1) { "" }.trim()
            if (name.isBlank()) return@mapNotNull null

            val category = cols.getOrElse(2) { "Lainnya" }.trim().ifBlank { "Lainnya" }
            val colorIndex = cols.getOrElse(3) { "0" }.toDoubleOrNull()?.toInt()?.coerceIn(0, 11) ?: 0
            val rawStockDouble = cols.getOrElse(4) { "0" }.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val rawMinStockDouble = cols.getOrElse(5) { "5" }.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 5.0
            val purchasePrice = if (hasPurchasePriceCol) {
                cols.getOrElse(7) { "0" }.toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
            } else 0L

            val parsedTriplets = listOfNotNull(
                parseUnitDraftTriplet(cols, startIndex = unitStartOffset, forceDefaultBase = true),
                parseUnitDraftTriplet(cols, startIndex = unitStartOffset + 3, forceDefaultBase = false),
                parseUnitDraftTriplet(cols, startIndex = unitStartOffset + 6, forceDefaultBase = false)
            )
            if (parsedTriplets.isEmpty()) return@mapNotNull null

            val normalized = UnitConversionHelper.resolveConversionsRelativeToDefault(
                parsedTriplets.map { it.draft }
            )
            val units = parsedTriplets.mapIndexed { idx, triplet ->
                ProductUnitInput(
                    unitName = triplet.unitName,
                    price = triplet.price,
                    conversionFactor = normalized.unitFactors.getOrElse(idx) { 1 }
                )
            }
            val stock = kotlin.math.round(rawStockDouble * normalized.stockScale).toInt().coerceAtLeast(0)
            val minStock = kotlin.math.round(rawMinStockDouble * normalized.stockScale).toInt().coerceAtLeast(0)

            ImportedProductRow(
                sku = sku,
                name = name,
                category = category,
                categoryColorIndex = colorIndex,
                purchasePrice = purchasePrice,
                stock = stock,
                stockScale = normalized.stockScale,
                minStock = minStock,
                units = units
            )
        }
    }

    private data class ParsedExcelUnit(
        val unitName: String,
        val price: Long,
        val draft: UnitConversionDraft
    )

    private fun parseUnitDraftTriplet(
        cols: List<String>,
        startIndex: Int,
        forceDefaultBase: Boolean
    ): ParsedExcelUnit? {
        val unitName = cols.getOrElse(startIndex) { "" }.trim()
        val price = cols.getOrElse(startIndex + 1) { "" }.toDoubleOrNull()?.toLong() ?: 0L
        if (unitName.isBlank() || price <= 0L) return null

        if (forceDefaultBase) {
            return ParsedExcelUnit(
                unitName = unitName,
                price = price,
                draft = UnitConversionDraft(value = 1L, referenceIndex = -1, isInverted = false)
            )
        }

        val rawFactorStr = cols.getOrElse(startIndex + 2) { "1" }.trim().replace(',', '.')
        val draft = if (rawFactorStr.contains('/')) {
            val parts = rawFactorStr.split('/')
            val num = parts.getOrNull(0)?.toLongOrNull() ?: 1L
            val den = parts.getOrNull(1)?.toLongOrNull() ?: 1L
            if (num <= 1L && den > 1L) {
                UnitConversionDraft(value = den, referenceIndex = 0, isInverted = true)
            } else {
                UnitConversionDraft(value = (num / den.coerceAtLeast(1L)).coerceAtLeast(1L), referenceIndex = 0, isInverted = false)
            }
        } else {
            val numeric = rawFactorStr.toDoubleOrNull() ?: 1.0
            if (numeric > 0.0 && numeric < 1.0) {
                val inv = kotlin.math.round(1.0 / numeric).toLong().coerceAtLeast(1L)
                UnitConversionDraft(value = inv, referenceIndex = 0, isInverted = true)
            } else {
                UnitConversionDraft(value = kotlin.math.round(numeric).toLong().coerceAtLeast(1L), referenceIndex = 0, isInverted = false)
            }
        }
        return ParsedExcelUnit(unitName = unitName, price = price, draft = draft)
    }

    private fun numberCellForScaledValue(rawValue: Int, scale: Int): ExcelCell {
        val safeScale = scale.coerceAtLeast(1)
        return if (safeScale == 1 || rawValue % safeScale == 0) {
            ExcelCell.Num((rawValue / safeScale).toLong())
        } else {
            ExcelCell.Dec(rawValue.toDouble() / safeScale.toDouble())
        }
    }

    private fun ratioCellRelativeToScale(conversionFactor: Int, scale: Int): ExcelCell {
        val safeScale = scale.coerceAtLeast(1)
        val safeFactor = conversionFactor.coerceAtLeast(1)
        return if (safeFactor % safeScale == 0) {
            ExcelCell.Num((safeFactor / safeScale).toLong())
        } else {
            ExcelCell.Dec(safeFactor.toDouble() / safeScale.toDouble())
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildSheetXml(rows: List<List<ExcelCell>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<sheetData>")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${columnLetter(cIdx)}$rowNum"
                val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                when (cell) {
                    is ExcelCell.Num -> {
                        sb.append("""<c r="$ref"$styleAttr><v>${cell.value}</v></c>""")
                    }
                    is ExcelCell.Dec -> {
                        sb.append("""<c r="$ref"$styleAttr><v>${cell.value}</v></c>""")
                    }
                    is ExcelCell.Text -> {
                        sb.append(
                            """<c r="$ref"$styleAttr t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>"""
                        )
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun columnIndexFromRef(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return col - 1
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var inSi = false
        var inT = false
        val currentText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            currentText.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) currentText.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            inSi = false
                            result.add(currentText.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseSheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var currentColIndex = -1
        var currentType = ""
        var inValue = false
        var inInlineText = false
        val textBuffer = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r") ?: ""
                            currentColIndex = columnIndexFromRef(ref)
                            currentType = parser.getAttributeValue(null, "t") ?: ""
                            textBuffer.clear()
                        }
                        "v" -> inValue = true
                        "t" -> inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) {
                        textBuffer.append(parser.text ?: "")
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val row = currentRow
                            if (row != null) {
                                val raw = textBuffer.toString()
                                val resolved = when (currentType) {
                                    "s" -> {
                                        val idx = raw.toIntOrNull() ?: -1
                                        sharedStrings.getOrElse(idx) { "" }
                                    }
                                    else -> raw
                                }
                                val targetIdx = if (currentColIndex >= 0) currentColIndex else row.size
                                while (row.size <= targetIdx) {
                                    row.add("")
                                }
                                row[targetIdx] = resolved
                            }
                        }
                        "row" -> {
                            currentRow?.let {
                                if (it.any { cell -> cell.isNotBlank() }) {
                                    rows.add(it)
                                }
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun escapeXml(input: String): String {
        return buildString(input.length) {
            for (ch in input) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }

    private sealed class ExcelCell {
        data class Text(val value: String) : ExcelCell()
        data class Num(val value: Long) : ExcelCell()
        data class Dec(val value: Double) : ExcelCell()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Audit_Produk_ADIMBA" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
}
