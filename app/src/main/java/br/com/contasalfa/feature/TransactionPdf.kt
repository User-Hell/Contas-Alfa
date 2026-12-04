package br.com.contasalfa.feature

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.summaryFromRealizedLedger
import java.io.OutputStream
import java.time.LocalDate

internal fun writeTransactionPdf(
    output: OutputStream,
    period: FinancialMonth,
    filters: List<String>,
    entries: List<TransactionEntity>,
    today: LocalDate,
) {
    val budget = calculateMonthlyBudget(summaryFromRealizedLedger(period.competence, entries), today)
    val width = 595
    val height = 842
    val margin = 36f
    val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
    val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textSize = 17f }
    val value = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; textAlign = Paint.Align.RIGHT }
    val divider = Paint().apply { color = 0xffdddddd.toInt() }
    fun layout(label: String, available: Int, lines: Int) =
        StaticLayout.Builder.obtain(label, 0, label.length, text, available)
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()
    fun StaticLayout.drawOn(canvas: Canvas, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        draw(canvas)
        canvas.restore()
    }

    val document = PdfDocument()
    try {
        var offset = 0
        var number = 0
        do {
            val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, ++number).create())
            val canvas = page.canvas
            try {
                canvas.drawText("Arcanum · Extrato", margin, 44f, heading)
                canvas.drawText("${period.start.format(transactionDateFormat)} a " +
                    period.endExclusive.minusDays(1).format(transactionDateFormat), margin, 66f, text)
                val scope = layout(if (filters.isEmpty()) "Todos os lançamentos da competência" else filters.joinToString(" · "), 523, 3)
                scope.drawOn(canvas, margin, 76f)
                var y = 98f + scope.height
                canvas.drawText("Entradas ${formatMoney(budget.receivedIncomeCents)} · " +
                    "Saídas ${formatMoney(budget.cashExpenseCents)} · Resultado ${formatMoney(budget.realBalanceCents)}", margin, y, text)
                y += 20f
                if (entries.isEmpty()) canvas.drawText("Nenhum lançamento no recorte.", margin, y + 12f, text)
                while (offset < entries.size) {
                    val entry = entries[offset]
                    val description = layout(entry.description.ifBlank { entry.category }, 315, 3)
                    val rowHeight = description.height + 25f
                    if (y + rowHeight > height - margin - 20f) break
                    canvas.drawLine(margin, y, width - margin, y, divider)
                    description.drawOn(canvas, margin + 85f, y + 5f)
                    canvas.drawText(LocalDate.ofEpochDay(entry.dateEpochDay).format(transactionDateFormat), margin, y + 15f, text)
                    val label = if (entry.type == TransactionType.INCOME) "Entrada" else "Saída"
                    canvas.drawText("$label · ${formatMoney(entry.amountCents)}", width - margin, y + 15f, value)
                    layout(entry.category, 315, 1).drawOn(canvas, margin + 85f, y + description.height + 7f)
                    y += rowHeight
                    offset++
                }
                canvas.drawText("${entries.size} lançamentos · Página $number", margin, height - margin, text)
            } finally {
                document.finishPage(page)
            }
        } while (offset < entries.size)
        document.writeTo(output)
    } finally {
        document.close()
    }
}
