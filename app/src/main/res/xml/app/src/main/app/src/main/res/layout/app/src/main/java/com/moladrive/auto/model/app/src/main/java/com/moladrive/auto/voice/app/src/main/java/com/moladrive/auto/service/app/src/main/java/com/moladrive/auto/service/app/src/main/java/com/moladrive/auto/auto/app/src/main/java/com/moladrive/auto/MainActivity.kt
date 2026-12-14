package com.moladrive.auto

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.moladrive.auto.databinding.ActivityMainBinding
import com.moladrive.auto.model.DriveState
import com.moladrive.auto.service.MolaEngine
import com.moladrive.auto.service.MolaMediaService
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        sendServiceAction(MolaMediaService.ACTION_SPEAK_STATUS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestRequiredPermissions()
        setupClickListeners()
        observeMolaState()
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun setupClickListeners() {
        binding.btnStartDrive.setOnClickListener {
            sendServiceAction(MolaMediaService.ACTION_START_DRIVE)
        }
        binding.btnTakeBreak.setOnClickListener {
            sendServiceAction(MolaMediaService.ACTION_TAKE_BREAK)
        }
        binding.btnToggleMode.setOnClickListener {
            sendServiceAction(MolaMediaService.ACTION_TOGGLE_MODE)
        }
        binding.btnSpeakStatus.setOnClickListener {
            sendServiceAction(MolaMediaService.ACTION_SPEAK_STATUS)
        }
        binding.btnStopDrive.setOnClickListener {
            sendServiceAction(MolaMediaService.ACTION_STOP_RESET)
        }
    }

    private fun observeMolaState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                MolaEngine.status.collect { st ->
                    val h = st.driveSeconds / 3600L
                    val m = (st.driveSeconds % 3600L) / 60L
                    val s = st.driveSeconds % 60L
                    binding.txtDriveTimer.text = String.format(
                        Locale.US,
                        "Sürüş Süresi: %02d:%02d:%02d",
                        h, m, s
                    )

                    binding.txtStateBadge.text = when (st.state) {
                        DriveState.IDLE -> "DURUM: HAZIR"
                        DriveState.DRIVING -> "DURUM: SÜRÜŞ AKTİF"
                        DriveState.BREAK_REQUIRED -> "DURUM: MOLA ZORUNLU!"
                        DriveState.ON_BREAK -> "DURUM: MOLADASINIZ (${st.remainingBreakMinutes} dk kaldı)"
                    }

                    binding.txtBreakCountdown.text = if (st.state == DriveState.ON_BREAK) {
                        "Kalan Dinlenme Süresi: ${st.remainingBreakMinutes} dk"
                    } else {
                        "Sonraki Molaya Kalan: ${st.remainingDriveMinutes} dk"
                    }

                    binding.txtSpeedInfo.text = String.format(
                        Locale.US,
                        "Anlık Hız: %d km/s | Toplam Mesafe: %.1f km",
                        st.currentSpeedKmh.toInt(),
                        st.totalDistanceKm
                    )

                    binding.txtRuleMode.text = "Kural Modu: ${st.ruleMode.label}"
                    binding.txtLastVoice.text = "Son Sesli Mesaj: ${st.lastVoiceMessage}"
                }
            }
        }
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, MolaMediaService::class.java).apply {
            this.action = action
        }
        ContextCompat.startForegroundService(this, intent)
    }
}
