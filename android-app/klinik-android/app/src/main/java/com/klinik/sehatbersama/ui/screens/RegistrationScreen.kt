package com.klinik.sehatbersama.ui.screens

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
import com.klinik.sehatbersama.data.model.DoctorSummary
import com.klinik.sehatbersama.data.model.Pasien
import com.klinik.sehatbersama.data.model.PatientRequest
import com.klinik.sehatbersama.data.model.QueueItem
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.RegistrationViewModel
import com.klinik.sehatbersama.util.PdfPrintHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationScreen(
    onLogout: () -> Unit,
    vm: RegistrationViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var visitFilter by remember { mutableStateOf("semua") }

    var showCreatePatient by remember { mutableStateOf(false) }
    var editingPatient by remember { mutableStateOf<Pasien?>(null) }
    var createVisitForPatient by remember { mutableStateOf<Pasien?>(null) }
    var cancelConfirmVisit by remember { mutableStateOf<QueueItem?>(null) }

    LaunchedEffect(Unit) { vm.loadAll() }

    LaunchedEffect(state.message, state.error) {
        val msg = state.error ?: state.message
        if (msg != null) {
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

    if (showCreatePatient || editingPatient != null) {
        PatientFormSheet(
            existing = editingPatient,
            onDismiss = { showCreatePatient = false; editingPatient = null },
            onSave = { req ->
                val cur = editingPatient
                if (cur == null) vm.registerPatient(req) else vm.updatePatient(cur.idPasien, req)
                showCreatePatient = false; editingPatient = null
            }
        )
    }

    createVisitForPatient?.let { patient ->
        CreateVisitSheet(
            patient = patient,
            doctors = state.doctors,
            onDismiss = { createVisitForPatient = null },
            onConfirm = { docId, keluhan ->
                vm.createVisit(patient.idPasien, docId, keluhan.ifBlank { null })
                createVisitForPatient = null
            }
        )
    }

    cancelConfirmVisit?.let { visit ->
        ConfirmActionDialog(
            title = "Cancel Visit #${visit.idKunjungan}",
            message = "Cancel waiting visit for ${visit.namaPasien} with ${visit.namaDokter}?",
            confirmText = "Cancel Visit",
            isDanger = true,
            onConfirm = { vm.cancelVisit(visit.idKunjungan); cancelConfirmVisit = null },
            onDismiss = { cancelConfirmVisit = null }
        )
    }

    Scaffold(
        containerColor = ClinicalBg,
        snackbarHost = { ClinicSnackbarHost(snackbarHostState) },
        topBar = {
            ClinicTopBar(
                title = "Klinik Pratama Sehat Bersama",
                isLoading = state.isLoading,
                onRefresh = { vm.loadAll(search.ifBlank { null }) },
                onLogout = onLogout
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showCreatePatient = true },
                    icon = { Icon(Icons.Default.PersonAdd, null) },
                    text = { Text(s.newPatient) }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.People, null) }, label = { Text(s.tabPatients) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.EventNote, null) }, label = { Text(s.tabVisitsLetters) })
            }
        }
    ) { pad ->
        Column(modifier = Modifier.padding(pad).fillMaxSize()) {
            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp, 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(s.searchPatientHint) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { vm.loadAll(search.ifBlank { null }) }) { Text(s.search) }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.patients.isEmpty()) {
                        item { EmptyStateView(Icons.Default.People, "No Patients Found", "Tap 'New Patient' to register a patient.") }
                    } else {
                        items(state.patients, key = { it.idPasien }) { p ->
                            ClinicCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.nama, style = MaterialTheme.typography.titleMedium)
                                        Text("NIK: ${p.nik} • DOB: ${p.tglLahir}", style = MaterialTheme.typography.bodySmall)
                                        Text("Phone: ${p.noTelp ?: "-"} • ${p.alamat ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (!p.alergiObat.isNullOrBlank() && !p.alergiObat.equals("Tidak ada", true)) {
                                        StatusBadge("Alergi")
                                    }
                                }
                                if (!p.alergiObat.isNullOrBlank() && !p.alergiObat.equals("Tidak ada", true)) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Allergy: ${p.alergiObat}", color = StatusDangerFg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { createVisitForPatient = p }) {
                                        Icon(Icons.Default.AddCircleOutline, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.createVisit)
                                    }
                                    OutlinedButton(onClick = { editingPatient = p }) {
                                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.edit)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val vFilters = listOf(
                        "semua" to s.all,
                        "menunggu" to s.stMenunggu,
                        "diperiksa" to s.stDiperiksa,
                        "selesai" to s.stSelesai,
                        "batal" to s.stBatal
                    )
                    vFilters.forEach { (key, label) ->
                        FilterChip(selected = visitFilter == key, onClick = { visitFilter = key }, label = { Text(s.toTabCase(label), maxLines = 1) })
                    }
                }
                val filtered = state.visits.filter { visitFilter == "semua" || it.statusKunjungan.equals(visitFilter, true) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item { EmptyStateView(Icons.Default.EventNote, "No Visits", "No visits match the selected filter.") }
                    } else {
                        items(filtered, key = { it.idKunjungan }) { visit ->
                            ClinicCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Visit #${visit.idKunjungan} • ${visit.namaPasien}", style = MaterialTheme.typography.titleMedium)
                                        Text("${visit.namaDokter} • ${visit.tanggalKunjungan} ${visit.waktuDaftar}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadge(visit.statusKunjungan)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (visit.statusKunjungan == "menunggu") {
                                        OutlinedButton(
                                            onClick = { cancelConfirmVisit = visit },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDangerFg)
                                        ) { Text(s.cancelVisit) }
                                    }
                                    if (visit.statusKunjungan == "selesai") {
                                        Button(onClick = { vm.fetchMedicalLetter(visit.idKunjungan, "surat_sakit") }) {
                                            Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(s.sickLetter)
                                        }
                                        OutlinedButton(onClick = { vm.fetchMedicalLetter(visit.idKunjungan, "rujukan") }) {
                                            Text(s.referralLetter)
                                        }
                                    }
                                }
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
private fun PatientFormSheet(
    existing: Pasien?,
    onDismiss: () -> Unit,
    onSave: (PatientRequest) -> Unit
) {
    var nik by remember(existing) { mutableStateOf(existing?.nik ?: "") }
    var nama by remember(existing) { mutableStateOf(existing?.nama ?: "") }
    var dob by remember(existing) { mutableStateOf(existing?.tglLahir ?: "1995-05-10") }
    var alamat by remember(existing) { mutableStateOf(existing?.alamat ?: "") }
    // Normalize existing phone into digits after +62 (Indonesia national standard: 9..13 digits after +62)
    var phoneDigits by remember(existing) {
        val raw = (existing?.noTelp ?: "").replace(Regex("[^0-9]"), "")
        val stripped = when {
            raw.startsWith("62") -> raw.removePrefix("62")
            raw.startsWith("0") -> raw.removePrefix("0")
            else -> raw
        }
        mutableStateOf(stripped.take(13))
    }
    val phoneValid = phoneDigits.length in 9..13
    var alergi by remember(existing) { mutableStateOf(existing?.alergiObat ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Register New Patient" else "Edit Patient Profile", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = nik,
                onValueChange = { if (it.length <= 16) nik = it.filter(Char::isDigit) },
                label = { Text("NIK (16 digits)") },
                supportingText = { Text("${nik.length}/16 digits") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(nama, { nama = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            DatePickerField("Date of Birth (<= today)", dob, { dob = it })
            OutlinedTextField(alamat, { alamat = it }, label = { Text("Address (alamat)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = phoneDigits,
                onValueChange = { input ->
                    val clean = input.filter(Char::isDigit).removePrefix("62").removePrefix("0")
                    if (clean.length <= 13) phoneDigits = clean
                },
                label = { Text("Phone Number (Indonesia +62)") },
                prefix = { Text("+62 ") },
                isError = phoneDigits.isNotEmpty() && !phoneValid,
                supportingText = {
                    Text(
                        text = if (phoneDigits.isNotEmpty() && !phoneValid)
                            "Must be 9–13 digits after +62 (${phoneDigits.length}/13)"
                        else
                            "${phoneDigits.length}/9–13 digits (e.g. +62 81234567890)",
                        color = if (phoneDigits.isNotEmpty() && !phoneValid) StatusDangerFg else ClinicalMuted
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(alergi, { alergi = it }, label = { Text("Drug Allergies (optional, e.g. Amoxicillin)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSave(PatientRequest(nik, nama.trim(), dob, alamat.trim(), "+62$phoneDigits", alergi.trim().ifBlank { null })) },
                enabled = nik.length == 16 && nama.isNotBlank() && alamat.isNotBlank() && phoneValid,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(if (existing == null) "Register Patient" else "Save Changes") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateVisitSheet(
    patient: Pasien,
    doctors: List<DoctorSummary>,
    onDismiss: () -> Unit,
    onConfirm: (Int, String) -> Unit
) {
    var selectedDoctor by remember(doctors) { mutableStateOf(doctors.firstOrNull()) }
    var keluhan by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Create Visit for ${patient.nama}", style = MaterialTheme.typography.titleLarge)
            ClinicDropdown(
                label = "Assign Active Doctor",
                options = doctors,
                selected = selectedDoctor,
                optionLabel = { "${it.namaLengkap} (${it.spesialisasi ?: "Dokter Umum"})" },
                onSelected = { selectedDoctor = it }
            )
            OutlinedTextField(
                value = keluhan,
                onValueChange = { keluhan = it },
                label = { Text("Initial Complaint (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { selectedDoctor?.let { onConfirm(it.idUser, keluhan) } },
                enabled = selectedDoctor != null,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Confirm & Add to Queue") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
