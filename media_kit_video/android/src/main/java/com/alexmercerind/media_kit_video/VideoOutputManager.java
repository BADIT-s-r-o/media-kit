/**
 * This file is a part of media_kit (https://github.com/media-kit/media-kit).
 * <p>
 * Copyright © 2021 & onwards, Hitesh Kumar Saini <saini123hitesh@gmail.com>.
 * All rights reserved.
 * Use of this source code is governed by MIT license that can be found in the LICENSE file.
 */
package com.alexmercerind.media_kit_video;

import android.util.Log;

import android.view.ViewGroup;

import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;

import io.flutter.view.TextureRegistry;

public class VideoOutputManager {
    private static final String TAG = "VideoOutputManager";

    private final HashMap<Long, Output> videoOutputs = new HashMap<>();
    private final TextureRegistry textureRegistryReference;
    private final Object lock = new Object();

    VideoOutputManager(TextureRegistry textureRegistryReference) {
        this.textureRegistryReference = textureRegistryReference;
    }

    /** The activity's content view, where {@link SurfaceViewOutput}s put their view; null without an activity. */
    private ViewGroup container;

    /** [surfaceView]: the output is a {@link SurfaceViewOutput}, shown behind the Flutter view. Main thread. */
    public void create(long handle, boolean surfaceView, TextureUpdateCallback textureUpdateCallback) {
        synchronized (lock) {
            Log.i(TAG, String.format(Locale.ENGLISH, "com.alexmercerind.media_kit_video.VideoOutputManager.create: %d surfaceView=%b", handle, surfaceView));
            if (!videoOutputs.containsKey(handle)) {
                if (surfaceView) {
                    final SurfaceViewOutput output = new SurfaceViewOutput(textureUpdateCallback);
                    if (container != null) output.attach(container);
                    videoOutputs.put(handle, output);
                } else {
                    videoOutputs.put(handle, new VideoOutput(textureRegistryReference, textureUpdateCallback));
                }
            }
        }
    }

    /** The activity came or went (null): moves the {@link SurfaceViewOutput}s' views along. Main thread. */
    public void setContainer(ViewGroup container) {
        synchronized (lock) {
            this.container = container;
            for (Output output : videoOutputs.values()) {
                if (!(output instanceof SurfaceViewOutput)) continue;
                if (container == null) {
                    ((SurfaceViewOutput) output).detach();
                } else {
                    ((SurfaceViewOutput) output).attach(container);
                }
            }
        }
    }

    public void dispose(long handle) {
        synchronized (lock) {
            Log.i(TAG, String.format(Locale.ENGLISH, "com.alexmercerind.media_kit_video.VideoOutputManager.dispose: %d", handle));
            if (videoOutputs.containsKey(handle)) {
                Objects.requireNonNull(videoOutputs.get(handle)).dispose();
                videoOutputs.remove(handle);
            }
        }
    }

    /** Disposes every video output, e.g. when the plugin detaches from its engine. */
    public void disposeAll() {
        synchronized (lock) {
            for (Output videoOutput : videoOutputs.values()) {
                videoOutput.dispose();
            }
            videoOutputs.clear();
        }
    }

    public void setSurfaceSize(long handle, int width, int height) {
        synchronized (lock) {
            Log.i(TAG, String.format(Locale.ENGLISH, "com.alexmercerind.media_kit_video.VideoOutputManager.setSurfaceSize: %d %d %d", handle, width, height));
            if (videoOutputs.containsKey(handle)) {
                Objects.requireNonNull(videoOutputs.get(handle)).setSurfaceSize(width, height);
            }
        }
    }
}
