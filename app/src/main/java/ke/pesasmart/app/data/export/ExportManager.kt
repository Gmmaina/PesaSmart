package ke.pesasmart.app.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import ke.pesasmart.app.domain.model.Transaction
import ke.pesasmart.app.domain.model.TransactionType
import ke.pesasmart.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository
) {

    private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMM")

    // ── CSV Export ─────────────────────────────────────────────────────────────

    suspend fun exportToCsv(month: YearMonth? = null): Uri {
        val transactions = if (month != null) {
            transactionRepository.getTransactionsByMonth(month).first()
        } else {
            transactionRepository.getAllTransactions().first()
        }

        val label = month?.format(FILE_DATE_FMT) ?: "all"
        val file = createExportFile("PesaSmart_Transactions_$label.csv")

        FileWriter(file).use { writer ->
            // Header
            writer.appendLine("Date,Type,Amount (KSh),Party,Category,Service,Reference,Balance After,Note,Manual")

            transactions.sortedByDescending { it.timestamp }.forEach { txn ->
                writer.appendLine(buildCsvRow(txn))
            }
        }

        return getShareUri(file)
    }

    private fun buildCsvRow(txn: Transaction): String {
        fun escape(s: String?) = "\"${(s ?: "").replace("\"", "\"\"")}\""
        return listOf(
            escape(txn.timestamp.format(DATE_FMT)),
            escape(txn.type.label),
            "%.2f".format(txn.amount),
            escape(txn.partyName),
            escape(txn.category.label),
            escape(txn.service),
            escape(txn.reference),
            txn.balance?.let { "%.2f".format(it) } ?: "",
            escape(txn.note),
            if (txn.isManual) "Yes" else "No"
        ).joinToString(",")
    }

    // ── PDF Export ─────────────────────────────────────────────────────────────

    suspend fun exportToPdf(month: YearMonth = YearMonth.now()): Uri {
        val transactions = transactionRepository.getTransactionsByMonth(month).first()
        val label = month.format(FILE_DATE_FMT)
        val file = createExportFile("PesaSmart_Report_$label.pdf")

        val totalSpent = transactions.filter { it.type == TransactionType.OUTGOING }.sumOf { it.amount }
        val totalReceived = transactions.filter { it.type == TransactionType.INCOMING }.sumOf { it.amount }
        val net = totalReceived - totalSpent

        val document = PdfDocument()
        var pageNumber = 1
        var page = newPage(document, pageNumber)
        var canvas = page.canvas
        var y = 60f
        val leftX = 40f
        val rightX = 560f
        val pageHeight = 792f

        // ── Title ──────────────────────────────────────────────────────────────

        val titlePaint = Paint().apply {
            textSize = 22f
            color = Color.parseColor("#1B4332")
            isFakeBoldText = true
        }
        canvas.drawText("PesaSmart Monthly Report", leftX, y, titlePaint)
        y += 28f

        val subtitlePaint = Paint().apply {
            textSize = 13f
            color = Color.parseColor("#6B7280")
        }
        val monthLabel = "${month.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${month.year}"
        canvas.drawText(monthLabel, leftX, y, subtitlePaint)
        y += 30f

        // Horizontal rule
        val linePaint = Paint().apply {
            color = Color.parseColor("#D1D5DB")
            strokeWidth = 1f
        }
        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 20f

        // ── Summary section ────────────────────────────────────────────────────

        val headerPaint = Paint().apply {
            textSize = 14f
            color = Color.parseColor("#374151")
            isFakeBoldText = true
        }
        val valuePaint = Paint().apply {
            textSize = 13f
            color = Color.parseColor("#111827")
        }
        val greenPaint = Paint().apply {
            textSize = 13f
            color = Color.parseColor("#16A34A")
            isFakeBoldText = true
        }
        val redPaint = Paint().apply {
            textSize = 13f
            color = Color.parseColor("#C1121F")
            isFakeBoldText = true
        }

        canvas.drawText("SUMMARY", leftX, y, headerPaint)
        y += 20f
        canvas.drawText("Total Received:", leftX, y, valuePaint)
        canvas.drawText("KSh %,.2f".format(totalReceived), rightX - 100f, y, greenPaint)
        y += 18f
        canvas.drawText("Total Spent:", leftX, y, valuePaint)
        canvas.drawText("KSh %,.2f".format(totalSpent), rightX - 100f, y, redPaint)
        y += 18f

        val netPaint = Paint().apply {
            textSize = 14f
            color = if (net >= 0) Color.parseColor("#16A34A") else Color.parseColor("#C1121F")
            isFakeBoldText = true
        }
        canvas.drawText("Net Balance:", leftX, y, valuePaint)
        canvas.drawText("KSh %,.2f".format(net), rightX - 100f, y, netPaint)
        y += 18f
        canvas.drawText("Transactions:", leftX, y, valuePaint)
        canvas.drawText("${transactions.size}", rightX - 100f, y, valuePaint)
        y += 28f

        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 20f

        // ── Transaction list ───────────────────────────────────────────────────

        canvas.drawText("TRANSACTIONS", leftX, y, headerPaint)
        y += 22f

        // Column headers
        val colPaint = Paint().apply {
            textSize = 11f
            color = Color.parseColor("#6B7280")
            isFakeBoldText = true
        }
        canvas.drawText("DATE", leftX, y, colPaint)
        canvas.drawText("PARTY", leftX + 90f, y, colPaint)
        canvas.drawText("CATEGORY", leftX + 270f, y, colPaint)
        canvas.drawText("AMOUNT", rightX - 80f, y, colPaint)
        y += 5f
        canvas.drawLine(leftX, y, rightX, y, linePaint)
        y += 14f

        val rowPaint = Paint().apply { textSize = 10f; color = Color.parseColor("#374151") }
        val datePaint = Paint().apply { textSize = 10f; color = Color.parseColor("#6B7280") }

        transactions.sortedByDescending { it.timestamp }.forEach { txn ->
            // New page check
            if (y > pageHeight - 60f) {
                document.finishPage(page)
                pageNumber++
                page = newPage(document, pageNumber)
                canvas = page.canvas
                y = 40f
            }

            val dateStr = txn.timestamp.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
            val amountStr = "${if (txn.isIncoming) "+" else "-"} KSh ${"%.0f".format(txn.amount)}"
            val amountPaint = if (txn.isIncoming) greenPaint.also { it.textSize = 10f }
            else redPaint.also { it.textSize = 10f }

            canvas.drawText(dateStr, leftX, y, datePaint)
            canvas.drawText(txn.partyName.take(22), leftX + 90f, y, rowPaint)
            canvas.drawText(txn.category.label, leftX + 270f, y, rowPaint)
            canvas.drawText(amountStr, rightX - 80f, y, amountPaint)
            y += 16f
        }

        document.finishPage(page)

        FileOutputStream(file).use { document.writeTo(it) }
        document.close()

        return getShareUri(file)
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private fun newPage(doc: PdfDocument, number: Int): PdfDocument.Page {
        val info = PdfDocument.PageInfo.Builder(612, 792, number).create()
        return doc.startPage(info)
    }

    private fun createExportFile(name: String): File {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "PesaSmart")
        dir.mkdirs()
        val file = File(dir, name)
        if (file.exists()) file.delete()
        return file
    }

    private fun getShareUri(file: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

    fun shareFile(context: Context, uri: Uri, mimeType: String, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export via"))
    }
}
