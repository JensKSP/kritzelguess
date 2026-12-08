/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.util.Log
import com.google.android.gms.common.api.ApiException

/** Log SDK status only; endpoint IDs, names, credentials and drawn content never enter diagnostics. */
internal fun logNearbyFailure(operation: String, failure: Exception) {
    val code = (failure as? ApiException)?.run { statusCode.toString() } ?: "unavailable"
    Log.w("LocalMultiplayer", "$operation failed: status=$code; kind=${failure.javaClass.simpleName}")
}
