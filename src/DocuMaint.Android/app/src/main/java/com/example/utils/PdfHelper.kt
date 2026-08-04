package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream

object PdfHelper {
    
    /**
     * Programmatically generates a PDF file using the native android.graphics.pdf.PdfDocument API.
     */
    fun generatePdfFile(context: Context, title: String, documentId: String, code: String, category: String, contentText: String): File {
        val pdfDocument = PdfDocument()

        // Page width & height (A4 standard: 595 x 842 points)
        val pageWidth = 595
        val pageHeight = 842

        // Setup paints
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
            color = Color.parseColor("#4361EE") // BrandPrimary (Blue)
        }

        val metaPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11f
            color = Color.parseColor("#FF6B6B") // BrandSecondary (Coral)
        }

        val normalPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 11f
            color = Color.BLACK
        }

        val footerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            textSize = 9f
            color = Color.GRAY
        }

        // Start page description
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas: Canvas = page.canvas

        // Draw header / banner background
        val bgPaint = Paint().apply {
            color = Color.parseColor("#F5F7FF")
        }
        canvas.drawRect(20f, 20f, (pageWidth - 20).toFloat(), 95f, bgPaint)

        canvas.drawText("Pulso - BIBLIOTECA TÉCNICA", 30f, 45f, metaPaint)
        canvas.drawText(title, 30f, 70f, titlePaint)
        canvas.drawText("CÓDIGO: $code  |  CATEGORÍA: $category", 30f, 88f, footerPaint)

        var y = 130f
        val x = 30f
        val lineSpacing = 16f
        val marginEnd = pageWidth - 30

        // Split content text into lines
        val rawLines = contentText.split("\n")
        
        for (rawLine in rawLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                y += lineSpacing
                continue
            }

            // Word-wrap line if it exceeds marginEnd
            val words = line.split(" ")
            var currentLine = ""
            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                val width = normalPaint.measureText(testLine)
                if (width > (marginEnd - x)) {
                    // Check if we need a new page
                    if (y > pageHeight - 50) {
                        // Draw footer before finishing
                        canvas.drawText("Página $pageNumber", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
                        pdfDocument.finishPage(page)

                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                        page = pdfDocument.startPage(pageInfo)
                        canvas = page.canvas
                        y = 40f
                    }
                    canvas.drawText(currentLine, x, y, normalPaint)
                    y += lineSpacing
                    currentLine = word
                } else {
                    currentLine = testLine
                }
            }

            if (currentLine.isNotEmpty()) {
                if (y > pageHeight - 50) {
                    canvas.drawText("Página $pageNumber", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
                    pdfDocument.finishPage(page)

                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = 40f
                }
                canvas.drawText(currentLine, x, y, normalPaint)
                y += lineSpacing + 4f
            }
        }

        // Draw final page footer and finish
        canvas.drawText("Página $pageNumber", (pageWidth - 80).toFloat(), (pageHeight - 30).toFloat(), footerPaint)
        pdfDocument.finishPage(page)

        // Save to file
        val dir = File(context.filesDir, "manuals")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        // Se nombra por documentId (único por documento), no por code (código del equipo,
        // compartido entre varios manuales) para no colisionar en disco.
        val file = File(dir, "${documentId}.pdf")
        val fos = FileOutputStream(file)
        pdfDocument.writeTo(fos)
        pdfDocument.close()
        fos.close()

        return file
    }

    /**
     * Renders a PDF file into a list of Bitmaps using Android's native PdfRenderer (PDFium).
     */
    fun renderPdfToImages(context: Context, file: File): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        if (!file.exists()) return bitmaps
        
        try {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            for (i in 0 until pageCount) {
                val page = renderer.openPage(i)
                val scale = 2.0f // crispy rendering
                val width = (page.width * scale).toInt()
                val height = (page.height * scale).toInt()
                
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE) // Background is white
                
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmaps.add(bitmap)
                page.close()
            }
            renderer.close()
            pfd.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return bitmaps
    }
}
