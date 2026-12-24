package com.smishguard.app

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.smishguard.app.data.SmsRepository
import com.smishguard.app.ui.MainViewModel
import com.smishguard.app.ui.SmishGuardApp
import com.smishguard.app.ui.SmishGuardTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            vm.onPermissionResult()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SmsRepository.hasPermission(this)) requestPermissions()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(15_000)
                    if (vm.state.value.serverUrl.isBlank()) continue
                    if (vm.state.value.connected == false) vm.refresh() else vm.checkServer()
                }
            }
        }
        setContent {
            SmishGuardTheme(vm.state.collectAsStateWithLifecycle().value.darkMode) {
                SmishGuardApp(vm = vm, onRequestPermission = ::requestPermissions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    private fun requestPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS,
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        permissionLauncher.launch(perms.toTypedArray())
    }
}
