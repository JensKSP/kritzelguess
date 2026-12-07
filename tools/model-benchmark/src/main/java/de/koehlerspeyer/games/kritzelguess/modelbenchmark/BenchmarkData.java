/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 */
package de.koehlerspeyer.games.kritzelguess.modelbenchmark;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;

final class BenchmarkData {
    static final int SIDE = 224;
    static final int PLANE = SIDE * SIDE;
    static final float[] MEAN = {0.48145466f, 0.4578275f, 0.40821073f};
    static final float[] STD = {0.26862954f, 0.26130258f, 0.27577711f};
    final JSONObject manifest;
    final JSONArray samples;
    final JSONArray labels;
    final float[] texts;
    final float[] referenceEmbeddings;
    final int dimension;
    final File root;
    final boolean siglip;

    BenchmarkData(File folder, String model) throws Exception {
        root = folder;
        siglip = model.equals("siglip2");
        manifest = new JSONObject(new String(
                Files.readAllBytes(new File(folder, model + "-data.json").toPath()), StandardCharsets.UTF_8));
        samples = manifest.getJSONArray("samples");
        labels = manifest.getJSONArray("labels");
        dimension = manifest.getInt("embedding_dimension");
        texts = floats(new File(folder, model + "-texts.bin"));
        referenceEmbeddings = floats(new File(folder, model + "-embeddings.bin"));
        if (texts.length != labels.length() * dimension
                || referenceEmbeddings.length != samples.length() * dimension) {
            throw new IllegalStateException("Embedding shape and label order contract failed");
        }
    }

    static float[] floats(File path) throws Exception {
        byte[] bytes = Files.readAllBytes(path.toPath());
        if (bytes.length % Float.BYTES != 0) throw new IllegalArgumentException("Truncated floats");
        float[] result = new float[bytes.length / Float.BYTES];
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(result);
        return result;
    }

    FloatBuffer pixels(int index) throws Exception {
        File path = new File(root, samples.getJSONObject(index).getString("png"));
        Bitmap bitmap = BitmapFactory.decodeFile(path.toString());
        if (bitmap == null || bitmap.getWidth() != SIDE || bitmap.getHeight() != SIDE) {
            throw new IllegalStateException("Expected 224x224 RGB render");
        }
        int[] colors = new int[PLANE];
        bitmap.getPixels(colors, 0, SIDE, 0, 0, SIDE, SIDE);
        bitmap.recycle();
        FloatBuffer pixels = ByteBuffer.allocateDirect(3 * PLANE * Float.BYTES)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int channel = 0; channel < 3; channel++) {
            float mean = siglip ? 0.5f : MEAN[channel];
            float std = siglip ? 0.5f : STD[channel];
            int shift = 16 - 8 * channel;
            for (int color : colors) {
                pixels.put((((color >> shift) & 255) / 255f - mean) / std);
            }
        }
        pixels.rewind();
        return pixels;
    }

    double preprocessingError() throws Exception {
        FloatBuffer pixels = pixels(0);
        float[] expected = floats(new File(root, (siglip ? "siglip2" : "vitamin") + "-pixels.bin"));
        if (expected.length != pixels.remaining()) throw new IllegalStateException("Input shape mismatch");
        double error = 0;
        for (float value : expected) error = Math.max(error, Math.abs(value - pixels.get()));
        if (error > 1e-6) throw new IllegalStateException("Preprocessing error: " + error);
        return error;
    }

    int[] rank(float[] embedding) {
        int[] best = {-1, -1, -1};
        float[] values = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int label = 0; label < labels.length(); label++) {
            float score = 0;
            for (int column = 0; column < dimension; column++) {
                score += embedding[column] * texts[label * dimension + column];
            }
            for (int place = 0; place < 3; place++) {
                if (score > values[place]) {
                    for (int k = 2; k > place; k--) {
                        values[k] = values[k - 1];
                        best[k] = best[k - 1];
                    }
                    values[place] = score;
                    best[place] = label;
                    break;
                }
            }
        }
        return best;
    }

    double featureError(int index, float[] actual) {
        double error = 0;
        if (actual.length != dimension) throw new IllegalStateException("Output shape mismatch");
        for (int k = 0; k < dimension; k++) {
            if (!Float.isFinite(actual[k])) throw new IllegalStateException("Non-finite embedding");
            error = Math.max(error, Math.abs(actual[k] - referenceEmbeddings[index * dimension + k]));
        }
        return error;
    }
}
