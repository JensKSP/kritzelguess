/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.data

import android.content.Context
import com.turbodoodle.game.R
import org.json.JSONObject

data class OpenSourceNotice(val id: String, val title: String, val attribution: String, val text: String)

/** Reads the build's dependency metadata and the original notices bundled with the APK. */
fun loadOpenSourceNotices(context: Context): List<OpenSourceNotice> {
    fun asset(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }
    val bundled =
        listOf(
                "licenses/TurboDoodle-MIT.txt" to R.string.app_license_title,
                "ml/licenses/quick-draw-app-APACHE-2.0.txt" to R.string.easy_model_license_title,
                "ml/licenses/quickdraw-345-APACHE-2.0.txt" to R.string.medium_model_license_title,
                "ml/licenses/sketchformer-MIT.txt" to R.string.sketchformer_license_title,
                "licenses/quickdraw-attribution.txt" to R.string.dataset_license_title,
                "licenses/CC-BY-4.0.txt" to R.string.dataset_terms_title,
                "fonts/quicksand-license.txt" to R.string.quicksand_license_title,
                "fonts/noto-sans-license.txt" to R.string.noto_license_title,
            )
            .map { (path, title) -> OpenSourceNotice(path, context.getString(title), "", asset(path)) }
    val metadata =
        JSONObject(context.resources.openRawResource(R.raw.aboutlibraries).bufferedReader().use { it.readText() })
    val licenses = metadata.getJSONObject("licenses")
    val libraries = metadata.getJSONArray("libraries")
    val dependencies =
        List(libraries.length()) { index ->
                val library = libraries.getJSONObject(index)
                val ids = library.getJSONArray("licenses")
                val developers = library.optJSONArray("developers")
                val authors =
                    if (developers == null) emptyList()
                    else
                        List(developers.length()) {
                            developers.getJSONObject(it).optString("name")
                        }
                val text =
                    List(ids.length()) { licenseIndex ->
                            val id = ids.getString(licenseIndex)
                            val license = licenses.getJSONObject(id)
                            val content =
                                when (id) {
                                    "ASDKL" -> asset("licenses/Android-SDK-terms.txt")
                                    "PCSDKToS" -> asset("licenses/Play-Core-terms.txt")
                                    else -> license.getString("content")
                                }
                            listOf(license.getString("name"), license.optString("url"), content).joinToString("\n\n")
                        }
                        .joinToString("\n\n")
                val id = library.getString("uniqueId")
                OpenSourceNotice(
                    id,
                    "${library.getString("name")} ${library.optString("artifactVersion")}",
                    (listOf(id) + authors + library.optString("website")).filter { it.isNotBlank() }.joinToString("\n"),
                    text,
                )
            }
            .sortedBy { it.title.lowercase() }
    val originalNotices =
        context.assets.list("licenses/dependencies").orEmpty().sorted().map { filename ->
            val path = "licenses/dependencies/$filename"
            OpenSourceNotice(
                path,
                filename.removeSuffix(".txt"),
                context.getString(R.string.original_dependency_notices),
                asset(path),
            )
        }
    return bundled + dependencies + originalNotices
}
