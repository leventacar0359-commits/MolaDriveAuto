            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return

        try {
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (hasFine && locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                locationManager?.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2000L,
                    5f,
                    this,
                    Looper.getMainLooper()
                )
            }
        } catch (_: Exception) {
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
        var deltaKm = 0.0
        lastLocation?.let { prev ->
            val distMeters = prev.distanceTo(location)
            if (distMeters in 1f..2000f) {
                deltaKm = distMeters / 1000.0
            }
        }
        lastLocation = location
        MolaEngine.updateLocationMetrics(speedKmh, deltaKm)
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        return BrowserRoot(ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        val items = mutableListOf(
            buildBrowsableAction(ACTION_START_DRIVE, "Sürüşü Başlat / Devam Et", "Mola sayacını başlatır"),
            buildBrowsableAction(ACTION_TAKE_BREAK, "Molaya Geç (Dinlenme Başlat)", "Dinlenme süresini sayar"),
            buildBrowsableAction(ACTION_SPEAK_STATUS, "Sesli Durum Raporu Oku", "Kalan süre ve hızı sesli söyler"),
            buildBrowsableAction(ACTION_TOGGLE_MODE, "Kural Modu Değiştir (2s / 4.5s)", "Standart veya Takograf modu"),
            buildBrowsableAction(ACTION_STOP_RESET, "Sürüşü Bitir ve Sıfırla", "Tüm sayaçları sıfırlar")
        )
        result.sendResult(items)
    }

    private fun buildBrowsableAction(id: String, title: String, subtitle: String): MediaBrowserCompat.MediaItem {
        val desc = MediaDescriptionCompat.Builder()
            .setMediaId(id)
            .setTitle(title)
            .setSubtitle(subtitle)
            .build()
        return MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MolaDrive Auto Sürüş Takibi",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MolaDrive Auto")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        locationManager?.removeUpdates(this)
        voiceManager.shutdown()
        mediaSession.release()
        super.onDestroy()
    }
}
