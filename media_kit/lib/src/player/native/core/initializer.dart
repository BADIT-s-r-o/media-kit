/// This file is a part of media_kit (https://github.com/media-kit/media-kit).
///
/// Copyright © 2021 & onwards, Hitesh Kumar Saini <saini123hitesh@gmail.com>.
/// All rights reserved.
/// Use of this source code is governed by MIT license that can be found in the LICENSE file.
import 'dart:ffi';
import 'dart:isolate';

import 'package:media_kit/generated/libmpv/bindings.dart' as generated;
import 'package:media_kit/src/player/native/core/initializer_isolate.dart';

/// {@template initializer}
///
/// Initializer
/// -----------
/// Initializes [Pointer<mpv_handle>] & notifies about events through the supplied callback.
///
/// {@endtemplate}
class Initializer {
  /// Singleton instance.
  static Initializer? _instance;

  /// {@macro initializer}
  Initializer._(this.mpv);

  /// {@macro initializer}
  factory Initializer(generated.MPV mpv) {
    _instance ??= Initializer._(mpv);
    return _instance!;
  }

  /// Generated libmpv C API bindings.
  final generated.MPV mpv;

  /// Creates [Pointer<mpv_handle>].
  Future<Pointer<generated.mpv_handle>> create(
    Future<void> Function(Pointer<generated.mpv_event>) callback, {
    Map<String, String> options = const {},
  }) async {
    // A NativeCallable wakeup callback dies with its isolate, while libmpv's core thread keeps running and calls it.
    // That aborts the process ("Callback invoked after it has been deleted", "Cannot invoke native callback outside
    // an isolate") on hot restart, when Android destroys the activity while a player is alive, and when a wakeup is
    // in flight during dispose. The isolate based pump has no native -> Dart callback: a helper isolate waits in
    // mpv_wait_event and posts events as port messages, and a message to an isolate that is gone is dropped.
    // See: https://github.com/media-kit/media-kit/issues/1340, #1443, #1477.
    return InitializerIsolate().create(callback, options: options);
  }

  /// Disposes [Pointer<mpv_handle>].
  void dispose(Pointer<generated.mpv_handle> ctx) {
    InitializerIsolate().dispose(mpv, ctx);
  }

  bool isMainIsolate() {
    final name = Isolate.current.debugName;
    return name == 'main';
  }
}
