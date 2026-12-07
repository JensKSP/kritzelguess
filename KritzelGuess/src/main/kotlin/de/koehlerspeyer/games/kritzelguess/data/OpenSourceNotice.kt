/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import de.koehlerspeyer.games.kritzelguess.R
import org.json.JSONObject

internal data class OpenSourceNotice(val id: String, val title: String, val attribution: String, val text: String)

/** Reads the build's dependency metadata and the original notices bundled with the APK. */
internal fun loadOpenSourceNotices(context: Context): List<OpenSourceNotice> {
    val bundled =
        listOf(
                "licenses/KritzelGuess-MIT.txt" to R.string.app_license_title,
                "licenses/onnxruntime-1.32.0-ThirdPartyNotices.txt" to R.string.onnx_notice_title,
                "ml/ViTamin-LICENSE.txt" to R.string.models_title,
                "licenses/artwork/credits.txt" to R.string.dataset_license_title,
                "fonts/quicksand-license.txt" to R.string.quicksand_license_title,
                "fonts/noto-sans-license.txt" to R.string.noto_license_title,
            )
            .map { (path, title) ->
                OpenSourceNotice(
                    id = path,
                    title = context.getString(title),
                    attribution = "",
                    text = asset(context, path),
                )
            }
    val artwork =
        context.assets
            .list("licenses/artwork")
            .orEmpty()
            .asSequence()
            .filterNot { it == "credits.txt" }
            .sorted()
            .map { file ->
                val path = "licenses/artwork/$file"
                OpenSourceNotice(
                    id = path,
                    title = file.removeSuffix(".txt"),
                    attribution = "",
                    text = asset(context, path),
                )
            }
    return bundled + artwork.toList() + dependencyNotices(context) + originalNotices(context)
}

private fun dependencyNotices(context: Context): List<OpenSourceNotice> {
    val metadata =
        JSONObject(context.resources.openRawResource(R.raw.aboutlibraries).bufferedReader().use { it.readText() })
    val licenses = metadata.getJSONObject("licenses")
    val libraries = metadata.getJSONArray("libraries")
    return List(libraries.length()) { index ->
            val library = libraries.getJSONObject(index)
            val ids = library.getJSONArray("licenses")
            val developers = library.optJSONArray("developers")
            val authors =
                if (developers == null) {
                    emptyList()
                } else {
                    List(developers.length()) {
                        developers.getJSONObject(it).optString("name")
                    }
                }
            val text =
                List(ids.length()) { licenseIndex ->
                        val id = ids.getString(licenseIndex)
                        val license = licenses.getJSONObject(id)
                        val content =
                            when (id) {
                                "ASDKL" -> asset(context, "licenses/Android-SDK-terms.txt")
                                "PCSDKToS" -> asset(context, "licenses/Play-Core-terms.txt")
                                else -> license.getString("content")
                            }
                        listOf(license.getString("name"), license.optString("url"), content).joinToString("\n\n")
                    }
                    .joinToString("\n\n")
            val id = library.getString("uniqueId")
            OpenSourceNotice(
                id = id,
                title = "${library.getString("name")} ${library.optString("artifactVersion")}",
                attribution =
                    (listOf(id) + authors + library.optString("website")).filter { it.isNotBlank() }.joinToString("\n"),
                text = text,
            )
        }
        .sortedBy { it.title.lowercase() }
}

private fun originalNotices(context: Context): List<OpenSourceNotice> {
    val filenames = context.assets.list("licenses/dependencies").orEmpty()
    return filenames
        .asSequence()
        .sorted()
        .map { filename ->
            val path = "licenses/dependencies/$filename"
            OpenSourceNotice(
                id = path,
                title = filename.removeSuffix(".txt"),
                attribution = context.getString(R.string.original_dependency_notices),
                text = asset(context, path),
            )
        }
        .toList()
}

private fun asset(context: Context, path: String) = context.assets.open(path).bufferedReader().use { it.readText() }
