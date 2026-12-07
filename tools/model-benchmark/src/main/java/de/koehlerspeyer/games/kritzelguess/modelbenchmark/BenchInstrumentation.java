/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 */
package de.koehlerspeyer.games.kritzelguess.modelbenchmark;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.PowerManager;
import android.os.SystemClock;
import java.io.File;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONObject;

public final class BenchInstrumentation extends Instrumentation {
    private Bundle arguments;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        arguments = args;
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        PowerManager manager = getTargetContext().getSystemService(PowerManager.class);
        PowerManager.WakeLock wake = manager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "KritzelGuess:model-benchmark");
        wake.acquire(15 * 60 * 1000L);
        try {
            File output = runBenchmark(manager);
            result.putString("report", output.toString());
            finish(-1, result);
        } catch (Exception failure) {
            result.putString("error", failure.toString());
            android.util.Log.e("ModelBenchmark", "Benchmark failed", failure);
            finish(1, result);
        } finally {
            if (wake.isHeld()) wake.release();
        }
    }

    private File runBenchmark(PowerManager manager) throws Exception {
        String model = arguments.getString("model", "vitamin");
        String precision = arguments.getString("precision", "fp16");
        int threads = Integer.parseInt(arguments.getString("threads", "4"));
        int count = Integer.parseInt(arguments.getString("samples", "60"));
        long interval = Long.parseLong(arguments.getString("intervalMs", "150"));
        if (threads < 1 || count < 2 || interval < 0) throw new IllegalArgumentException("Invalid run settings");
        File root = getTargetContext().getExternalFilesDir(null);
        BenchmarkData data = new BenchmarkData(root, model);
        File reportFile = new File(root, "report-" + model + "-" + precision + "-" + threads + ".json");
        JSONObject report = new JSONObject();
        report.put("model", model).put("precision", precision).put("threads", threads);
        report.put("device", Build.MANUFACTURER + " " + Build.MODEL);
        report.put("android_release", Build.VERSION.RELEASE).put("sdk", Build.VERSION.SDK_INT);
        report.put("build_fingerprint", Build.FINGERPRINT);
        report.put("runtime", "onnxruntime-android 1.32.0 CPU");
        report.put("candidate_count", data.labels.length()).put("interval_ms", interval);
        report.put("requested_iterations", count).put("unique_drawings", data.samples.length());
        report.put("input_data", data.manifest);
        report.put("before", deviceState(manager));
        report.put("preprocessing_max_error", data.preprocessingError());
        report.put("limits", new JSONArray(Arrays.asList(
                "Isolated benchmark app; no Compose UI, touch capture, or handwriting detector load.",
                "PNG decoding, RGB preprocessing, inference, and 500-way ranking are timed.",
                "Vector-to-bitmap rendering is performed on the host and is excluded.",
                "CPU provider only; background phone workloads and battery state are uncontrolled.",
                "These 60 drawings cover only 12 categories and do not validate the final game catalogue.")));
        JSONArray samples = new JSONArray();
        report.put("samples", samples);
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(threads);
            options.setInterOpNumThreads(1);
            options.addConfigEntry("session.intra_op.allow_spinning", "0");
            String filename = precision.equals("fp16") ? "vision_fp16.onnx" : "vision.onnx";
            File weights = new File(root, model + "-" + filename);
            long loading = SystemClock.elapsedRealtimeNanos();
            try (OrtSession session = environment.createSession(weights.toString(), options)) {
                report.put("session_load_ms", elapsed(loading));
                long first = SystemClock.elapsedRealtimeNanos();
                float[] firstEmbedding = encode(environment, session, data.pixels(0));
                double firstError = data.featureError(0, firstEmbedding);
                if (precision.equals("fp32") && firstError > 1e-4) {
                    throw new IllegalStateException("FP32 reference mismatch: " + firstError);
                }
                data.rank(firstEmbedding);
                report.put("first_guess_ms", elapsed(first));
                for (int i = 0; i < 3; i++) encode(environment, session, data.pixels(i % count));
                report.put("loaded", deviceState(manager));
                long wallStart = SystemClock.elapsedRealtime();
                long scheduled = wallStart;
                for (int index = 0; index < count; index++) {
                    int sampleIndex = index % data.samples.length();
                    long wait = scheduled - SystemClock.elapsedRealtime();
                    if (wait > 0) SystemClock.sleep(wait);
                    long start = SystemClock.elapsedRealtimeNanos();
                    FloatBuffer pixels = data.pixels(sampleIndex);
                    double prepare = elapsed(start);
                    long inferenceStart = SystemClock.elapsedRealtimeNanos();
                    float[] embedding = encode(environment, session, pixels);
                    double inference = elapsed(inferenceStart);
                    long rankingStart = SystemClock.elapsedRealtimeNanos();
                    int[] ranking = data.rank(embedding);
                    double rank = elapsed(rankingStart);
                    double total = elapsed(start);
                    JSONObject input = data.samples.getJSONObject(sampleIndex);
                    JSONObject row = new JSONObject();
                    JSONArray guesses = new JSONArray();
                    boolean top3 = false;
                    for (int guess : ranking) {
                        String name = data.labels.getString(guess);
                        guesses.put(name);
                        top3 |= name.equals(input.getString("target"));
                    }
                    row.put("iteration", index).put("sample_index", sampleIndex);
                    row.put("key_id", input.getString("key_id")).put("target", input.getString("target"));
                    row.put("guesses", guesses).put("top1_correct", guesses.getString(0).equals(input.getString("target")));
                    row.put("top3_correct", top3);
                    row.put("host_top1_agrees", guesses.getString(0).equals(input.getJSONArray("host_guesses").getString(0)));
                    row.put("prepare_ms", prepare).put("inference_ms", inference).put("ranking_ms", rank);
                    row.put("total_ms", total).put("deadline_missed", total > interval && interval > 0);
                    row.put("thermal_status", manager.getCurrentThermalStatus());
                    row.put("embedding_max_error", data.featureError(sampleIndex, embedding));
                    samples.put(row);
                    // Skip queuing old snapshots when a device cannot keep up.
                    scheduled = Math.max(scheduled + interval, SystemClock.elapsedRealtime());
                    if ((index + 1) % 20 == 0 || index + 1 == count) {
                        writeReport(reportFile, report);
                        Bundle progress = new Bundle();
                        progress.putString("progress", (index + 1) + "/" + count);
                        sendStatus(0, progress);
                    }
                }
                report.put("wall_duration_ms", SystemClock.elapsedRealtime() - wallStart);
                report.put("after", deviceState(manager));
            }
        }
        report.put("summary", summarize(samples));
        double maximumError = 0;
        for (int i = 0; i < samples.length(); i++) {
            maximumError = Math.max(maximumError, samples.getJSONObject(i).getDouble("embedding_max_error"));
        }
        double tolerance = precision.equals("fp32") ? 1e-4 : 0.004;
        report.put("embedding_max_error", maximumError).put("embedding_error_tolerance", tolerance);
        report.put("numerical_validation_passed", maximumError <= tolerance);
        report.put("complete", true);
        writeReport(reportFile, report);
        return reportFile;
    }

    private static void writeReport(File destination, JSONObject report) throws Exception {
        Files.write(destination.toPath(), report.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    private static double elapsed(long start) {
        return (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0;
    }

    private static float[] encode(OrtEnvironment environment, OrtSession session, FloatBuffer pixels) throws Exception {
        try (OnnxTensor input = OnnxTensor.createTensor(environment, pixels, new long[] {1, 3, 224, 224});
                OrtSession.Result result = session.run(Collections.singletonMap("pixel_values", input))) {
            return ((float[][]) result.get(0).getValue())[0];
        }
    }

    private JSONObject deviceState(PowerManager manager) throws Exception {
        JSONObject state = new JSONObject();
        Debug.MemoryInfo memory = new Debug.MemoryInfo();
        Debug.getMemoryInfo(memory);
        state.put("process_pss_kib", memory.getTotalPss());
        state.put("native_heap_bytes", Debug.getNativeHeapAllocatedSize());
        state.put("thermal_status", manager.getCurrentThermalStatus());
        state.put("power_save", manager.isPowerSaveMode());
        Intent battery = getTargetContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            state.put("battery_percent", battery.getIntExtra("level", -1));
            state.put("battery_temperature_c", battery.getIntExtra("temperature", -1) / 10.0);
            state.put("plugged", battery.getIntExtra("plugged", -1));
        }
        return state;
    }

    private static JSONObject summarize(JSONArray samples) throws Exception {
        double[] times = new double[samples.length()];
        int correct = 0, top3 = 0, agreement = 0, missed = 0;
        double firstHalf = 0, lastHalf = 0;
        for (int i = 0; i < times.length; i++) {
            JSONObject row = samples.getJSONObject(i);
            times[i] = row.getDouble("total_ms");
            if (i < times.length / 2) firstHalf += times[i]; else lastHalf += times[i];
            if (row.getBoolean("top1_correct")) correct++;
            if (row.getBoolean("top3_correct")) top3++;
            if (row.getBoolean("host_top1_agrees")) agreement++;
            if (row.getBoolean("deadline_missed")) missed++;
        }
        Arrays.sort(times);
        return new JSONObject().put("samples", times.length).put("top1_correct", correct)
                .put("top3_correct", top3).put("host_top1_agreement", agreement)
                .put("deadline_misses", missed).put("median_ms", percentile(times, 0.5))
                .put("p95_ms", percentile(times, 0.95)).put("maximum_ms", times[times.length - 1])
                .put("first_half_mean_ms", firstHalf / (times.length / 2))
                .put("last_half_mean_ms", lastHalf / (times.length - times.length / 2));
    }

    private static double percentile(double[] values, double fraction) {
        double position = (values.length - 1) * fraction;
        int lower = (int) position;
        int upper = Math.min(lower + 1, values.length - 1);
        return values[lower] + (values[upper] - values[lower]) * (position - lower);
    }
}
