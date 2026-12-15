package com.kai.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KaiWebAndUtilityTools(private val context: Context) {

    // 1. Multi-source live web search across web tools (DuckDuckGo Instant API + Wikipedia Summary + Direct Page Fetch)
    fun searchWebAllSources(query: String): String {
        val results = mutableListOf<String>()
        fetchDuckDuckGo(query)?.let { results.add("[DuckDuckGo]\n$it") }
        fetchWikipediaSummary(query)?.let { results.add("[Wikipedia]\n$it") }

        if (results.isEmpty()) {
            fetchDuckDuckGoLiteSnippet(query)?.let { results.add("[Web Search]\n$it") }
        }

        return if (results.isEmpty()) {
            "No live web results found for '$query' (check internet connection)."
        } else {
            results.joinToString("\n\n")
        }
    }

    private fun fetchDuckDuckGo(query: String): String? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val raw = httpGet("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
            val json = JSONObject(raw)
            val abstractText = json.optString("AbstractText").trim()
            val heading = json.optString("Heading").trim()
            val answer = json.optString("Answer").trim()
            val combined = listOf(heading, answer, abstractText)
                .filter { it.isNotEmpty() }
                .joinToString(" — ")
            combined.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchWikipediaSummary(query: String): String? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchRaw = httpGet("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&namespace=0&format=json")
            val titleMatch = Regex("""\[".*?",\["(.*?)"""").find(searchRaw)?.groupValues?.getOrNull(1)
            if (titleMatch.isNullOrBlank()) return null
            val slug = URLEncoder.encode(titleMatch.replace(" ", "_"), "UTF-8")
            val summaryRaw = httpGet("https://en.wikipedia.org/api/rest_v1/page/summary/$slug")
            val extract = JSONObject(summaryRaw).optString("extract").trim()
            extract.take(650).ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchDuckDuckGoLiteSnippet(query: String): String? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = httpGet("https://lite.duckduckgo.com/lite/?q=$encoded")
            val plain = html.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
            plain.take(700).ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun fetchWebPageText(pageUrl: String): String {
        return try {
            val html = httpGet(pageUrl)
            html.replace(Regex("<script[\\s\\S]*?</script>"), " ")
                .replace(Regex("<style[\\s\\S]*?</style>"), " ")
                .replace(Regex("<[^>]*>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(1500)
        } catch (e: Exception) {
            "Could not read webpage: ${e.message}"
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", "KaiAssistant/1.0 (Android)")
            connectTimeout = 9000
            readTimeout = 9000
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    // 2. Date & Time Tool
    fun getCurrentDateTime(): String {
        val sdf = SimpleDateFormat("EEEE, dd MMM yyyy • HH:mm:ss z", Locale.getDefault())
        return sdf.format(Date())
    }

    // 3. Calculator Tool
    fun calculate(expression: String): String {
        val cleaned = expression.replace(" ", "")
        return try {
            val result = evalMath(cleaned)
            "$expression = $result"
        } catch (e: Exception) {
            "Calculation error: ${e.message}"
        }
    }

    private fun evalMath(expr: String): Double {
        var idx = 0
        fun parseExpr(): Double {
            var v = parseTerm()
            while (idx < expr.length && (expr[idx] == '+' || expr[idx] == '-')) {
                val op = expr[idx++]
                val rhs = parseTerm()
                v = if (op == '+') v + rhs else v - rhs
            }
            return v
        }
        fun parseTerm(): Double {
            var v = parseFactor()
            while (idx < expr.length && (expr[idx] == '*' || expr[idx] == '/')) {
                val op = expr[idx++]
                val rhs = parseFactor()
                v = if (op == '*') v * rhs else v / rhs
            }
            return v
        }
        fun parseFactor(): Double {
            if (idx < expr.length && expr[idx] == '+') { idx++; return parseFactor() }
            if (idx < expr.length && expr[idx] == '-') { idx++; return -parseFactor() }
            if (idx < expr.length && expr[idx] == '(') {
                idx++
                val v = parseExpr()
                if (idx < expr.length && expr[idx] == ')') idx++
                return v
            }
            val start = idx
            while (idx < expr.length && (expr[idx].isDigit() || expr[idx] == '.')) idx++
            return expr.substring(start, idx).toDouble()
        }
        val out = parseExpr()
        require(idx == expr.length) { "Invalid character at $idx" }
        return out
    }

    // 4. Copyable Code Markdown Formatter
    fun formatAsCopyableCode(language: String, code: String): String {
        val lang = language.trim().ifEmpty { "text" }
        return "```$lang\n${code.trim()}\n```"
    }

    // 5. Write into Files & PDFs
    fun writeToFile(fileName: String, content: String): File {
        val outDir = File(context.getExternalFilesDir(null), "KaiFiles").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeText(content)
        return file
    }

    fun writeToPdf(fileName: String, heading: String, body: String): File {
        val outDir = File(context.getExternalFilesDir(null), "KaiFiles").apply { mkdirs() }
        val pdfFile = File(outDir, if (fileName.endsWith(".pdf")) fileName else "$fileName.pdf")
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
        }
        canvas.drawText(heading, 36f, 54f, paint)
        paint.textSize = 11f
        var y = 88f
        body.lines().forEach { line ->
            if (y < 800f) {
                canvas.drawText(line.take(95), 36f, y, paint)
                y += 18f
            }
        }
        document.finishPage(page)
        FileOutputStream(pdfFile).use { stream -> document.writeTo(stream) }
        document.close()
        return pdfFile
    }

    // 6. QR Code Scanner (from Bitmap) & Barcode Generator
    fun scanQrOrBarcode(bitmap: Bitmap, onResult: (List<String>) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        BarcodeScanning.getClient().process(image)
            .addOnSuccessListener { codes ->
                onResult(codes.mapNotNull { it.rawValue })
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    fun generateBarcode(text: String, width: Int = 640, height: Int = 220): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        var x = 24
        text.forEach { ch ->
            val code = ch.code
            for (bit in 0..7) {
                val active = ((code shr bit) and 1) == 1
                val barWidth = if (active) 4 else 2
                if (active && x + barWidth < width - 24) {
                    canvas.drawRect(x.toFloat(), 20f, (x + barWidth).toFloat(), (height - 44).toFloat(), paint)
                }
                x += barWidth + 2
            }
        }
        paint.textSize = 16f
        canvas.drawText(text, 24f, (height - 14).toFloat(), paint)
        return bmp
    }
}
