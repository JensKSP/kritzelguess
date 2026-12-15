/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.content.Context
import java.security.MessageDigest

/** Compatibility is the model/catalog plus protocol and recognition semantics, not an APK version. */
internal fun multiplayerFingerprint(context: Context): String {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(
        "KritzelGuess multiplayer wire=${MultiplayerGameCodec.VERSION};scheduled-visible-guess=1;strict-deadline=1;score=1;pause-and-host-migration=1"
            .toByteArray(),
    )
    listOf("manifest.json", "vision.onnx", "text-vectors.bin", "ids.txt", "easy.txt", "medium.txt", "hard.txt")
        .forEach { name ->
            context.assets.open("ml/$name").use { input ->
                val buffer = ByteArray(64 * 1024)
                var count = input.read(buffer)
                while (count >= 0) {
                    digest.update(buffer, 0, count)
                    count = input.read(buffer)
                }
            }
        }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
