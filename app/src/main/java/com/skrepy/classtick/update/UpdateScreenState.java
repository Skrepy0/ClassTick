package com.skrepy.classtick.update;

final class UpdateScreenState {
  enum Phase {
    IDLE,
    CHECKING,
    CURRENT,
    AVAILABLE,
    DOWNLOADING,
    PERMISSION,
    ERROR
  }

  enum Action {
    CHECK,
    DOWNLOAD,
    RETRY,
    SETTINGS,
    NONE
  }

  private Phase phase = Phase.IDLE;
  private int progress;

  Phase phase() {
    return phase;
  }

  int progress() {
    return progress;
  }

  void checking() {
    phase = Phase.CHECKING;
    progress = 0;
  }

  void checked(boolean available) {
    phase = available ? Phase.AVAILABLE : Phase.CURRENT;
  }

  void downloading(int value) {
    phase = Phase.DOWNLOADING;
    progress = Math.max(0, Math.min(100, value));
  }

  void failed() {
    phase = Phase.ERROR;
  }

  void permission() {
    phase = Phase.PERMISSION;
  }

  Action action() {
    switch (phase) {
      case AVAILABLE:
        return Action.DOWNLOAD;
      case ERROR:
        return Action.RETRY;
      case PERMISSION:
        return Action.SETTINGS;
      case CHECKING:
      case DOWNLOADING:
        return Action.NONE;
      default:
        return Action.CHECK;
    }
  }
}
