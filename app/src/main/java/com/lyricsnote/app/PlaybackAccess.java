package com.lyricsnote.app;

import android.service.notification.NotificationListenerService;

// The OS checks this component when the user asks to read active media sessions.
// No notification callbacks, history collection, or background lookups.
public final class PlaybackAccess extends NotificationListenerService {}
