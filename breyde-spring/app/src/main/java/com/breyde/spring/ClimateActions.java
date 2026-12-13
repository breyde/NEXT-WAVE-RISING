package com.breyde.spring;

/** Thin wrapper around the authenticated Dacia API client. */
public final class ClimateActions {
  private ClimateActions(){}
  public static String start(RenaultApi api,int temperature)throws Exception {
    return api.hvacStart(temperature);
  }
}