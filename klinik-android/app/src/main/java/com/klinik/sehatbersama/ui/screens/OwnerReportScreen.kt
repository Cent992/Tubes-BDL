package com.klinik.sehatbersama.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.OwnerReportViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerReportScreen(
    onLogout: () -> Unit,
    vm: OwnerReportViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.loadAllReports() }

    Scaffold(
        containerColor = ClinicalBg,
        topBar = {
            ClinicTopBar(
                title = "Klinik Pratama Sehat Bersama",
                isLoading = state.isLoading,
                onRefresh = { vm.loadAllReports(fromDate.ifBlank { null }, toDate.ifBlank { null }) },
                onLogout = onLogout
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.AttachMoney, null) }, label = { Text(s.tabFinance) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Inventory, null) }, label = { Text(s.tabStockExp) })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.History, null) }, label = { Text(s.tabAuditRm) })
            }
        }
    ) { pad ->
        Box(modifier = Modifier.padding(pad).fillMaxSize()) {
            when (selectedTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ClinicCard {
                            Text(s.filterDateRange, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DatePickerField("From", fromDate, { fromDate = it }, Modifier.weight(1f))
                                DatePickerField("To", toDate, { toDate = it }, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.loadAllReports(fromDate.ifBlank { null }, toDate.ifBlank { null }) }) { Text(s.applyFilter) }
                                OutlinedButton(onClick = { fromDate = ""; toDate = ""; vm.loadAllReports() }) { Text(s.reset) }
                            }
                        }
                    }
                    state.finance?.summary?.let { sFin ->
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KpiMetricCard(s.transactions, "${sFin.totalTransactions}", Icons.Default.ReceiptLong, Modifier.weight(1f))
                                    KpiMetricCard(s.grandTotal, formatRupiah(sFin.grandTotal), Icons.Default.Payments, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KpiMetricCard(s.doctorFees, formatRupiah(sFin.totalBiayaJasa), Icons.Default.MedicalServices, Modifier.weight(1f))
                                    KpiMetricCard(s.medicineSales, formatRupiah(sFin.totalObat), Icons.Default.Medication, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    val rows = state.finance?.data ?: emptyList()
                    if (rows.isEmpty()) {
                        item { EmptyStateView(Icons.Default.AttachMoney, "No Paid Transactions", "No lunas transactions in the selected period.") }
                    } else {
                        items(rows, key = { it.idTransaksi }) { row ->
                            ClinicCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Tx #${row.idTransaksi} • ${row.namaPasien}", style = MaterialTheme.typography.titleMedium)
                                        Text("Cashier: ${row.namaKasir} • ${row.tglTransaksi}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadge(row.metodeBayar)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Total: ${formatRupiah(row.totalBayar)} (Fee: ${formatRupiah(row.biayaJasa)} + Med: ${formatRupiah(row.totalObat)})", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Text(s.stockSummaryTitle, style = MaterialTheme.typography.titleMedium) }
                    items(state.stock?.stockSummary ?: emptyList(), key = { it.idObat }) { m ->
                        ClinicCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.namaObat, style = MaterialTheme.typography.titleMedium)
                                    Text("${s.activeStock}: ${m.totalStokAktif} ${m.satuan} (Min: ${m.stokMinimal}) • Exp: ${m.tglExpiredTerdekat ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusBadge(m.statusStok)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(4.dp)); Text(s.batchExpiryTitle, style = MaterialTheme.typography.titleMedium) }
                    items(state.stock?.batches ?: emptyList(), key = { it.idBatch }) { b ->
                        ClinicCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${b.namaObat} • ${b.noBatch}", fontWeight = FontWeight.SemiBold)
                                    Text("Expires: ${b.tglExpired}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text("${b.stokTersedia} left", fontWeight = FontWeight.Bold, color = ClinicalTealDark)
                            }
                        }
                    }
                }
                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.auditRm.isEmpty()) {
                        item { EmptyStateView(Icons.Default.History, "No Audit Trail Records", "Diagnosis revisions will appear here automatically.") }
                    } else {
                        items(state.auditRm, key = { it.idAudit }) { a ->
                            ClinicCard {
                                Text("Visit #${a.idKunjungan} • ${a.namaPasien}", style = MaterialTheme.typography.titleMedium)
                                Text("Revised by: ${a.dokterPengubah} • ${a.tglUbah}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                                Text("Before: ${a.diagnosisLama ?: "-"}", color = StatusDangerFg)
                                Text("After:  ${a.diagnosisBaru ?: "-"}", color = StatusSuccessFg, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
