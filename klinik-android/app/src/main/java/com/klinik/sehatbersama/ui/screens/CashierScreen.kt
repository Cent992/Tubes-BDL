package com.klinik.sehatbersama.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.data.model.PendingBill
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.CashierViewModel
import com.klinik.sehatbersama.util.PdfPrintHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashierScreen(
    onLogout: () -> Unit,
    vm: CashierViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var filter by remember { mutableStateOf("belum_lunas") }

    LaunchedEffect(Unit) { vm.loadBills() }

    LaunchedEffect(state.message, state.error) {
        val msg = state.error ?: state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    LaunchedEffect(state.receipt) {
        state.receipt?.let {
            PdfPrintHelper.printReceipt(context, it)
            vm.clearReceipt()
        }
    }

    val pendingCount = state.bills.count { it.statusBayar != "lunas" }
    val paidRevenue = state.bills.filter { it.statusBayar == "lunas" }.sumOf { it.transaksi?.totalBayar ?: 0.0 }
    val filtered = state.bills.filter {
        when (filter) {
            "belum_lunas" -> it.statusBayar != "lunas"
            "lunas" -> it.statusBayar == "lunas"
            else -> true
        }
    }

    Scaffold(
        containerColor = ClinicalBg,
        snackbarHost = { ClinicSnackbarHost(snackbarHostState) },
        topBar = {
            ClinicTopBar(
                title = "Klinik Pratama Sehat Bersama",
                isLoading = state.isLoading,
                onRefresh = { vm.loadBills() },
                onLogout = onLogout
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(s.pendingBills, "$pendingCount", Icons.Default.ReceiptLong, Modifier.weight(1f))
                    KpiMetricCard(s.collected, formatRupiah(paidRevenue), Icons.Default.Payments, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = filter == "belum_lunas", onClick = { filter = "belum_lunas" }, label = { Text(s.toTabCase(s.stBelumLunas)) })
                    FilterChip(selected = filter == "lunas", onClick = { filter = "lunas" }, label = { Text(s.toTabCase(s.stLunas)) })
                    FilterChip(selected = filter == "semua", onClick = { filter = "semua" }, label = { Text(s.toTabCase(s.all)) })
                }
            }
            if (filtered.isEmpty()) {
                item { EmptyStateView(Icons.Default.ReceiptLong, "No Bills", "No visits match this payment filter.") }
            } else {
                items(filtered, key = { it.idKunjungan }) { bill ->
                    CashierBillCard(
                        bill = bill,
                        onPay = { fee, method -> vm.processPayment(bill.idKunjungan, fee, method) },
                        onPrintReceipt = { txId -> vm.fetchReceipt(txId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CashierBillCard(
    bill: PendingBill,
    onPay: (Double, String) -> Unit,
    onPrintReceipt: (Int) -> Unit
) {
    val s = LocalAppStrings.current
    var feeText by remember(bill.idKunjungan) { mutableStateOf("50000") }
    var method by remember(bill.idKunjungan) { mutableStateOf("tunai") }
    var confirmPay by remember(bill.idKunjungan) { mutableStateOf(false) }

    val fee = feeText.toDoubleOrNull() ?: 0.0
    val grandTotal = fee + bill.totalObat

    if (confirmPay) {
        ConfirmActionDialog(
            title = "Confirm Payment (Lunas)",
            message = "Confirm ${formatRupiah(grandTotal)} via ${method.uppercase()} for ${bill.pasien.nama}?",
            confirmText = "Confirm Lunas",
            onConfirm = { confirmPay = false; onPay(fee, method) },
            onDismiss = { confirmPay = false }
        )
    }

    ClinicCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Visit #${bill.idKunjungan} • ${bill.pasien.nama}", style = MaterialTheme.typography.titleMedium)
                Text("${bill.dokter.namaLengkap} • Rx: ${bill.statusResep.uppercase()}", style = MaterialTheme.typography.bodySmall)
            }
            StatusBadge(bill.statusBayar)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (bill.totalObat == 0.0) "Medicine Total: Rp 0 (No clinic medicine / Tebus Luar)" else "Medicine Total: ${formatRupiah(bill.totalObat)}",
            style = MaterialTheme.typography.bodyMedium
        )

        if (bill.statusBayar != "lunas") {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = feeText,
                onValueChange = { feeText = it.filter(Char::isDigit) },
                label = { Text("Doctor Consultation Fee (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("tunai", "qris", "debit", "transfer").forEach { m ->
                    FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.uppercase()) })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.unifiedTotal, style = MaterialTheme.typography.bodySmall)
                Text(formatRupiah(grandTotal), style = MaterialTheme.typography.titleLarge, color = ClinicalTealDark)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { confirmPay = true },
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text(s.confirmPayPrint) }
        } else {
            Spacer(Modifier.height(6.dp))
            bill.transaksi?.let { t ->
                Text("${s.stLunas}: ${formatRupiah(t.totalBayar)} (${t.metodeBayar.uppercase()})", fontWeight = FontWeight.SemiBold, color = StatusSuccessFg)
            }
            bill.idTransaksi?.let { txId ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onPrintReceipt(txId) }) {
                    Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${s.reprintReceipt} #$txId")
                }
            }
        }
    }
}
