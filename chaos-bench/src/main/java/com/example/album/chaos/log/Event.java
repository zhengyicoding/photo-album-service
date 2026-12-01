package com.example.album.chaos.log;

/** A timeline event (t_fault_start, t_fault_stop, phase_b_start, step boundaries, …). */
public record Event(String name, long atMs) {

  public static final String LOAD_START = "load_start";
  public static final String FAULT_START = "t_fault_start";
  public static final String FAULT_STOP = "t_fault_stop";
  public static final String PHASE_B_START = "phase_b_start";
  public static final String POST_END = "post_end";
}
