/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.ml.SketchInk
import de.koehlerspeyer.games.kritzelguess.ml.ViTaminClassifier
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real Android inference on the frozen desktop inputs, including published misses. */
class FamilyRecognitionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun bundleManifestMatchesAssets() {
        val manifest = JSONObject(context.assets.open("ml/manifest.json").bufferedReader().use { it.readText() })
        assertEquals("2.0.0", manifest.getString("bundle_version"))
        assertEquals("family-1", manifest.getString("catalog_revision"))
        assertEquals(950, manifest.getInt("candidate_count"))
        val hashes = manifest.getJSONObject("sha256")
        hashes.keys().forEach { name ->
            val digest = MessageDigest.getInstance("SHA-256")
            context.assets.open("ml/$name").use { input ->
                val buffer = ByteArray(64 * 1024)
                var count = input.read(buffer)
                while (count >= 0) {
                    digest.update(buffer, 0, count)
                    count = input.read(buffer)
                }
            }
            assertEquals(name, hashes.getString(name), hex(digest.digest()))
        }
    }

    @Test
    fun drawingsMatchDesktop() {
        val fixtures = instrumentation.context.assets
        val expected = JSONObject(fixtures.open("family/expected.json").bufferedReader().use { it.readText() })
        val archive = fixtures.open("family/evaluation.zip").use { it.readBytes() }
        assertEquals(expected.getString("archive_sha256"), hex(MessageDigest.getInstance("SHA-256").digest(archive)))
        val images = readPictures(archive)
        val manifest = JSONObject(context.assets.open("ml/manifest.json").bufferedReader().use { it.readText() })
        val hashes = manifest.getJSONObject("sha256")
        assertEquals(expected.getString("matrix_sha256"), hashes.getString("text-vectors.bin"))
        assertEquals(expected.getString("encoder_sha256"), hashes.getString("vision.onnx"))
        val inputs = expected.getJSONArray("inputs")
        val results = JSONArray()
        val failures = mutableListOf<String>()
        ViTaminClassifier(context.assets).use { model ->
            repeat(inputs.length()) { index ->
                val item = inputs.getJSONObject(index)
                val id = item.getString("id")
                val kind = item.getString("kind")
                val path = item.getString("path")
                val labels = classify(model, item, images)
                val rank = labels.indexOf(id) + 1
                val expectedRank = item.getInt("rank")
                if (rank != expectedRank) failures += "$path: desktop $expectedRank, Android $rank"
                if (kind in listOf("reference", "variation") && rank !in 1..5) failures += "$path: rank $rank"
                results.put(
                    JSONObject()
                        .put("id", id)
                        .put("kind", kind)
                        .put("name", item.getString("name"))
                        .put("rank", rank)
                        .put("expected_rank", expectedRank)
                        .put("top5", JSONArray(labels.take(5))),
                )
            }
        }
        val report =
            JSONObject()
                .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("android_api", Build.VERSION.SDK_INT)
                .put("bundle", manifest)
                .put("results", results)
        val file = File(context.getExternalFilesDir(null), "family-recognition-report.json")
        file.writeText(report.toString(2))
        // Connected tests uninstall the QA app; retain the complete report in the captured test log too.
        val compact = report.toString()
        compact.chunked(2400).forEachIndexed { index, chunk -> Log.i("FamilyEvidence", "part:$index:$chunk") }
        Log.i("FamilyEvidence", "sha256:${hex(MessageDigest.getInstance("SHA-256").digest(compact.toByteArray()))}")
        Log.i(
            "KritzelGuess",
            "Family recognition: ${inputs.length()} inputs; ${failures.size} mismatches; ${file.name}",
        )
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun readPictures(archive: ByteArray): Map<String, ByteArray> {
        val images = mutableMapOf<String, ByteArray>()
        ZipInputStream(archive.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.startsWith("inputs/") && entry.name.endsWith(".png")) {
                    images[entry.name] = zip.readBytes()
                }
            }
        }
        return images
    }

    private fun classify(model: ViTaminClassifier, item: JSONObject, images: Map<String, ByteArray>): List<String> {
        val id = item.getString("id")
        val kind = item.getString("kind")
        val path = item.getString("path")
        val bytes =
            if (kind == "reference") {
                context.assets.open("references/$id.png").use { it.readBytes() }
            } else {
                images.getValue(path)
            }
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        val labels =
            try {
                val pixels = SketchInk.normalized(bitmap)
                val guesses = model.rank(pixels).map { it.label }
                if (kind == "reference") {
                    repeat(9) {
                        pixels.rewind()
                        assertEquals(
                            id,
                            guesses.take(10),
                            model.rank(pixels).take(10).map { prediction -> prediction.label },
                        )
                    }
                }
                guesses
            } finally {
                bitmap.recycle()
            }
        return labels
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
