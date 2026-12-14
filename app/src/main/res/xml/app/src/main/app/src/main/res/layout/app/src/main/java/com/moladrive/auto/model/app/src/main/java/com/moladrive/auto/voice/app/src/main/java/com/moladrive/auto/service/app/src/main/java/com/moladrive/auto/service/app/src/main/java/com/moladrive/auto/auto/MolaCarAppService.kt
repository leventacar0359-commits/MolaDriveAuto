package com.moladrive.auto.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.content.ContextCompat
import com.moladrive.auto.model.DriveState
import com.moladrive.auto.service.MolaEngine
import com.moladrive.auto.service.MolaMediaService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Android Auto Arac Ekrani Servisi:
 * Arac multimedya ekraninda dogrudan calisir, surus suresi, mola geri sayimi,
 * hiz ve tek dokunusla Mola / Sesli Rapor butonlarini sunar.
 */
class MolaCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Gelistirici modundaki Android Auto ve tum arac unitelerine izin verir
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return MolaCarSession()
    }
}

class MolaCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return MolaDashboardScreen(carContext)
    }
}

class MolaDashboardScreen(carContext: CarContext) : Screen(carContext) {

    private val screenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var observerJob: Job? = null

    init {
        sendCommandToService(MolaMediaService.ACTION_SPEAK_STATUS)
        observerJob = screenScope.launch {
            MolaEngine.status.collect {
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val st = MolaEngine.status.value
        val hours = st.driveSeconds / 3600L
        val mins = (st.driveSeconds % 3600L) / 60L
        val secs = st.driveSeconds % 60L
        val formattedTimer = String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)

        val stateTitle = when (st.state) {
            DriveState.IDLE -> "HAZIR • Sürüş Bekleniyor"
            DriveState.DRIVING -> "SÜRÜŞ AKTİF • Süre: $formattedTimer"
            DriveState.BREAK_REQUIRED -> "MOLA UYARISI • Süreniz Doldu!"
            DriveState.ON_BREAK -> "MOLADASINIZ • Kalan: ${st.remainingBreakMinutes} dk"
        }

        val detailLine = when (st.state) {
            DriveState.ON_BREAK ->
                "Önerilen dinlenme: ${st.ruleMode.requiredBreakMinutes} dk • Mod: ${st.ruleMode.label}"
            else ->
                "Molaya Kalan: ${st.remainingDriveMinutes} dk • Hız: ${st.currentSpeedKmh.toInt()} km/s • Mesafe: ${String.format(Locale.US, "%.1f", st.totalDistanceKm)} km"
        }

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(stateTitle)
                    .addText(detailLine)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("Son Sesli Bildirim")
                    .addText(st.lastVoiceMessage)
                    .build()
            )

        val primaryAction = if (st.state == DriveState.DRIVING || st.state == DriveState.BREAK_REQUIRED) {
            Action.Builder()
                .setTitle("Molaya Geç")
                .setOnClickListener {
                    sendCommandToService(MolaMediaService.ACTION_TAKE_BREAK)
                }
                .build()
        } else {
            Action.Builder()
                .setTitle("Sürüşü Başlat")
                .setOnClickListener {
                    sendCommandToService(MolaMediaService.ACTION_START_DRIVE)
                }
                .build()
        }

        val voiceAction = Action.Builder()
            .setTitle("Sesli Oku")
            .setOnClickListener {
                sendCommandToService(MolaMediaService.ACTION_SPEAK_STATUS)
            }
            .build()

        paneBuilder.addAction(primaryAction)
        paneBuilder.addAction(voiceAction)

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("2s / 4.5s")
                    .setOnClickListener {
                        sendCommandToService(MolaMediaService.ACTION_TOGGLE_MODE)
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Sıfırla")
                    .setOnClickListener {
                        sendCommandToService(MolaMediaService.ACTION_STOP_RESET)
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("MolaDrive Auto")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actionStrip)
            .build()
    }

    private fun sendCommandToService(action: String) {
        val intent = Intent(carContext, MolaMediaService::class.java).apply {
            this.action = action
        }
        ContextCompat.startForegroundService(carContext, intent)
    }
}
