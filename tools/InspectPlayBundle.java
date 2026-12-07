/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
import com.android.aapt.Resources.XmlElement;
import com.android.aapt.Resources.XmlNode;
import com.android.bundle.Config.BundleConfig;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipFile;

/** Reads the actual bundle's protobuf manifest/config, using the Gradle toolchain jars. */
public class InspectPlayBundle {
    private static final String APP_ID = "de.koehlerspeyer.games.kritzelguess";

    private static String attribute(XmlElement element, String name) {
        return element.getAttributeList().stream()
                .filter(value -> value.getName().equals(name))
                .map(value -> value.getValue()).findFirst().orElse("");
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalStateException(message);
    }

    private static void inspect(XmlNode node) {
        var element = node.getElement();
        switch (element.getName()) {
            case "manifest":
                require(attribute(element, "package").equals(APP_ID), "Unexpected app ID");
                System.out.println("versionCode=" + attribute(element, "versionCode"));
                System.out.println("versionName=" + attribute(element, "versionName"));
                break;
            case "uses-sdk":
                System.out.println("minSdk=" + attribute(element, "minSdkVersion"));
                System.out.println("targetSdk=" + attribute(element, "targetSdkVersion"));
                break;
            case "uses-permission":
                var name = attribute(element, "name");
                require(Set.of(APP_ID + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION").contains(name),
                        "Review new permission before publishing: " + name);
                break;
            case "application":
                require(!attribute(element, "debuggable").equals("true"), "Bundle is debuggable");
                require(attribute(element, "allowBackup").equals("false"), "Backup must be disabled");
                require(attribute(element, "dataExtractionRules").equals("@xml/data_extraction_rules"),
                        "Missing data transfer exclusions");
                break;
            default:
                break;
        }
        for (var child : element.getChildList()) inspect(child);
    }

    public static void main(String[] args) throws Exception {
        try (var zip = new ZipFile(args[0])) {
            var config = BundleConfig.parseFrom(zip.getInputStream(zip.getEntry("BundleConfig.pb")));
            require(config.toString().contains("PAGE_ALIGNMENT_16K"), "Missing 16 KB ZIP alignment");
            require(config.getCompression().getUncompressedGlobList().stream()
                    .anyMatch(glob -> FileSystems.getDefault().getPathMatcher("glob:" + glob)
                            .matches(Path.of("assets/ml/vision.onnx"))),
                    "ViTamin-S must be uncompressed in delivered APKs");
            inspect(XmlNode.parseFrom(zip.getInputStream(zip.getEntry("base/manifest/AndroidManifest.xml"))));
            System.out.println("manifestAndBundleConfig=PASS");
        }
    }
}
