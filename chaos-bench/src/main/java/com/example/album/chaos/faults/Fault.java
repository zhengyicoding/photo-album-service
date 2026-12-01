package com.example.album.chaos.faults;

/**
 * A fault injector (SPEC §6.1). {@link #start()} injects the fault; {@link #stop()} restores the
 * system and returns once it is restored. t_fault_start / t_fault_stop are taken around these
 * calls.
 */
public interface Fault {

  String describe();

  void start();

  void stop();

  /** A fault that only marks time (F7 spike and F8 flood are shaped by the load plan instead). */
  static Fault none(String description) {
    return new Fault() {
      @Override
      public String describe() {
        return description;
      }

      @Override
      public void start() {}

      @Override
      public void stop() {}
    };
  }
}
