package com.ashstride.app.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences

/** A settings file the phone has damaged begins anew. Without this the app could never open again; steps, XP and badges are kept elsewhere. */
internal val StartAnew = ReplaceFileCorruptionHandler<Preferences> { emptyPreferences() }
