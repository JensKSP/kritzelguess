/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.Application
import android.content.Context
import android.system.Os

/** Disable inference telemetry before providers or Activities can initialize ONNX Runtime. */
class KritzelGuessApplication : Application() {
    override fun attachBaseContext(base: Context) {
        Os.setenv("ORT_DISABLE_TELEMETRY", "1", true)
        super.attachBaseContext(base)
    }
}
