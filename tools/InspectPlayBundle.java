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
    // Keep this explicit list aligned with PrivacyContractTest and the published policy.
    private static final Set<String> ALLOWED_PERMISSIONS = Set.of(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.CHANGE_WIFI_STATE",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.NEARBY_WIFI_DEVICES",
            "android.permission.ACCESS_LOCAL_NETWORK",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE",
            "android.permission.POST_NOTIFICATIONS",
            APP_ID + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION");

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
                require(ALLOWED_PERMISSIONS.contains(name),
                        "Review new permission before publishing: " + name);
                if (name.equals("android.permission.ACCESS_COARSE_LOCATION")
                        || name.equals("android.permission.ACCESS_FINE_LOCATION")) {
                    require(attribute(element, "maxSdkVersion").equals("32"),
                            "Location permission must be limited to Android 12 discovery");
                }
                break;
            case "application":
                require(!attribute(element, "debuggable").equals("true"), "Bundle is debuggable");
                require(attribute(element, "allowBackup").equals("false"), "Backup must be disabled");
                require(attribute(element, "dataExtractionRules").equals("@xml/data_extraction_rules"),
                        "Missing data transfer exclusions");
                break;
            case "provider":
                require(!attribute(element, "name").equals("ai.onnxruntime.TelemetryInitializer"),
                        "ONNX Runtime telemetry initializer must not be packaged");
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
