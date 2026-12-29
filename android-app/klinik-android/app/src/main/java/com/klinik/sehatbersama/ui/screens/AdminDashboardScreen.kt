package com.klinik.sehatbersama.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.data.model.*
import com.klinik.sehatbersama.ui.components.*
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.theme.*
import com.klinik.sehatbersama.ui.viewmodel.AdminUiState
import com.klinik.sehatbersama.ui.viewmodel.AdminViewModel

private val STAFF_ROLES = listOf("admin", "pendaftaran", "dokter", "apoteker", "kasir", "pemilik")
private val MED_UNITS = listOf("tablet", "kapsul", "botol", "strip", "sirup", "salep")
private val OPNAME_REASONS = listOf("rusak", "kedaluwarsa", "selisih hitung")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onLogout: () -> Unit,
    vm: AdminViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    // Modal sheet triggers
    var showCreateStaff by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffUser?>(null) }
    var deactivateConfirm by remember { mutableStateOf<StaffUser?>(null) }
    var activateConfirm by remember { mutableStateOf<StaffUser?>(null) }

    var showCreateMed by remember { mutableStateOf(false) }
    var editingMed by remember { mutableStateOf<ObatStockSummary?>(null) }
    var deleteMedConfirm by remember { mutableStateOf<ObatStockSummary?>(null) }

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

    deactivateConfirm?.let { user ->
        ConfirmActionDialog(
            title = "Deactivate Staff",
            message = "Deactivate ${user.namaLengkap} (@${user.username})? They will no longer be able to log in.",
            confirmText = "Deactivate",
            isDanger = true,
            onConfirm = { vm.deactivateUser(user.idUser); deactivateConfirm = null },
            onDismiss = { deactivateConfirm = null }
        )
    }

    activateConfirm?.let { user ->
        ConfirmActionDialog(
            title = "Activate Staff",
            message = "Reactivate ${user.namaLengkap} (@${user.username}) so they can sign in again?",
            confirmText = s.activate,
            isDanger = false,
            onConfirm = { vm.activateUser(user.idUser); activateConfirm = null },
            onDismiss = { activateConfirm = null }
        )
    }

    deleteMedConfirm?.let { med ->
        ConfirmActionDialog(
            title = "Delete Medicine",
            message = "Delete ${med.namaObat}? Deletion is blocked if linked to batches or prescriptions.",
            confirmText = "Delete",
            isDanger = true,
            onConfirm = { vm.deleteObat(med.idObat); deleteMedConfirm = null },
            onDismiss = { deleteMedConfirm = null }
        )
    }

    if (showCreateStaff || editingStaff != null) {
        StaffFormSheet(
            existing = editingStaff,
            onDismiss = { showCreateStaff = false; editingStaff = null },
            onCreate = { vm.createUser(it); showCreateStaff = false },
            onUpdate = { id, req -> vm.updateUser(id, req); editingStaff = null }
        )
    }

    if (showCreateMed || editingMed != null) {
        MedicineFormSheet(
            existing = editingMed,
            onDismiss = { showCreateMed = false; editingMed = null },
            onSave = { req ->
                val cur = editingMed
                if (cur == null) vm.createObat(req) else vm.updateObat(cur.idObat, req)
                showCreateMed = false; editingMed = null
            }
        )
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
            onConfirm = { qty, reason -> vm.stockOpname(batch.idBatch, qty, reason); opnameBatch = null }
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
            when (selectedTab) {
                0 -> ExtendedFloatingActionButton(
                    onClick = { showCreateStaff = true },
                    icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                    text = { Text(s.addStaff) }
                )
                1 -> ExtendedFloatingActionButton(
                    onClick = { showCreateMed = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(s.addMedicine) }
                )
                2 -> ExtendedFloatingActionButton(
                    onClick = { showCreateBatch = true },
                    icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
                    text = { Text(s.addBatch) }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Group, null) }, label = { Text(s.tabStaff) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Medication, null) }, label = { Text(s.tabMedicines) })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Inventory, null) }, label = { Text(s.tabBatches) })
                NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.History, null) }, label = { Text(s.tabLogs) })
            }
        }
    ) { pad ->
        Box(modifier = Modifier.padding(pad).fillMaxSize()) {
            when (selectedTab) {
                0 -> AdminStaffList(
                    state = state,
                    onEdit = { editingStaff = it },
                    onDeactivate = { deactivateConfirm = it },
                    onActivate = { activateConfirm = it }
                )
                1 -> AdminMedicineList(state, onEdit = { editingMed = it }, onDelete = { deleteMedConfirm = it })
                2 -> AdminBatchList(state, onOpname = { opnameBatch = it })
                3 -> AdminLogsList(state)
            }
        }
    }
}

@Composable
private fun AdminStaffList(
    state: AdminUiState,
    onEdit: (StaffUser) -> Unit,
    onDeactivate: (StaffUser) -> Unit,
    onActivate: (StaffUser) -> Unit
) {
    val s = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(state.users, key = { it.idUser }) { user ->
            ClinicCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.namaLengkap, style = MaterialTheme.typography.titleMedium)
                        Text("@${user.username} • ${user.role.uppercase()}${user.spesialisasi?.let { " ($it)" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusBadge(user.statusAktif)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onEdit(user) }) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.edit)
                    }
                    if (user.statusAktif == "aktif") {
                        OutlinedButton(
                            onClick = { onDeactivate(user) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDangerFg)
                        ) { Text(s.deactivate) }
                    } else {
                        Button(onClick = { onActivate(user) }) {
                            Text(s.activate)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMedicineList(state: AdminUiState, onEdit: (ObatStockSummary) -> Unit, onDelete: (ObatStockSummary) -> Unit) {
    val s = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(state.medicines, key = { it.idObat }) { med ->
            ClinicCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(med.namaObat, style = MaterialTheme.typography.titleMedium)
                        Text("${formatRupiah(med.hargaJual)} / ${med.satuan} • Min: ${med.stokMinimal}", style = MaterialTheme.typography.bodySmall)
                        Text("${s.activeStock}: ${med.totalStokAktif} ${med.satuan}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    StatusBadge(med.statusStok)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onEdit(med) }) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.edit)
                    }
                    OutlinedButton(
                        onClick = { onDelete(med) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDangerFg)
                    ) { Text(s.delete) }
                }
            }
        }
    }
}

@Composable
private fun AdminBatchList(state: AdminUiState, onOpname: (BatchObat) -> Unit) {
    val s = LocalAppStrings.current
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
                    OutlinedButton(onClick = { onOpname(b) }, enabled = b.stokTersedia > 0) {
                        Text(s.opname)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLogsList(state: AdminUiState) {
    val s = LocalAppStrings.current
    var logMode by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(14.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = logMode == 0, onClick = { logMode = 0 }, label = { Text(s.lowStockAlerts) })
            FilterChip(selected = logMode == 1, onClick = { logMode = 1 }, label = { Text(s.diagnosisAudit) })
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (logMode == 0) {
                val alerts = state.logs?.logPeringatan ?: emptyList()
                if (alerts.isEmpty()) {
                    item { EmptyStateView(Icons.Default.CheckCircle, "No Stock Alerts", "All medicines are above minimum threshold.") }
                } else {
                    items(alerts, key = { it.idLog }) { a ->
                        ClinicCard {
                            Text(a.pesanPeringatan, fontWeight = FontWeight.Medium)
                            Text(a.tglLog, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                val audits = state.logs?.logAuditRm ?: emptyList()
                if (audits.isEmpty()) {
                    item { EmptyStateView(Icons.Default.History, "No Audit Records", "No diagnosis revisions have been logged yet.") }
                } else {
                    items(audits, key = { it.idAudit }) { a ->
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffFormSheet(
    existing: StaffUser?,
    onDismiss: () -> Unit,
    onCreate: (CreateUserRequest) -> Unit,
    onUpdate: (Int, UpdateUserRequest) -> Unit
) {
    var username by remember(existing) { mutableStateOf(existing?.username ?: "") }
    var fullName by remember(existing) { mutableStateOf(existing?.namaLengkap ?: "") }
    var role by remember(existing) { mutableStateOf(existing?.role ?: "pendaftaran") }
    var spec by remember(existing) { mutableStateOf(existing?.spesialisasi ?: "") }
    var password by remember(existing) { mutableStateOf("") }
    var confirmPassword by remember(existing) { mutableStateOf("") }
    val passwordNeedsConfirm = existing == null || password.isNotBlank()
    val passwordsMatch = !passwordNeedsConfirm || (password.length >= 6 && password == confirmPassword)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Create Staff Account" else "Edit Staff Account", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            ClinicDropdown("Role (1 Account = 1 Role)", STAFF_ROLES, role, { it.uppercase() }, { role = it })
            if (role == "dokter") {
                OutlinedTextField(spec, { spec = it }, label = { Text("Specialization (e.g. Dokter Umum)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(
                password,
                { password = it },
                label = { Text(if (existing == null) "Password (min 6 chars)" else "New Password (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (passwordNeedsConfirm) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    isError = confirmPassword.isNotEmpty() && password != confirmPassword,
                    supportingText = {
                        if (confirmPassword.isNotEmpty() && password != confirmPassword) {
                            Text("Passwords do not match", color = StatusDangerFg)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Button(
                onClick = {
                    if (existing == null) {
                        onCreate(CreateUserRequest(username.trim(), fullName.trim(), role, spec.ifBlank { null }, password))
                    } else {
                        onUpdate(existing.idUser, UpdateUserRequest(username.trim(), fullName.trim(), role, spec.ifBlank { null }, existing.statusAktif, password.ifBlank { null }))
                    }
                },
                enabled = username.isNotBlank() && fullName.isNotBlank() && passwordsMatch,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(if (existing == null) "Create Staff" else "Save Changes") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicineFormSheet(
    existing: ObatStockSummary?,
    onDismiss: () -> Unit,
    onSave: (ObatRequest) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.namaObat ?: "") }
    var unit by remember(existing) { mutableStateOf(existing?.satuan ?: "tablet") }
    var price by remember(existing) { mutableStateOf(existing?.hargaJual?.toInt()?.toString() ?: "") }
    var minStock by remember(existing) { mutableStateOf(existing?.stokMinimal?.toString() ?: "10") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Add Master Medicine" else "Edit Medicine", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it }, label = { Text("Medicine Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            ClinicDropdown("Unit", MED_UNITS, unit, { it }, { unit = it })
            OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("Selling Price (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(minStock, { minStock = it.filter(Char::isDigit) }, label = { Text("Minimum Stock Threshold") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSave(ObatRequest(name.trim(), unit, price.toDoubleOrNull() ?: 0.0, minStock.toIntOrNull() ?: 10)) },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Save Medicine") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchFormSheet(
    medicines: List<ObatStockSummary>,
    onDismiss: () -> Unit,
    onSave: (CreateBatchRequest) -> Unit
) {
    var selectedMed by remember(medicines) { mutableStateOf(medicines.firstOrNull()) }
    var noBatch by remember { mutableStateOf("") }
    var expDate by remember { mutableStateOf("2027-12-31") }
    var qty by remember { mutableStateOf("50") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Record New Medicine Batch", style = MaterialTheme.typography.titleLarge)
            ClinicDropdown("Medicine", medicines, selectedMed, { "${it.namaObat} (${it.satuan})" }, { selectedMed = it })
            OutlinedTextField(noBatch, { noBatch = it }, label = { Text("Batch Number (e.g. PCT-2026-09)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            DatePickerField("Expiry Date (> today)", expDate, { expDate = it })
            OutlinedTextField(qty, { qty = it.filter(Char::isDigit) }, label = { Text("Initial Stock (> 0)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val med = selectedMed ?: return@Button
                    onSave(CreateBatchRequest(med.idObat, noBatch.trim(), expDate, qty.toIntOrNull() ?: 0))
                },
                enabled = selectedMed != null && noBatch.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Save Batch") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun OpnameDialog(
    batch: BatchObat,
    onDismiss: () -> Unit,
    onConfirm: (Int, String) -> Unit
) {
    var qty by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("rusak") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Opname • ${batch.noBatch}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${batch.obat?.namaObat ?: "Medicine"} (Available: ${batch.stokTersedia})", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it.filter(Char::isDigit) },
                    label = { Text("Reduction Qty (1..${batch.stokTersedia})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Text("Reason:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OPNAME_REASONS.forEach { r ->
                        FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(qty.toIntOrNull() ?: 0, reason) }) { Text("Save Opname") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
