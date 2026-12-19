package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.InventoryLogEntity
import com.example.data.MaterialEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportHelper {
    private val headerColor = Color.rgb(26, 86, 219)
    private val zebraColor = Color.rgb(248, 250, 252)
    private val borderColor = Color.rgb(226, 232, 240)
    private val inkColor = Color.rgb(15, 23, 42)
    private val mutedColor = Color.rgb(100, 116, 139)
    private val greenBg = Color.rgb(220, 252, 231)
    private val greenText = Color.rgb(22, 101, 52)
    private val redBg = Color.rgb(254, 226, 226)
    private val redText = Color.rgb(153, 27, 27)

    private val dateFmt = SimpleDateFormat("MM/dd/yyyy, hh:mm a", Locale.US)

    suspend fun exportMaterialsPdf(context: Context, materials: List<MaterialEntity>): ExportResult =
        withContext(Dispatchers.IO) {
            val pageW = 595 // A4 Portrait pt
            val pageH = 842
            val margin = 32f
            val tableW = pageW - margin * 2
            val doc = PdfDocument()

            try {
                val colX = floatArrayOf(
                    margin,
                    margin + 34f,
                    margin + 132f,
                    margin + 410f,
                    margin + tableW,
                )
                val headers = arrayOf("#", "Code", "Pangalan ng Material", "Kasalukuyang Stock")
                val rowH = 26f
                var pageNum = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = page.canvas
                var y = drawHeader(canvas, pageW.toFloat(), margin, "Material Inventory Pro - Listahan ng Materials", "Kabuuang Items: ${materials.size}  •  Petsa: ${dateFmt.format(Date())}")
                y = drawTableHeader(canvas, colX, headers, y)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 9.5f
                }
                val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    strokeWidth = 0.8f
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

                if (materials.isEmpty()) {
                    canvas.drawText("Walang nakalistang material.", margin + 8f, y + 20f, textPaint)
                } else {
                    materials.forEachIndexed { idx, mat ->
                        if (y + rowH > pageH - 40f) {
                            drawFooter(canvas, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
                            doc.finishPage(page)
                            pageNum++
                            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                            canvas = page.canvas
                            y = drawHeader(canvas, pageW.toFloat(), margin, "Material Inventory Pro - Listahan ng Materials", "Page $pageNum  •  Petsa: ${dateFmt.format(Date())}")
                            y = drawTableHeader(canvas, colX, headers, y)
                        }

                        if (idx % 2 == 1) {
                            bgPaint.color = zebraColor
                            canvas.drawRect(margin, y, margin + tableW, y + rowH, bgPaint)
                        }

                        val baseline = y + 17f
                        canvas.drawText((idx + 1).toString(), colX[0] + 6f, baseline, textPaint)
                        canvas.drawText(ellipsize(mat.code, 16), colX[1] + 6f, baseline, boldPaint)
                        canvas.drawText(ellipsize(mat.name, 46), colX[2] + 6f, baseline, textPaint)

                        // Stock badge pill
                        val pillText = "${mat.stock} ${mat.unit}"
                        val pillBg = if (mat.isLowStock) redBg else greenBg
                        val pillFg = if (mat.isLowStock) redText else greenText
                        drawPill(canvas, colX[3] + 6f, y + 5f, pillText, pillBg, pillFg)

                        canvas.drawLine(margin, y + rowH, margin + tableW, y + rowH, borderPaint)
                        y += rowH
                    }
                }

                drawFooter(canvas, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
                doc.finishPage(page)

                val fileName = "Materials_List_${System.currentTimeMillis()}.pdf"
                savePdf(context, doc, fileName)
            } catch (e: Exception) {
                doc.close()
                ExportResult(false, "Hindi ma-save ang PDF: ${e.localizedMessage ?: "Error"}")
            }
        }

    suspend fun exportLogsPdf(context: Context, logs: List<InventoryLogEntity>): ExportResult =
        withContext(Dispatchers.IO) {
            val pageW = 842 // A4 Landscape pt
            val pageH = 595
            val margin = 30f
            val tableW = pageW - margin * 2
            val doc = PdfDocument()

            try {
                val colX = floatArrayOf(
                    margin,
                    margin + 30f,
                    margin + 170f,
                    margin + 225f,
                    margin + 470f,
                    margin + 560f,
                    margin + 660f,
                    margin + tableW,
                )
                val headers = arrayOf("#", "Petsa / Oras", "Uri", "Material", "Bilang", "Natitirang Stock", "Account")
                val rowH = 24f
                var pageNum = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = page.canvas
                var y = drawHeader(canvas, pageW.toFloat(), margin, "Material Inventory Pro - History Logs", "Kabuuang Transaksyon: ${logs.size}  •  Petsa: ${dateFmt.format(Date())}")
                y = drawTableHeader(canvas, colX, headers, y)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 9f
                }
                val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 9f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    strokeWidth = 0.8f
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

                if (logs.isEmpty()) {
                    canvas.drawText("Wala pang naitalang transaksyon.", margin + 8f, y + 20f, textPaint)
                } else {
                    logs.forEachIndexed { idx, log ->
                        if (y + rowH > pageH - 36f) {
                            drawFooter(canvas, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
                            doc.finishPage(page)
                            pageNum++
                            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                            canvas = page.canvas
                            y = drawHeader(canvas, pageW.toFloat(), margin, "Material Inventory Pro - History Logs", "Page $pageNum  •  Petsa: ${dateFmt.format(Date())}")
                            y = drawTableHeader(canvas, colX, headers, y)
                        }

                        if (idx % 2 == 1) {
                            bgPaint.color = zebraColor
                            canvas.drawRect(margin, y, margin + tableW, y + rowH, bgPaint)
                        }

                        val baseline = y + 15.5f
                        canvas.drawText((idx + 1).toString(), colX[0] + 6f, baseline, textPaint)
                        canvas.drawText(ellipsize(log.timestamp, 24), colX[1] + 4f, baseline, textPaint)

                        val isIn = log.type == "IN"
                        drawPill(
                            canvas = canvas,
                            x = colX[2] + 4f,
                            y = y + 4f,
                            label = log.type,
                            bg = if (isIn) greenBg else redBg,
                            fg = if (isIn) greenText else redText,
                        )

                        canvas.drawText(ellipsize("${log.code} - ${log.name}", 42), colX[3] + 6f, baseline, textPaint)
                        val qtyStr = "${if (isIn) "+" else "-"}${log.qty} ${log.unit}"
                        canvas.drawText(qtyStr, colX[4] + 6f, baseline, boldPaint)
                        canvas.drawText("${log.balance} ${log.unit}", colX[5] + 6f, baseline, textPaint)
                        canvas.drawText(ellipsize(log.user, 20), colX[6] + 6f, baseline, textPaint)

                        canvas.drawLine(margin, y + rowH, margin + tableW, y + rowH, borderPaint)
                        y += rowH
                    }
                }

                drawFooter(canvas, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
                doc.finishPage(page)

                val fileName = "History_Logs_${System.currentTimeMillis()}.pdf"
                savePdf(context, doc, fileName)
            } catch (e: Exception) {
                doc.close()
                ExportResult(false, "Hindi ma-save ang PDF: ${e.localizedMessage ?: "Error"}")
            }
        }

    private fun drawHeader(
        canvas: Canvas,
        pageWidth: Float,
        margin: Float,
        title: String,
        subtitle: String,
    ): Float {
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor }
        canvas.drawRoundRect(RectF(margin, 24f, pageWidth - margin, 74f), 8f, 8f, barPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 9.5f
        }
        canvas.drawText(title, margin + 14f, 47f, titlePaint)
        canvas.drawText(subtitle, margin + 14f, 64f, subPaint)
        return 88f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        colX: FloatArray,
        headers: Array<String>,
        y: Float,
    ): Float {
        val h = 24f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor }
        canvas.drawRect(colX.first(), y, colX.last(), y + h, bg)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        headers.forEachIndexed { idx, label ->
            canvas.drawText(label, colX[idx] + 6f, y + 15.5f, paint)
        }
        return y + h
    }

    private fun drawPill(canvas: Canvas, x: Float, y: Float, label: String, bg: Int, fg: Int) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textW = textPaint.measureText(label)
        val rect = RectF(x, y, x + textW + 14f, y + 15.5f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
        canvas.drawRoundRect(rect, 7f, 7f, bgPaint)
        canvas.drawText(label, x + 7f, y + 11f, textPaint)
    }

    private fun drawFooter(canvas: Canvas, pageW: Float, pageH: Float, margin: Float, pageNum: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.5f
        }
        canvas.drawText("Generated by Material Inventory Pro", margin, pageH - 16f, paint)
        val rightText = "Page $pageNum"
        canvas.drawText(rightText, pageW - margin - paint.measureText(rightText), pageH - 16f, paint)
    }

    private fun ellipsize(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
    }

    private fun savePdf(context: Context, doc: PdfDocument, fileName: String): ExportResult {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { out -> doc.writeTo(out) }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile,
        )

        val publicUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/InventoryPro")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    cacheFile.inputStream().use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "InventoryPro",
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            cacheFile.copyTo(file, overwrite = true)
            shareUri
        }

        doc.close()
        return ExportResult(
            success = true,
            message = "Na-save ang PDF sa Downloads/InventoryPro/$fileName",
            fileUri = shareUri.takeIf { it != null } ?: publicUri,
            mimeType = "application/pdf",
        )
    }
}
