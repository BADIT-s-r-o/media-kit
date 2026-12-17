/**
 * This file is a part of media_kit (https://github.com/media-kit/media-kit).
 * <p>
 * Copyright © 2021 & onwards, Hitesh Kumar Saini <saini123hitesh@gmail.com>.
 * All rights reserved.
 * Use of this source code is governed by MIT license that can be found in the LICENSE file.
 */
package com.alexmercerind.media_kit_video;

/** A player's video output: a Flutter texture ({@link VideoOutput}) or a SurfaceView ({@link SurfaceViewOutput}). */
interface Output {
    void setSurfaceSize(int width, int height);

    void dispose();
}
