package com.klinik.sehatbersama

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.klinik.sehatbersama.data.remote.NetworkModule
import com.klinik.sehatbersama.ui.i18n.EnglishStrings
import com.klinik.sehatbersama.ui.i18n.IndonesianStrings
import com.klinik.sehatbersama.ui.i18n.LanguageManager
import com.klinik.sehatbersama.ui.i18n.LocalAppStrings
import com.klinik.sehatbersama.ui.screens.*
import com.klinik.sehatbersama.ui.theme.KlinikTheme
import com.klinik.sehatbersama.ui.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NetworkModule.init(applicationContext)
        LanguageManager.init()

        setContent {
            val lang by LanguageManager.language.collectAsState()
            val strings = if (lang == "en") EnglishStrings else IndonesianStrings

            CompositionLocalProvider(LocalAppStrings provides strings) {
                KlinikTheme {
                    ClinicAppRoot()
                }
            }
        }
    }
}

/**
 * Automatically routes the authenticated user to their exact single-role dashboard
 * (Strict 1 Account = 1 Role policy).
 */
@Composable
fun ClinicAppRoot(authViewModel: AuthViewModel = viewModel()) {
    val authState by authViewModel.state.collectAsState()

    when (authState.loggedInRole) {
        null -> LoginScreen(authViewModel = authViewModel)
        "admin" -> AdminDashboardScreen(onLogout = { authViewModel.logout() })
        "pendaftaran" -> RegistrationScreen(onLogout = { authViewModel.logout() })
        "dokter" -> DoctorDashboardScreen(onLogout = { authViewModel.logout() })
        "apoteker" -> PharmacistDashboardScreen(onLogout = { authViewModel.logout() })
        "kasir" -> CashierScreen(onLogout = { authViewModel.logout() })
        "pemilik" -> OwnerReportScreen(onLogout = { authViewModel.logout() })
        else -> LoginScreen(authViewModel = authViewModel)
    }
}
