package com.klinik.sehatbersama.ui.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.data.model.Kunjungan
import com.klinik.sehatbersama.data.model.ObatStockSummary
import com.klinik.sehatbersama.data.model.PrescriptionDraftItem
import com.klinik.sehatbersama.data.model.QueueItem
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.DoctorViewModel
import com.klinik.sehatbersama.util.PdfPrintHelper
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorDashboardScreen(
    onLogout: () -> Unit,
    vm: DoctorViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Active Queue, 1 = Completed
    var completedFilter by remember { mutableStateOf("all") } // all | today | week | month
    var completedSearch by remember { mutableStateOf("") }
    var activeVisitId by remember { mutableStateOf<Int?>(null) }
    val activeVisit = state.queue.find { it.idKunjungan == activeVisitId }
    var showHistorySheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadDashboard() }

    LaunchedEffect(state.message, state.error) {
        val msg = state.error ?: state.message
        if (msg != null) {
            if (state.message != null) {
                Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
            }
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    LaunchedEffect(state.medicalLetter) {
        state.medicalLetter?.let {
            PdfPrintHelper.printMedicalLetter(context, it)
            vm.clearMedicalLetter()
        }
    }

    // Automatic Allergy Warning Pop-up Dialog
    state.allergyWarningMessage?.let { warning ->
        AlertDialog(
            onDismissRequest = { vm.dismissAllergyDialog() },
            icon = { Icon(Icons.Default.Warning, null, tint = StatusDangerFg) },
            title = { Text("ALLERGY WARNING", color = StatusDangerFg, fontWeight = FontWeight.Bold) },
            text = { Text(warning) },
            confirmButton = {
                Button(
                    onClick = { vm.dismissAllergyDialog() },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerFg)
                ) { Text("Change Medicine") }
            }
        )
    }

    // Patient Medical History Bottom Sheet
    if (showHistorySheet) {
        PatientHistorySheet(
            history = state.patientHistory,
            onDismiss = { showHistorySheet = false }
        )
    }

    // Active Examination + Diagnosis Revision + Paperless E-Resep Bottom Sheet
    activeVisit?.let { visit ->
        DoctorExamSheet(
            visit = visit,
            medicines = state.medicines,
            onDismiss = { activeVisitId = null },
            onViewHistory = { vm.loadPatientHistory(visit.idPasien); showHistorySheet = true },
            onSaveEmr = { k, d, t, st ->
                vm.saveExamination(visit.idKunjungan, k, d, t, st)
                activeVisitId = null
            },
            onReviseDiagnosis = { newDiag ->
                vm.reviseDiagnosis(visit.idKunjungan, newDiag)
                activeVisitId = null
            },
            onSubmitEResep = { items ->
                vm.submitPaperlessEResep(visit.idKunjungan, items)
                activeVisitId = null
            }
        )
    }

    Scaffold(
        containerColor = ClinicalBg,
        snackbarHost = { ClinicSnackbarHost(snackbarHostState) },
        topBar = {
            ClinicTopBar(
                title = "Klinik Pratama Sehat Bersama",
                isLoading = state.isLoading,
                onRefresh = { vm.loadDashboard() },
                onLogout = onLogout
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.MedicalServices, null) }, label = { Text(s.tabActiveQueue) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.AssignmentTurnedIn, null) }, label = { Text(s.tabCompletedToday) })
            }
        }
    ) { pad ->
        val activeList = state.queue.filter { it.statusKunjungan == "menunggu" || it.statusKunjungan == "diperiksa" }
        val todayDate = remember { LocalDate.now() }
        val completedList = state.queue
            .filter { it.statusKunjungan == "selesai" }
            .filter { item ->
                val d = try { LocalDate.parse(item.tanggalKunjungan) } catch (_: Exception) { null }
                when (completedFilter) {
                    "today" -> d == todayDate
                    "week" -> d != null && !d.isBefore(todayDate.minusDays(7))
                    "month" -> d != null && !d.isBefore(todayDate.minusDays(30))
                    else -> true
                }
            }
            .filter { item ->
                completedSearch.isBlank() ||
                    item.namaPasien.contains(completedSearch, ignoreCase = true) ||
                    item.nik.contains(completedSearch, ignoreCase = true)
            }
        val displayList = if (selectedTab == 0) activeList else completedList

        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = completedSearch,
                            onValueChange = { completedSearch = it },
                            placeholder = { Text(s.searchPatientHint) },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val cFilters = if (s.langCode == "id") {
                                listOf("all" to "Semua", "today" to "Hari Ini", "week" to "7 Hari", "month" to "30 Hari")
                            } else {
                                listOf("all" to "All", "today" to "Today", "week" to "7 Days", "month" to "30 Days")
                            }
                            cFilters.forEach { (key, label) ->
                                FilterChip(
                                    selected = completedFilter == key,
                                    onClick = { completedFilter = key },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }
            val lowMeds = state.lowStock?.lowStockMedicines ?: emptyList()
            if (lowMeds.isNotEmpty()) {
                item {
                    ClinicCard(containerColor = StatusWarningBg) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Warning, null, tint = StatusWarningFg, modifier = Modifier.size(18.dp))
                            Text(s.lowStockBanner, fontWeight = FontWeight.Bold, color = StatusWarningFg)
                        }
                        Spacer(Modifier.height(4.dp))
                        lowMeds.forEach { m ->
                            Text("• ${m.namaObat}: ${m.totalStokAktif} ${m.satuan} left (min ${m.stokMinimal})", style = MaterialTheme.typography.bodySmall, color = StatusWarningFg)
                        }
                    }
                }
            }

            if (displayList.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = if (selectedTab == 0) Icons.Default.MedicalServices else Icons.Default.AssignmentTurnedIn,
                        title = if (selectedTab == 0) "No Waiting Patients" else "No Completed Visits Today",
                        subtitle = if (selectedTab == 0) "New visits registered to you will appear here." else "Finished visits appear here for Sick Letter / Referral printing."
                    )
                }
            } else {
                items(displayList, key = { it.idKunjungan }) { item ->
                    ClinicCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Visit #${item.idKunjungan} • ${item.namaPasien}", style = MaterialTheme.typography.titleMedium)
                                Text("NIK: ${item.nik} • ${item.waktuDaftar}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusBadge(item.statusKunjungan)
                        }
                        if (!item.alergiObat.isNullOrBlank() && !item.alergiObat.equals("Tidak ada", true)) {
                            Spacer(Modifier.height(4.dp))
                            Text("Allergy: ${item.alergiObat}", color = StatusDangerFg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.statusKunjungan != "selesai") {
                                Button(onClick = { activeVisitId = item.idKunjungan }) {
                                    Text(s.examineEResep)
                                }
                            } else {
                                Button(onClick = { vm.fetchMedicalLetter(item.idKunjungan, "surat_sakit") }) {
                                    Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.sickLetter)
                                }
                                OutlinedButton(onClick = { vm.fetchMedicalLetter(item.idKunjungan, "rujukan") }) {
                                    Text(s.referralLetter)
                                }
                            }
                            OutlinedButton(onClick = { vm.loadPatientHistory(item.idPasien); showHistorySheet = true }) {
                                Text(s.history)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DoctorExamSheet(
    visit: QueueItem,
    medicines: List<ObatStockSummary>,
    onDismiss: () -> Unit,
    onViewHistory: () -> Unit,
    onSaveEmr: (String, String, String, String) -> Unit,
    onReviseDiagnosis: (String) -> Unit,
    onSubmitEResep: (List<PrescriptionDraftItem>) -> Unit
) {
    var keluhan by remember(visit.idKunjungan) { mutableStateOf(visit.keluhan ?: "") }
    var diagnosis by remember(visit.idKunjungan) { mutableStateOf(visit.diagnosis ?: "") }
    var tindakan by remember(visit.idKunjungan) { mutableStateOf(visit.tindakan ?: "") }

    var selectedMed by remember(medicines) { mutableStateOf(medicines.firstOrNull()) }
    var qtyText by remember { mutableStateOf("10") }
    var aturanText by remember { mutableStateOf("3x1 sesudah makan") }
    val draftItems = remember(visit.idKunjungan) { mutableStateListOf<PrescriptionDraftItem>() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("EMR • ${visit.namaPasien}", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onViewHistory) { Text("View History") }
            }
            if (!visit.alergiObat.isNullOrBlank() && !visit.alergiObat.equals("Tidak ada", true)) {
                ClinicCard(containerColor = StatusDangerBg) {
                    Text("Patient Allergy: ${visit.alergiObat}", color = StatusDangerFg, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedTextField(keluhan, { keluhan = it }, label = { Text("Complaint (keluhan)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(diagnosis, { diagnosis = it }, label = { Text("Diagnosis") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(tindakan, { tindakan = it }, label = { Text("Medical Action (tindakan)") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSaveEmr(keluhan, diagnosis, tindakan, "diperiksa") }, modifier = Modifier.weight(1f)) { Text("Save (Diperiksa)") }
                Button(onClick = { onSaveEmr(keluhan, diagnosis, tindakan, "selesai") }, modifier = Modifier.weight(1f)) { Text("Finish (Selesai)") }
            }

            if (visit.statusKunjungan == "diperiksa") {
                OutlinedButton(
                    onClick = { onReviseDiagnosis(diagnosis) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Revise Diagnosis (Logs to Audit Trail)") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Paperless E-Resep (Auto Allergy Check)", style = MaterialTheme.typography.titleMedium)

            ClinicDropdown(
                label = "Select Medicine",
                options = medicines,
                selected = selectedMed,
                optionLabel = { "${it.namaObat} • Stock: ${it.totalStokAktif} [${it.statusStok}]" },
                onSelected = { selectedMed = it }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(qtyText, { qtyText = it.filter(Char::isDigit) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(aturanText, { aturanText = it }, label = { Text("Dosage") }, singleLine = true, modifier = Modifier.weight(2f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("3x1 sesudah makan", "2x1 sesudah makan", "1x1 malam").forEach { preset ->
                    FilterChip(selected = aturanText == preset, onClick = { aturanText = preset }, label = { Text(preset) })
                }
            }
            OutlinedButton(onClick = {
                val med = selectedMed ?: return@OutlinedButton
                val q = qtyText.toIntOrNull() ?: 0
                if (q > 0) draftItems.add(PrescriptionDraftItem(med.idObat, q, aturanText))
            }) { Text("+ Add Medicine to E-Resep") }

            draftItems.forEachIndexed { idx, line ->
                val medName = medicines.find { it.idObat == line.idObat }?.namaObat ?: "Obat #${line.idObat}"
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${idx + 1}. $medName x${line.jumlahResep} (${line.aturanPakai})", modifier = Modifier.weight(1f))
                    IconButton(onClick = { draftItems.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = StatusDangerFg)
                    }
                }
            }

            if (draftItems.isNotEmpty()) {
                Button(
                    onClick = { onSubmitEResep(draftItems.toList()) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Send Paperless E-Resep to Pharmacy") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PatientHistorySheet(history: List<Kunjungan>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Patient Medical History", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            if (history.isEmpty()) {
                EmptyStateView(Icons.Default.History, "No Previous Visits", "This patient has no recorded medical history yet.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    items(history, key = { it.idKunjungan }) { h ->
                        ClinicCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Visit #${h.idKunjungan} • ${h.tglKunjung}", fontWeight = FontWeight.Bold)
                                StatusBadge(h.status)
                            }
                            Text("Doctor: ${h.dokter?.namaLengkap ?: "-"}", style = MaterialTheme.typography.bodySmall)
                            Text("Complaint: ${h.keluhan ?: "-"}")
                            Text("Diagnosis: ${h.diagnosis ?: "-"}", fontWeight = FontWeight.SemiBold)
                            Text("Action: ${h.tindakan ?: "-"}")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
