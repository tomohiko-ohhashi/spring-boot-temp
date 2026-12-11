package com.example.app.push;

import org.jspecify.annotations.Nullable;

/** The push service is busy or down; the task queue tries again later. */
class PushUnavailableException extends RuntimeException {

  PushUnavailableException(String message, @Nullable Throwable cause) {
    super(message, cause);
  }
}
