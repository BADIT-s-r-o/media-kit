/**
 * This file is a part of media_kit (https://github.com/media-kit/media-kit).
 * <p>
 * Copyright © 2021 & onwards, Hitesh Kumar Saini <saini123hitesh@gmail.com>.
 * All rights reserved.
 * Use of this source code is governed by MIT license that can be found in the LICENSE file.
 */
package com.alexmercerind.media_kit_video;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.content.Context;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

/**
 * A video output drawn into its own {@link SurfaceView}, full screen behind the Flutter view, instead of a Flutter
 * texture. mpv draws straight into it and Android's compositor shows it, so the frames never pass through Flutter
 * (black on NVIDIA Tegra with Impeller on Vulkan), and Flutter needs no platform view (Hybrid Composition slows
 * weak TVs). The app must make its Flutter view transparent where the video shows.
 * <p>
 * The view lives in the activity's content view while both exist ({@link #attach}, {@link #detach}). Its surface
 * sends mpv the new {@code --wid} through the same callback as {@link VideoOutput}, with texture id 0.
 */
public class SurfaceViewOutput implements Output, SurfaceHolder.Callback {
    private static final String TAG = "SurfaceViewOutput";
    private static final Handler handler = new Handler(Looper.getMainLooper());

    private final TextureUpdateCallback textureUpdateCallback;
    private final Object lock = new Object();

    private AspectSurfaceView view;
    private Surface surface;
    private long wid = 0;
    /** The video's width / height with --vo=mediacodec_embed ({@link #setSurfaceSize}); 0 fills the screen. */
    private float aspect = 0;
    private int width = 1;
    private int height = 1;

    SurfaceViewOutput(TextureUpdateCallback textureUpdateCallback) {
        this.textureUpdateCallback = textureUpdateCallback;
    }

    /** Puts the view behind everything else in [container] (the activity's content view). Main thread. */
    public void attach(@NonNull ViewGroup container) {
        detach();
        view = new AspectSurfaceView(container.getContext());
        view.aspect = aspect;
        // The remote's focus stays in Flutter
        view.setFocusable(false);
        view.setFocusableInTouchMode(false);
        view.getHolder().addCallback(this);
        container.addView(view, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
    }

    /** Takes the view off the screen, which destroys its surface. Main thread. */
    public void detach() {
        if (view == null) return;
        view.getHolder().removeCallback(this);
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        view = null;
        onSurfaceGone();
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        onSurface(holder.getSurface(), width, height);
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        onSurfaceGone();
    }

    /** The surface was created or changed size; [width] x [height] in pixels. */
    private void onSurface(Surface surface, int width, int height) {
        synchronized (lock) {
            Log.i(TAG, "onSurface " + width + "x" + height);
            this.width = width;
            this.height = height;
            // The view took the video's shape: the decoder keeps its surface, a new --wid would restart it
            if (aspect > 0 && surface == this.surface && wid != 0) {
                textureUpdateCallback.onTextureUpdate(0, wid, width, height);
                return;
            }
            final long previous = wid;
            this.surface = surface;
            wid = VideoOutput.newGlobalObjectRef(surface);
            textureUpdateCallback.onTextureUpdate(0, wid, width, height);
            // mpv may use the previous reference until the new --wid reaches it
            if (previous != 0) {
                handler.postDelayed(() -> VideoOutput.deleteGlobalObjectRef(previous), 5000);
            }
        }
    }

    /** The surface is gone (the view left the screen, or the app went to the background). */
    private void onSurfaceGone() {
        synchronized (lock) {
            if (wid == 0) return;
            Log.i(TAG, "onSurfaceGone");
            textureUpdateCallback.onTextureUpdate(0, 0, width, height);
            final long reference = wid;
            handler.postDelayed(() -> VideoOutput.deleteGlobalObjectRef(reference), 5000);
            wid = 0;
            surface = null;
        }
    }

    /** With --vo=mediacodec_embed: the video's display size, which the view takes the shape of. Main thread. */
    @Override
    public void setSurfaceSize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        aspect = (float) width / height;
        if (view != null) {
            view.aspect = aspect;
            view.requestLayout();
        }
    }

    /** A SurfaceView as large as its parent, or, with an [aspect], the largest box of that shape inside it. */
    private static final class AspectSurfaceView extends SurfaceView {
        float aspect = 0;

        AspectSurfaceView(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            if (aspect > 0 && width > 0 && height > 0) {
                if (width > height * aspect) {
                    width = Math.round(height * aspect);
                } else {
                    height = Math.round(width / aspect);
                }
            }
            setMeasuredDimension(width, height);
        }
    }

    @Override
    public void dispose() {
        detach();
    }
}
