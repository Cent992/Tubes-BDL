package com.klinik.sehatbersama.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.data.model.BatchObat
import com.klinik.sehatbersama.data.model.FefoAllocationItem
import com.klinik.sehatbersama.data.model.Resep
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.PharmacistViewModel
import com.klinik.sehatbersama.util.PdfPrintHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacistDashboardScreen(
    onLogout: () -> Unit,
    vm: PharmacistViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf("semua") }
    var showCreateBatch by remember { mutableStateOf(false) }
    var opnameBatch by remember { mutableStateOf<BatchObat?>(null) }

    LaunchedEffect(Unit) { vm.loadAll() }

    LaunchedEffect(state.message, state.error) {
        val msg = state.error ?: state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    LaunchedEffect(state.copyRecipe) {
        state.copyRecipe?.let {
            PdfPrintHelper.printCopyRecipe(context, it)
            vm.clearCopyRecipe()
        }
    }

    if (showCreateBatch) {
        BatchFormSheet(
            medicines = state.medicines,
            onDismiss = { showCreateBatch = false },
            onSave = { vm.createBatch(it); showCreateBatch = false }
        )
    }

    opnameBatch?.let { batch ->
        OpnameDialog(
            batch = batch,
            onDismiss = { opnameBatch = null },
            onConfirm = { qty, reason -> vm.performOpname(batch.idBatch, qty, reason); opnameBatch = null }
        )
    }

    Scaffold(
        containerColor = ClinicalBg,
        snackbarHost = { ClinicSnackbarHost(snackbarHostState) },
        topBar = {
            ClinicTopBar(
                title = "Klinik Pratama Sehat Bersama",
                isLoading = state.isLoading,
                onRefresh = { vm.loadAll() },
                onLogout = onLogout
            )
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateBatch = true },
                    icon = { Icon(Icons.Default.Inventory2, null) },
                    text = { Text(s.addBatch) }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Medication, null) }, label = { Text(s.tabEResep) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Inventory, null) }, label = { Text(s.tabBatchesOpname) })
            }
        }
    ) { pad ->
        Column(modifier = Modifier.padding(pad).fillMaxSize()) {
            if (selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        "semua" to s.all,
                        "baru" to s.stBaru,
                        "diproses" to s.stDiproses,
                        "tertunda" to s.stTertunda,
                        "selesai" to s.stSelesai
                    )
                    filters.forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(s.toTabCase(label), maxLines = 1) }
                        )
                    }
                }
                val filtered = state.prescriptions.filter { statusFilter == "semua" || it.statusTebus.equals(statusFilter, true) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val lowMeds = state.lowStock?.lowStockMedicines ?: emptyList()
                    if (lowMeds.isNotEmpty()) {
                        item {
                            ClinicCard(containerColor = StatusWarningBg) {
                                Text(s.lowStockBanner, fontWeight = FontWeight.Bold, color = StatusWarningFg)
                                lowMeds.forEach { m ->
                                    Text("• ${m.namaObat}: ${m.totalStokAktif} ${m.satuan} (min ${m.stokMinimal})", style = MaterialTheme.typography.bodySmall, color = StatusWarningFg)
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item { EmptyStateView(Icons.Default.Medication, "No E-Resep", "No prescriptions match this status filter.") }
                    } else {
                        items(filtered, key = { it.idResep }) { resep ->
                            PrescriptionValidationCard(
                                resep = resep,
                                onValidate = { mode, items -> vm.validateFefo(resep.idResep, mode, items) },
                                onDefer = { note -> vm.deferPrescription(resep.idResep, note) },
                                onHandover = { vm.handover(resep.idResep) },
                                onPrintCopy = { vm.fetchCopyRecipe(resep.idResep) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.batches, key = { it.idBatch }) { b ->
                        ClinicCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.obat?.namaObat ?: "Medicine #${b.idObat}", style = MaterialTheme.typography.titleMedium)
                                    Text("Batch: ${b.noBatch} • Exp: ${b.tglExpired}", style = MaterialTheme.typography.bodySmall)
                                    Text("${s.available}: ${b.stokTersedia} ${b.obat?.satuan ?: "units"}", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(onClick = { opnameBatch = b }, enabled = b.stokTersedia > 0) { Text(s.opname) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrescriptionValidationCard(
    resep: Resep,
    onValidate: (String, List<FefoAllocationItem>) -> Unit,
    onDefer: (String) -> Unit,
    onHandover: () -> Unit,
    onPrintCopy: () -> Unit
) {
    val s = LocalAppStrings.current
    var mode by remember(resep.idResep) { mutableStateOf("penuh") }
    var deferNote by remember(resep.idResep) { mutableStateOf("") }
    var showDeferDialog by remember(resep.idResep) { mutableStateOf(false) }
    var confirmHandover by remember(resep.idResep) { mutableStateOf(false) }

    val partialQtyMap = remember(resep.idResep) {
        mutableStateMapOf<Int, Int>().apply {
            resep.details.forEach { put(it.idObat, it.jumlahResep) }
        }
    }

    if (showDeferDialog) {
        AlertDialog(
            onDismissRequest = { showDeferDialog = false },
            title = { Text("Defer E-Resep #${resep.idResep} (tertunda)", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = deferNote,
                    onValueChange = { deferNote = it },
                    label = { Text("Revision note for Doctor") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { onDefer(deferNote); showDeferDialog = false }, enabled = deferNote.trim().length >= 3) {
                    Text("Set Tertunda")
                }
            },
            dismissButton = { TextButton(onClick = { showDeferDialog = false }) { Text("Cancel") } }
        )
    }

    if (confirmHandover) {
        ConfirmActionDialog(
            title = "Handover Medicine",
            message = "Confirm physical medicine handover for E-Resep #${resep.idResep} and mark status selesai?",
            confirmText = "Handover",
            onConfirm = { confirmHandover = false; onHandover() },
            onDismiss = { confirmHandover = false }
        )
    }

    ClinicCard {
        val patient = resep.kunjungan?.pasien
        val paid = resep.kunjungan?.transaksi?.statusBayar == "lunas"

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("E-Resep #${resep.idResep} • ${patient?.nama ?: "Visit #${resep.idKunjungan}"}", style = MaterialTheme.typography.titleMedium)
                Text(resep.tglResep, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(resep.statusTebus)
                StatusBadge(if (paid) "lunas" else "belum_lunas")
            }
        }

        if (!patient?.alergiObat.isNullOrBlank() && !patient?.alergiObat.equals("Tidak ada", true)) {
            Spacer(Modifier.height(4.dp))
            Text("${s.allergy}: ${patient?.alergiObat}", color = StatusDangerFg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(8.dp))
        resep.details.forEach { d ->
            val batchLabel = d.batch?.let { "${it.noBatch} (Exp ${it.tglExpired})" } ?: "Unallocated"
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("• ${d.obat?.namaObat ?: "Obat #${d.idObat}"}", fontWeight = FontWeight.Medium)
                    Text("Rx: ${d.jumlahResep} | Redeemed: ${d.jumlahTebus} • $batchLabel", style = MaterialTheme.typography.bodySmall)
                }
                if (mode == "sebagian" && (resep.statusTebus == "baru" || resep.statusTebus == "tertunda")) {
                    val cur = partialQtyMap[d.idObat] ?: d.jumlahResep
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (cur > 0) partialQtyMap[d.idObat] = cur - 1 }) { Icon(Icons.Default.RemoveCircleOutline, null) }
                        Text("$cur", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { if (cur < d.jumlahResep) partialQtyMap[d.idObat] = cur + 1 }) { Icon(Icons.Default.AddCircleOutline, null) }
                    }
                }
            }
        }

        if (resep.statusTebus == "baru" || resep.statusTebus == "tertunda") {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = mode == "penuh", onClick = { mode = "penuh" }, label = { Text(s.modeFull) })
                FilterChip(selected = mode == "sebagian", onClick = { mode = "sebagian" }, label = { Text(s.modePartial) })
                FilterChip(selected = mode == "luar", onClick = { mode = "luar" }, label = { Text(s.modeOutside) })
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val items = resep.details.map { d ->
                        val qtyTebus = when (mode) {
                            "luar" -> 0
                            "sebagian" -> (partialQtyMap[d.idObat] ?: 0).coerceIn(0, d.jumlahResep)
                            else -> d.jumlahResep
                        }
                        FefoAllocationItem(d.idObat, d.jumlahResep, qtyTebus, d.aturanPakai)
                    }
                    onValidate(mode, items)
                }) { Text(s.allocateFefo) }

                OutlinedButton(
                    onClick = { showDeferDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDangerFg)
                ) { Text(s.defer) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (resep.statusTebus == "diproses") {
                Button(onClick = { confirmHandover = true }, enabled = paid) {
                    Text(if (paid) s.handoverMedicine else s.awaitingCashier)
                }
            }
            OutlinedButton(onClick = onPrintCopy) {
                Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.copyRecipe)
            }
        }
    }
}
