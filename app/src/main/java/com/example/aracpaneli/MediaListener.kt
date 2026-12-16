package com.example.aracpaneli

import android.service.notification.NotificationListenerService

// Boş bir servis: Android, müzik oturumlarını okumak için uygulamaya
// "bildirim erişimi" izni verilmesini şart koşuyor. Bu sınıf o izin için gerekli.
class MediaListener : NotificationListenerService()
