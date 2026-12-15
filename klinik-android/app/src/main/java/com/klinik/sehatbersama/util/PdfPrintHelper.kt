package com.klinik.sehatbersama.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.klinik.sehatbersama.data.model.CopyRecipeData
import com.klinik.sehatbersama.data.model.MedicalLetterData
import com.klinik.sehatbersama.data.model.ReceiptData
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

/**
 * Generates clean, monochrome printable PDF documents via Android PrintManager for:
 *  1. Salinan Resep (Copy Prescription — Pharmacist)
 *  2. Struk Pembayaran Terpadu (Unified Receipt — Cashier)
 *  3. Surat Keterangan Sakit / Rujukan (Medical Letter — Doctor / Registration)
 */
object PdfPrintHelper {

    private val idrFormat = NumberFormat.getCurrencyInstance(Locale("in", "ID"))

    fun printCopyRecipe(context: Context, data: CopyRecipeData) {
        val lines = mutableListOf(
            "SALINAN RESEP (ITER / COPY PRESCRIPTION)",
            "No. Resep : #${data.idResep} | Tgl: ${data.tglResep}",
            "Pasien    : ${data.pasien.nama} (NIK: ${data.pasien.nik})",
            "Alergi    : ${data.pasien.alergiObat ?: "-"}",
            "Dokter    : ${data.dokter.namaLengkap}",
            "------------------------------------------------------------"
        )
        data.items.forEachIndexed { idx, item ->
            lines.add("${idx + 1}. R/ ${item.namaObat} (${item.satuan}) — ${item.aturanPakai}")
            lines.add("   Diresepkan: ${item.jumlahResep} | Ditebus: ${item.jumlahTebus} | Sisa: ${item.sisaBelumTebus} [${item.keterangan}]")
        }
        lines.add("------------------------------------------------------------")
        lines.add("Dicetak oleh Apoteker pada: ${data.printedAt}")
        printLines(context, "Salinan_Resep_${data.idResep}", data.clinicName, lines)
    }

    fun printReceipt(context: Context, data: ReceiptData) {
        val t = data.transaksi
        val lines = mutableListOf(
            "STRUK PEMBAYARAN TERPADU",
            "No. Transaksi : #${t.idTransaksi} | Tgl: ${t.tglTransaksi}",
            "Pasien        : ${t.kunjungan?.pasien?.nama ?: "-"}",
            "Dokter        : ${t.kunjungan?.dokter?.namaLengkap ?: "-"}",
            "Kasir         : ${t.kasir?.namaLengkap ?: "-"}",
            "------------------------------------------------------------",
            "Biaya Jasa Dokter : ${idrFormat.format(t.biayaJasa)}",
            "Total Obat        : ${idrFormat.format(t.totalObat)}",
            "TOTAL BAYAR       : ${idrFormat.format(t.totalBayar)}",
            "Metode Bayar      : ${t.metodeBayar.uppercase()}",
            "Status Pembayaran : ${t.statusBayar.uppercase()}",
            "------------------------------------------------------------",
            "Terima kasih — Semoga lekas sembuh."
        )
        printLines(context, "Struk_Pembayaran_${t.idTransaksi}", data.clinicName, lines)
    }

    fun printMedicalLetter(context: Context, data: MedicalLetterData) {
        val v = data.visit
        val lines = mutableListOf(
            data.documentType.uppercase(),
            "Nomor Kunjungan : #${v.idKunjungan} | Tanggal: ${v.tglKunjung}",
            "------------------------------------------------------------",
            "Yang bertanda tangan di bawah ini menerangkan bahwa:",
            "Nama Pasien   : ${v.namaPasien}",
            "NIK           : ${v.nik}",
            "Tanggal Lahir : ${v.tglLahir}",
            "Alamat        : ${v.alamat ?: "-"}",
            "------------------------------------------------------------",
            "Hasil Pemeriksaan Medis:",
            "Diagnosis     : ${v.diagnosis ?: "-"}",
            "Tindakan      : ${v.tindakan ?: "-"}",
            "------------------------------------------------------------",
            "Dokter Pemeriksa: ${v.namaDokter} (${v.spesialisasi ?: "Dokter Umum"})",
            "Diterbitkan pada: ${data.issuedAt}",
            "",
            "Tanda Tangan Dokter: __________________________"
        )
        printLines(context, "Surat_Medis_${v.idKunjungan}", data.clinicName, lines)
    }

    private fun printLines(context: Context, jobName: String, header: String, lines: List<String>) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait (72 DPI)
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                val titlePaint = Paint().apply {
                    color = Color.BLACK
                    textSize = 15f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bodyPaint = Paint().apply {
                    color = Color.BLACK
                    textSize = 11f
                    typeface = Typeface.MONOSPACE
                }

                var y = 48f
                canvas.drawText(header.uppercase(), 40f, y, titlePaint)
                y += 28f

                for (line in lines) {
                    canvas.drawText(line, 40f, y, bodyPaint)
                    y += 18f
                }

                doc.finishPage(page)
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    doc.close()
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
